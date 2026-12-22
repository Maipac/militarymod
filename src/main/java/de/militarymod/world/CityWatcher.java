package de.militarymod.world;

import com.mojang.brigadier.exceptions.CommandSyntaxException;
import de.militarymod.block.SamSiteBlockEntity;
import de.militarymod.block.SentryTurretBlockEntity;
import de.militarymod.entity.CivilianEntity;
import de.militarymod.entity.SoldierEntity;
import de.militarymod.entity.SpecialOps;
import de.militarymod.entity.TankEntity;
import de.militarymod.team.Team;
import de.militarymod.team.Teams;
import de.militarymod.unit.Units;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import net.minecraft.ChatFormatting;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.network.protocol.game.ClientboundSetSubtitleTextPacket;
import net.minecraft.network.protocol.game.ClientboundSetTitleTextPacket;
import net.minecraft.network.protocol.game.ClientboundSetTitlesAnimationPacket;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerBossEvent;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.BossEvent;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.AABB;

/**
 * The server side of the cities while the game runs: greets players at the city limits, lets them free occupied cities by
 * holding the command post, and tells them where cities are ({@code /arsenal city}).
 */
public final class CityWatcher {
	private static final int INTERVAL = 10;
	/** Seconds-long hold of the command post: this many checks. */
	private static final int HOLD = 20;

	private static final Map<UUID, String> LAST_CITY = new HashMap<>();
	private static final Map<String, Siege> SIEGES = new HashMap<>();
	private static int timer;

	/** The fight for one command post. */
	private static final class Siege {
		final ServerBossEvent bar;
		int progress;
		boolean attacked;

		Siege(WorldLayout.City city) {
			this.bar = new ServerBossEvent(UUID.randomUUID(), Component.literal(city.name), BossEvent.BossBarColor.RED,
				BossEvent.BossBarOverlay.NOTCHED_10);
		}
	}

	private CityWatcher() {}

	/** The map of this level, or null if it is not a "Militärwelt". */
	static WorldLayout layout(ServerLevel level) {
		return level.getChunkSource().getGenerator() instanceof MilitaryChunkGenerator generator ? generator.layout() : null;
	}

	static void tick(MinecraftServer server) {
		if (++timer < INTERVAL) {
			return;
		}
		timer = 0;
		ServerLevel level = server.getLevel(Level.OVERWORLD);
		if (level == null) {
			return;
		}
		WorldLayout layout = layout(level);
		if (layout == null) {
			return;
		}
		SIEGES.values().forEach(siege -> siege.attacked = false);
		// units first: a commander who is elsewhere in the city must not lose sight of their fight
		for (Units.Claim claim : Units.claims(level)) {
			unit(level, layout, claim);
		}
		for (ServerPlayer player : level.players()) {
			visit(level, layout, player);
		}
		// a post that nobody holds is slowly retaken
		SIEGES.values().removeIf(siege -> {
			if (!siege.attacked) {
				siege.bar.removeAllPlayers();
				siege.progress = Math.max(0, siege.progress - 1);
				return siege.progress == 0;
			}
			return false;
		});
	}

	private static void visit(ServerLevel level, WorldLayout layout, ServerPlayer player) {
		int x = player.getBlockX();
		int z = player.getBlockZ();
		WorldLayout.City city = layout.cityAt(x, z, 0);
		if (city == null) {
			if (layout.cityAt(x, z, 64) == null) {
				LAST_CITY.remove(player.getUUID());
			}
			return;
		}
		CityState state = CityState.get(level.getServer());
		boolean freed = CityState.isLiberated(city.id());
		if (!city.id().equals(LAST_CITY.put(player.getUUID(), city.id()))) {
			greet(player, city, freed);
		}
		if (!city.occupied) {
			return;
		}
		if (freed) {
			if (level.getGameTime() % 100 < INTERVAL) {
				clearUp(level, city, Team.byName(state.teamOf(city.id())), player);
			}
			return;
		}
		if (!player.isSpectator() && player.isAlive()) {
			assault(level, city, player);
		}
	}

	private static Component kind(WorldLayout.City city) {
		return Component.translatable("city.militarymod.kind." + city.kind.name().toLowerCase(java.util.Locale.ROOT));
	}

	private static void title(ServerPlayer player, Component title, Component subtitle) {
		player.connection.send(new ClientboundSetTitlesAnimationPacket(10, 50, 20));
		player.connection.send(new ClientboundSetSubtitleTextPacket(subtitle));
		player.connection.send(new ClientboundSetTitleTextPacket(title));
	}

	private static void greet(ServerPlayer player, WorldLayout.City city, boolean freed) {
		boolean enemy = city.occupied && !freed && Teams.of(player) != CityBuilder.ENEMY;
		MutableComponent name = Component.literal(city.name).withStyle(enemy ? ChatFormatting.RED : ChatFormatting.WHITE);
		Component subtitle = enemy
			? Component.translatable("message.militarymod.city_occupied", kind(city)).withStyle(ChatFormatting.RED)
			: city.occupied && freed ? Component.translatable("message.militarymod.city_freed", kind(city)).withStyle(ChatFormatting.GREEN)
			: kind(city).copy().withStyle(ChatFormatting.GRAY);
		title(player, name, subtitle);
	}

	/** Soldiers and tanks of the occupation that still stand near the command post. */
	private static int defenders(ServerLevel level, BlockPos post) {
		AABB box = new AABB(post).inflate(40.0, 30.0, 40.0);
		return level.getEntitiesOfClass(SoldierEntity.class, box, s -> s.isAlive() && s.isGarrison() && s.team() == CityBuilder.ENEMY).size()
			+ level.getEntitiesOfClass(TankEntity.class, box, t -> t.isAlive() && t.garrison() == CityBuilder.ENEMY).size();
	}

	private static void assault(ServerLevel level, WorldLayout.City city, ServerPlayer player) {
		if (Teams.of(player) == CityBuilder.ENEMY) {
			return;
		}
		BlockPos post = CityPlan.of(city).garrison.post();
		double dx = player.getX() - post.getX() - 0.5;
		double dz = player.getZ() - post.getZ() - 0.5;
		boolean there = dx * dx + dz * dz <= 14.0 * 14.0 && Math.abs(player.getY() - post.getY()) <= 8.0;
		// the player's special forces can take and hold the post on their own, as long as the commander is in the city
		if (!there && level.isLoaded(post) && SpecialOps.eliteAround(level, player.getUUID(), post, 14.0) < 2) {
			Siege siege = SIEGES.get(city.id());
			if (siege != null && !siege.attacked) {
				siege.bar.removePlayer(player);
			}
			return;
		}
		press(level, city, post, player);
	}

	/** A unit taking a city on its own, or holding one it has: the commander need not be there. */
	private static void unit(ServerLevel level, WorldLayout layout, Units.Claim claim) {
		ServerPlayer owner = claim.owner();
		WorldLayout.City city = layout.cityAt(claim.post().getX(), claim.post().getZ(), 0);
		if (city == null || !city.occupied || Teams.of(owner) == CityBuilder.ENEMY) {
			return;
		}
		if (CityState.isLiberated(city.id())) {
			if (level.getGameTime() % 100 < INTERVAL) {
				clearUp(level, city, Team.byName(CityState.get(level.getServer()).teamOf(city.id())), owner);
			}
		} else if (claim.attacking() && claim.atPost()) {
			press(level, city, CityPlan.of(city).garrison.post(), owner);
		}
	}

	/** One step of the fight for a command post: once the defenders are gone, holding it wins the city. */
	private static void press(ServerLevel level, WorldLayout.City city, BlockPos post, ServerPlayer player) {
		Siege siege = SIEGES.computeIfAbsent(city.id(), k -> new Siege(city));
		siege.bar.addPlayer(player);
		if (siege.attacked) {
			return; // counted already, for another unit or player
		}
		siege.attacked = true;
		int defenders = defenders(level, post);
		if (defenders > 0) {
			siege.bar.setName(Component.translatable("message.militarymod.siege_defenders", city.name, defenders));
		} else {
			siege.progress++;
			siege.bar.setName(Component.translatable("message.militarymod.siege_hold", city.name));
		}
		siege.bar.setProgress(Math.min(1.0F, siege.progress / (float) HOLD));
		if (siege.progress >= HOLD) {
			siege.bar.removeAllPlayers();
			SIEGES.remove(city.id());
			liberate(level, city, player);
		}
	}

	/** The city changes hands: the garrison gives up, guns and flag go over to the liberator. */
	static void liberate(ServerLevel level, WorldLayout.City city, ServerPlayer player) {
		Team team = Teams.of(player);
		CityState.get(level.getServer()).liberate(city.id(), team == null ? "" : team.getSerializedName());
		CityPlan.Garrison garrison = CityPlan.of(city).garrison;
		clearUp(level, city, team, player);
		BlockPos post = garrison.post();
		for (BlockPos cloth : CityBuilder.flagCloth(post)) {
			level.setBlockAndUpdate(cloth, CityBuilder.flag(team));
		}
		// people come out to cheer
		for (CivilianEntity civilian : level.getEntitiesOfClass(CivilianEntity.class, new AABB(post).inflate(80.0, 30.0, 80.0))) {
			civilian.cheer();
		}
		player.giveExperiencePoints(city.kind == WorldLayout.Kind.METROPOLIS ? 300 : city.kind == WorldLayout.Kind.CITY ? 180 : 100);
		level.playSound(null, post, SoundEvents.UI_TOAST_CHALLENGE_COMPLETE, SoundSource.MASTER, 1.0F, 1.0F);
		for (ServerPlayer other : level.getServer().getPlayerList().getPlayers()) {
			other.sendSystemMessage(Component.translatable("message.militarymod.city_liberated", city.name, player.getDisplayName())
				.withStyle(ChatFormatting.GREEN));
		}
		title(player, Component.literal(city.name).withStyle(ChatFormatting.GREEN),
			Component.translatable("message.militarymod.siege_won").withStyle(ChatFormatting.GREEN));
	}

	/** Deals with whatever of the occupation is loaded: soldiers, tanks, sentry guns and missile sites. */
	private static void clearUp(ServerLevel level, WorldLayout.City city, Team team, ServerPlayer player) {
		AABB box = new AABB(city.x - city.half - 24, 40, city.z - city.half - 24, city.x + city.half + 24, 200, city.z + city.half + 24);
		for (SoldierEntity soldier : level.getEntitiesOfClass(SoldierEntity.class, box,
			s -> s.isAlive() && s.isGarrison() && s.team() == CityBuilder.ENEMY && s.getVehicle() == null)) {
			if (team != null && team != CityBuilder.ENEMY) {
				soldier.changeTeam(team);
				soldier.setGarrison(false);
				soldier.orderGuard(soldier.blockPosition(), 12);
			} else {
				level.sendParticles(ParticleTypes.POOF, soldier.getX(), soldier.getY() + 1.0, soldier.getZ(), 8, 0.3, 0.6, 0.3, 0.02);
				soldier.discard();
			}
		}
		for (TankEntity tank : level.getEntitiesOfClass(TankEntity.class, box, t -> t.isAlive() && t.garrison() == CityBuilder.ENEMY)) {
			tank.setGarrison(team == CityBuilder.ENEMY ? null : team);
		}
		CityPlan.Garrison garrison = CityPlan.of(city).garrison;
		for (CityPlan.Gun gun : garrison.guns()) {
			BlockPos at = gun.pos().above();
			if (level.isLoaded(at) && level.getBlockEntity(at) instanceof SentryTurretBlockEntity turret && turret.team() == CityBuilder.ENEMY) {
				turret.setTeam(team);
				turret.setOwner(player.getUUID());
			}
		}
		for (BlockPos at : garrison.sams()) {
			if (level.isLoaded(at) && level.getBlockEntity(at) instanceof SamSiteBlockEntity sam && sam.team() == CityBuilder.ENEMY) {
				sam.setTeam(team);
				sam.setOwner(player.getUUID());
			}
		}
	}

	static void clear() {
		SIEGES.values().forEach(siege -> siege.bar.removeAllPlayers());
		SIEGES.clear();
		LAST_CITY.clear();
	}

	// ------------------------------------------------------------------ /arsenal city

	static void register() {
		net.fabricmc.fabric.api.command.v2.CommandRegistrationCallback.EVENT.register((dispatcher, registryAccess, environment) ->
			dispatcher.register(Commands.literal("arsenal").then(Commands.literal("city")
				.executes(ctx -> list(ctx.getSource(), false))
				.then(Commands.literal("occupied").executes(ctx -> list(ctx.getSource(), true))))));
	}

	private static int list(CommandSourceStack source, boolean occupiedOnly) throws CommandSyntaxException {
		ServerPlayer player = source.getPlayerOrException();
		ServerLevel level = player.level();
		WorldLayout layout = level.dimension() == Level.OVERWORLD ? layout(level) : null;
		if (layout == null) {
			source.sendFailure(Component.translatable("message.militarymod.city_wrong_world"));
			return 0;
		}
		int x = player.getBlockX();
		int z = player.getBlockZ();
		List<WorldLayout.City> cities = new ArrayList<>(layout.citiesAround(x, z, 3));
		if (occupiedOnly) {
			cities.removeIf(c -> !c.occupied || CityState.isLiberated(c.id()));
		}
		cities.sort(Comparator.comparingDouble(c -> Math.hypot(c.x - x, c.z - z)));
		int count = Math.min(6, cities.size());
		source.sendSuccess(() -> Component.translatable("message.militarymod.city_list").withStyle(ChatFormatting.GOLD), false);
		for (WorldLayout.City city : cities.subList(0, count)) {
			int distance = (int) Math.hypot(city.x - x, city.z - z);
			// compass: 0 north, going clockwise in eighths
			int heading = Math.floorMod((int) Math.round(Math.atan2(city.x - x, z - city.z) / (Math.PI / 4.0)), 8);
			boolean enemy = city.occupied && !CityState.isLiberated(city.id());
			source.sendSuccess(() -> {
				MutableComponent line = Component.translatable("message.militarymod.city_line", city.name, kind(city), distance,
					Component.translatable("compass." + heading), city.x, city.z);
				if (enemy) {
					line.append(Component.literal(" ")).append(Component.translatable("message.militarymod.city_tag_occupied").withStyle(ChatFormatting.RED));
				}
				return line;
			}, false);
		}
		return count;
	}
}
