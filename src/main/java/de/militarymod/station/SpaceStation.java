package de.militarymod.station;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import de.militarymod.MilitaryMod;
import de.militarymod.item.ModItems;
import de.militarymod.missile.Satellite;
import de.militarymod.missile.SatelliteNetwork;
import de.militarymod.team.Team;
import de.militarymod.team.Teams;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.fabricmc.fabric.api.event.player.PlayerBlockBreakEvents;
import net.fabricmc.fabric.api.event.player.UseBlockCallback;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.UUIDUtil;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.datafix.DataFixTypes;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.ai.attributes.AttributeInstance;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.saveddata.SavedData;
import net.minecraft.world.level.saveddata.SavedDataType;
import net.minecraft.world.phys.Vec3;
import org.jspecify.annotations.Nullable;

/**
 * The crewed space station: a satellite of kind {@link Satellite.Kind#STATION} that people can enter. Its inside is a
 * hall in its own dimension ({@code data/militarymod/dimension/space_station.json}); every station owns one plot of it,
 * numbered like the satellite, which is built the first time somebody goes up ({@link StationBuilder}).
 * <ul>
 * <li>Going up: the "Zur Raumstation" button of the satellite terminal. The place on the ground is remembered.</li>
 * <li>Down again: a click on one of the iron doors of the airlock.</li>
 * <li>The hall has low gravity and no fall damage.</li>
 * <li>An anti-satellite rocket damages the hull ({@link #hit}); at zero the station is destroyed and the crew is
 * thrown out. Steel ingots on the core repair it ({@link #REPAIR}).</li>
 * </ul>
 */
public final class SpaceStation {
	/** The dimension (data/militarymod/dimension/space_station.json) all stations are in. */
	public static final ResourceKey<Level> DIMENSION = ResourceKey.create(Registries.DIMENSION, MilitaryMod.id("space_station"));
	/** Distance between two plots, and plots per row. */
	public static final int SPACING = 96;
	public static final int PER_ROW = 16;
	/** Height of the floor of the hall. */
	public static final int BASE_Y = 10;
	/** Hull points one steel ingot repairs. */
	public static final int REPAIR = 10;
	/** Gravity inside, as a change of the normal value; falls do not hurt. */
	private static final double GRAVITY_CHANGE = -0.65;
	private static final Identifier GRAVITY_ID = MilitaryMod.id("station_gravity");
	private static final Identifier FALLING_ID = MilitaryMod.id("station_falling");

	private SpaceStation() {}

	public static void init() {
		ServerTickEvents.END_SERVER_TICK.register(SpaceStation::tick);
		// the way out: the iron doors of the airlock; the core shows the hull
		UseBlockCallback.EVENT.register((player, level, hand, hit) -> {
			if (level.dimension() != DIMENSION) {
				return InteractionResult.PASS;
			}
			BlockState state = level.getBlockState(hit.getBlockPos());
			if (state.is(Blocks.IRON_DOOR)) {
				if (hand == InteractionHand.MAIN_HAND && player instanceof ServerPlayer sp) {
					leave(sp);
				}
				return InteractionResult.SUCCESS;
			}
			if (state.is(Blocks.BEACON)) {
				if (hand == InteractionHand.MAIN_HAND && player instanceof ServerPlayer sp) {
					core(sp);
				}
				return InteractionResult.SUCCESS;
			}
			return InteractionResult.PASS;
		});
		// a hall nobody can break open: doors, core, terminal, window and shell stay (creative players may build)
		PlayerBlockBreakEvents.BEFORE.register((level, player, pos, state, blockEntity) -> {
			if (level.dimension() != DIMENSION || player.isCreative()) {
				return true;
			}
			return !StationBuilder.protectedBlock(state);
		});
	}

	// ------------------------------------------------------------------ plots

	/** The inside corner of the hall of station {@code id}, at floor height. */
	public static BlockPos origin(int id) {
		return new BlockPos(id % PER_ROW * SPACING + 4, BASE_Y, id / PER_ROW * SPACING + 4);
	}

	/** The station a position of the dimension belongs to, or -1. */
	public static int plotId(BlockPos pos) {
		if (pos.getX() < 0 || pos.getZ() < 0) {
			return -1;
		}
		int col = pos.getX() / SPACING;
		return col >= PER_ROW ? -1 : pos.getZ() / SPACING * PER_ROW + col;
	}

	public static @Nullable ServerLevel level(MinecraftServer server) {
		return server.getLevel(DIMENSION);
	}

	/** The station this player is in right now, or -1 when they are on the ground. */
	public static int aboard(ServerPlayer player) {
		return player.level().dimension() == DIMENSION ? plotId(player.blockPosition()) : -1;
	}

	/** The world the terminals look at: the overworld, also for somebody up in the station. */
	public static ServerLevel surface(ServerPlayer player) {
		return player.level().dimension() == DIMENSION ? player.level().getServer().overworld() : player.level();
	}

	/** The place on the ground a person up in the station "is above" (where they went up); their own position when on the ground. */
	public static BlockPos surfaceCenter(ServerPlayer player) {
		if (player.level().dimension() == DIMENSION) {
			Point back = Returns.get(player.level().getServer()).points.get(player.getUUID());
			if (back != null) {
				return BlockPos.containing(back.pos());
			}
			return player.level().getServer().overworld().getRespawnData().pos();
		}
		return player.blockPosition();
	}

	/** Everybody who is in the hall of this station. */
	public static List<ServerPlayer> crewOf(MinecraftServer server, int id) {
		List<ServerPlayer> out = new ArrayList<>();
		ServerLevel level = level(server);
		if (level != null) {
			for (ServerPlayer p : level.players()) {
				if (plotId(p.blockPosition()) == id) {
					out.add(p);
				}
			}
		}
		return out;
	}

	public static int crew(MinecraftServer server, int id) {
		ServerLevel level = level(server);
		if (level == null) {
			return 0;
		}
		int n = 0;
		for (ServerPlayer p : level.players()) {
			if (plotId(p.blockPosition()) == id) {
				n++;
			}
		}
		return n;
	}

	// ------------------------------------------------------------------ going up and down

	/** Takes a player up to station {@code id}. Returns an error message, or null when they are in. */
	public static @Nullable Component board(ServerPlayer player, int id) {
		MinecraftServer server = player.level().getServer();
		SatelliteNetwork net = SatelliteNetwork.get(server);
		Team team = Teams.of(player);
		Satellite sat = net.find(id);
		if (sat == null || sat.kind() != Satellite.Kind.STATION || !sat.usableBy(team)) {
			return Component.translatable("message.militarymod.station_none");
		}
		if (aboard(player) >= 0) {
			return Component.translatable("message.militarymod.station_aboard");
		}
		if (player.level().dimension() != Level.OVERWORLD) {
			return Component.translatable("message.militarymod.station_overworld");
		}
		ServerLevel hall = level(server);
		if (hall == null) {
			return Component.translatable("message.militarymod.station_missing");
		}
		if (!StationBuilder.built(hall, id)) {
			StationBuilder.build(hall, id);
		}
		Returns.get(server).put(player.getUUID(), new Point(player.position(), player.getYRot()));
		BlockPos o = origin(id);
		player.stopRiding();
		player.level().playSound(null, player.getX(), player.getY(), player.getZ(), SoundEvents.FIREWORK_ROCKET_LAUNCH, SoundSource.PLAYERS, 2.0F, 0.6F);
		player.teleportTo(hall, o.getX() + StationBuilder.ENTRANCE.x, o.getY() + StationBuilder.ENTRANCE.y, o.getZ() + StationBuilder.ENTRANCE.z, Set.of(), StationBuilder.ENTRANCE_YAW, 5.0F, true);
		hall.playSound(null, player.getX(), player.getY(), player.getZ(), SoundEvents.BEACON_ACTIVATE, SoundSource.PLAYERS, 1.0F, 1.4F);
		player.sendOverlayMessage(Component.translatable("message.militarymod.station_welcome", sat.name()).withStyle(ChatFormatting.AQUA));
		applyGravity(player);
		return null;
	}

	/** Back down to the place where the player went up (the world spawn when that is not known). */
	public static void leave(ServerPlayer player) {
		MinecraftServer server = player.level().getServer();
		Point back = Returns.get(server).remove(player.getUUID());
		if (back == null) {
			toSpawn(player, Component.translatable("message.militarymod.station_no_return").withStyle(ChatFormatting.GOLD));
			return;
		}
		ServerLevel ground = server.overworld();
		player.teleportTo(ground, back.pos().x, back.pos().y, back.pos().z, Set.of(), back.yaw(), 0.0F, true);
		ground.playSound(null, back.pos().x, back.pos().y, back.pos().z, SoundEvents.BEACON_DEACTIVATE, SoundSource.PLAYERS, 1.0F, 1.2F);
		player.sendOverlayMessage(Component.translatable("message.militarymod.station_landed").withStyle(ChatFormatting.AQUA));
		removeGravity(player);
	}

	/** Throws somebody out of the hall (the station is gone): down to where they came from, or to the world spawn. */
	private static void evacuate(ServerPlayer player, Component reason) {
		MinecraftServer server = player.level().getServer();
		Point back = Returns.get(server).remove(player.getUUID());
		if (back == null) {
			toSpawn(player, reason);
			return;
		}
		ServerLevel ground = server.overworld();
		player.teleportTo(ground, back.pos().x, back.pos().y, back.pos().z, Set.of(), back.yaw(), 0.0F, true);
		player.sendSystemMessage(reason);
		removeGravity(player);
	}

	private static void toSpawn(ServerPlayer player, Component message) {
		MinecraftServer server = player.level().getServer();
		var spawn = server.getRespawnData();
		ServerLevel level = server.getLevel(spawn.dimension());
		if (level == null) {
			level = server.overworld();
		}
		BlockPos top = level.getHeightmapPos(Heightmap.Types.MOTION_BLOCKING, spawn.pos());
		player.teleportTo(level, top.getX() + 0.5, top.getY() + 0.1, top.getZ() + 0.5, Set.of(), spawn.yaw(), 0.0F, true);
		player.sendSystemMessage(message);
		removeGravity(player);
	}

	// ------------------------------------------------------------------ hull

	/** An anti-satellite rocket hit the station: the hull takes {@code damage} percent. Returns the hull that is left. */
	public static int hit(MinecraftServer server, int id, int damage) {
		SatelliteNetwork net = SatelliteNetwork.get(server);
		Satellite sat = net.find(id);
		if (sat == null) {
			return 0;
		}
		int hull = Math.max(0, sat.hull() - damage);
		net.setHull(id, hull);
		if (hull > 0) {
			for (ServerPlayer p : crewOf(server, id)) {
				p.sendSystemMessage(Component.translatable("message.militarymod.station_hit", hull).withStyle(ChatFormatting.RED, ChatFormatting.BOLD));
				p.level().playSound(null, p.getX(), p.getY(), p.getZ(), SoundEvents.GENERIC_EXPLODE.value(), SoundSource.HOSTILE, 2.0F, 0.5F);
				p.level().playSound(null, p.getX(), p.getY(), p.getZ(), SoundEvents.ANVIL_LAND, SoundSource.HOSTILE, 2.0F, 0.5F);
				p.addEffect(new MobEffectInstance(MobEffects.NAUSEA, 140, 0));
			}
		}
		return hull;
	}

	/** The station is gone: the crew is thrown out, the hall taken down, the satellite forgotten. */
	public static void destroyed(MinecraftServer server, int id) {
		ServerLevel hall = level(server);
		if (hall != null) {
			for (ServerPlayer p : crewOf(server, id)) {
				evacuate(p, Component.translatable("message.militarymod.station_lost").withStyle(ChatFormatting.RED, ChatFormatting.BOLD));
			}
			if (StationBuilder.built(hall, id)) {
				StationBuilder.clear(hall, id);
			}
		}
		SatelliteNetwork.get(server).remove(id);
	}

	/** Right click on the core: shows the condition of the hull; a steel ingot in the hand repairs it. */
	private static void core(ServerPlayer player) {
		MinecraftServer server = player.level().getServer();
		SatelliteNetwork net = SatelliteNetwork.get(server);
		int id = aboard(player);
		Satellite sat = net.find(id);
		if (sat == null) {
			return;
		}
		ItemStack held = player.getItemInHand(InteractionHand.MAIN_HAND);
		if (!held.is(ModItems.STEEL_INGOT)) {
			held = player.getItemInHand(InteractionHand.OFF_HAND);
		}
		if (held.is(ModItems.STEEL_INGOT) && sat.hull() < Satellite.FULL_HULL) {
			if (!player.isCreative()) {
				held.shrink(1);
			}
			net.setHull(id, sat.hull() + REPAIR);
			player.level().playSound(null, player.getX(), player.getY(), player.getZ(), SoundEvents.ANVIL_USE, SoundSource.BLOCKS, 0.8F, 1.4F);
			sat = net.find(id);
		}
		ChatFormatting color = sat.hull() > 60 ? ChatFormatting.GREEN : sat.hull() > 30 ? ChatFormatting.YELLOW : ChatFormatting.RED;
		player.sendOverlayMessage(Component.translatable("message.militarymod.station_status", sat.name(), sat.hull(), crew(server, id)).withStyle(color));
		player.level().playSound(null, player.getX(), player.getY(), player.getZ(), SoundEvents.BEACON_POWER_SELECT, SoundSource.BLOCKS, 0.7F, 1.5F);
	}

	// ------------------------------------------------------------------ gravity and safety

	private static void tick(MinecraftServer server) {
		if (server.getTickCount() % 10 != 0) {
			return;
		}
		SatelliteNetwork net = null;
		for (ServerPlayer p : new ArrayList<>(server.getPlayerList().getPlayers())) {
			if (p.level().dimension() != DIMENSION) {
				removeGravity(p);
				continue;
			}
			if (p.isSpectator()) {
				continue;
			}
			if (net == null) {
				net = SatelliteNetwork.get(server);
			}
			int id = plotId(p.blockPosition());
			Satellite sat = id < 0 ? null : net.find(id);
			if (sat == null || sat.kind() != Satellite.Kind.STATION) {
				evacuate(p, Component.translatable("message.militarymod.station_lost").withStyle(ChatFormatting.RED));
			} else if (!StationBuilder.inside(origin(id), p.blockPosition())) {
				// somebody who got out of the hall (a command, a bug): back in front of the airlock
				BlockPos o = origin(id);
				p.teleportTo(p.level(), o.getX() + StationBuilder.ENTRANCE.x, o.getY() + StationBuilder.ENTRANCE.y, o.getZ() + StationBuilder.ENTRANCE.z, Set.of(), StationBuilder.ENTRANCE_YAW, 5.0F, true);
			} else {
				if (!StationBuilder.hasExit(p.level(), id)) {
					StationBuilder.restoreExit(p.level(), id);
				}
				applyGravity(p);
			}
		}
	}

	private static void applyGravity(ServerPlayer player) {
		AttributeInstance gravity = player.getAttribute(Attributes.GRAVITY);
		if (gravity != null) {
			gravity.addOrUpdateTransientModifier(new AttributeModifier(GRAVITY_ID, GRAVITY_CHANGE, AttributeModifier.Operation.ADD_MULTIPLIED_TOTAL));
		}
		AttributeInstance falling = player.getAttribute(Attributes.FALL_DAMAGE_MULTIPLIER);
		if (falling != null) {
			falling.addOrUpdateTransientModifier(new AttributeModifier(FALLING_ID, -1.0, AttributeModifier.Operation.ADD_MULTIPLIED_TOTAL));
		}
	}

	private static void removeGravity(ServerPlayer player) {
		AttributeInstance gravity = player.getAttribute(Attributes.GRAVITY);
		if (gravity != null) {
			gravity.removeModifier(GRAVITY_ID);
		}
		AttributeInstance falling = player.getAttribute(Attributes.FALL_DAMAGE_MULTIPLIER);
		if (falling != null) {
			falling.removeModifier(FALLING_ID);
		}
	}

	// ------------------------------------------------------------------ where people came from

	/** The place on the ground a person went up from. */
	public record Point(Vec3 pos, float yaw) {
		static final Codec<Point> CODEC = RecordCodecBuilder.create(i -> i.group(
			Vec3.CODEC.fieldOf("pos").forGetter(Point::pos),
			Codec.FLOAT.optionalFieldOf("yaw", 0.0F).forGetter(Point::yaw)).apply(i, Point::new));
	}

	/** Saved with the world: per player the place they went up from, until they come down again. */
	public static final class Returns extends SavedData {
		public static final Codec<Returns> CODEC = RecordCodecBuilder.create(i -> i.group(
			Codec.unboundedMap(UUIDUtil.STRING_CODEC, Point.CODEC).optionalFieldOf("points", Map.of()).forGetter(r -> r.points)).apply(i, Returns::new));
		public static final SavedDataType<Returns> TYPE = new SavedDataType<>(
			MilitaryMod.id("station_returns"), Returns::new, CODEC, DataFixTypes.SAVED_DATA_COMMAND_STORAGE);

		private final Map<UUID, Point> points = new HashMap<>();

		public Returns() {}

		private Returns(Map<UUID, Point> saved) {
			points.putAll(saved);
		}

		public static Returns get(MinecraftServer server) {
			return server.getDataStorage().computeIfAbsent(TYPE);
		}

		void put(UUID player, Point point) {
			points.put(player, point);
			setDirty();
		}

		@Nullable Point remove(UUID player) {
			Point p = points.remove(player);
			if (p != null) {
				setDirty();
			}
			return p;
		}
	}
}
