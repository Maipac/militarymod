package de.militarymod.block;

import de.militarymod.entity.ExplosiveProjectile;
import de.militarymod.entity.FighterJetEntity;
import de.militarymod.entity.InterceptorMissile;
import de.militarymod.entity.LongRangeMissile;
import de.militarymod.entity.MissileTruckEntity;
import de.militarymod.entity.TankEntity;
import de.militarymod.missile.Emitters;
import de.militarymod.network.ModNetworking;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.monster.Enemy;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

/** Scans a {@link #RANGE} block radius once a second; missiles switch the redstone alarm on. */
public class RadarStationBlockEntity extends BlockEntity {
	public static final int RANGE = 192;
	public static final int MAX_CONTACTS = 96;
	public static final int TYPE_MISSILE = 0;
	public static final int TYPE_ROCKET = 1;
	public static final int TYPE_AIRCRAFT = 2;
	public static final int TYPE_VEHICLE = 3;
	public static final int TYPE_PLAYER = 4;
	public static final int TYPE_HOSTILE = 5;
	public static final int TYPE_SHIP = 6;
	/** Defence towers: somebody else's, and the viewer's own (or their team's). */
	public static final int TYPE_TOWER = 7;
	public static final int TYPE_OWN_TOWER = 8;
	private static final int MAX_TOWERS = 64;

	private int scanTimer;

	public RadarStationBlockEntity(BlockPos pos, BlockState state) {
		super(ModBlocks.RADAR_STATION_ENTITY, pos, state);
	}

	/** For radars built on this one (the long-range radar has its own block entity type). */
	protected RadarStationBlockEntity(BlockEntityType<?> type, BlockPos pos, BlockState state) {
		super(type, pos, state);
	}

	/** Radius of the radar picture in blocks. */
	public int range() {
		return RANGE;
	}

	/** Radius within which ground contacts (vehicles, ships, players, monsters) show up; aircraft and missiles use {@link #range()}. */
	protected int groundRange() {
		return range();
	}

	public static void serverTick(Level level, BlockPos pos, BlockState state, RadarStationBlockEntity be) {
		if (!(level instanceof ServerLevel server) || --be.scanTimer > 0) {
			return;
		}
		be.scanTimer = 20;
		boolean threat = !server.getEntitiesOfClass(LongRangeMissile.class, be.scanBox(), Entity::isAlive).isEmpty();
		if (threat != state.getValue(RadarStationBlock.ALERT)) {
			server.setBlock(pos, state.setValue(RadarStationBlock.ALERT, threat), Block.UPDATE_ALL);
			if (threat) {
				server.playSound(null, pos, SoundEvents.NOTE_BLOCK_BELL.value(), SoundSource.BLOCKS, 2.0F, 0.5F);
				for (ServerPlayer p : server.players()) {
					if (p.blockPosition().distSqr(pos) < 48 * 48) {
						p.sendOverlayMessage(Component.translatable("message.militarymod.radar_alert").withStyle(ChatFormatting.RED, ChatFormatting.BOLD));
					}
				}
			}
		} else if (threat && server.getGameTime() % 40 == 0) {
			server.playSound(null, pos, SoundEvents.NOTE_BLOCK_BELL.value(), SoundSource.BLOCKS, 2.0F, 0.5F);
		}
	}

	private AABB scanBox() {
		BlockPos p = this.worldPosition;
		return new AABB(p.getX() - RANGE, p.getY() - 96, p.getZ() - RANGE, p.getX() + RANGE + 1, p.getY() + 640, p.getZ() + RANGE + 1);
	}

	public List<ModNetworking.RadarContact> scan(ServerLevel level, ServerPlayer viewer) {
		Vec3 c = Vec3.atBottomCenterOf(this.worldPosition);
		// towers first, so that whatever moves is drawn on top of them
		List<ModNetworking.RadarContact> out = towers(level, c, groundRange(), viewer);
		for (Entity e : scanEntities(level, c, null, range(), groundRange(), MAX_CONTACTS, 160)) {
			out.add(contact(e, c));
		}
		return out;
	}

	/** The defence towers a radar at {@code c} shows. */
	private static List<ModNetworking.RadarContact> towers(ServerLevel level, Vec3 c, double range, ServerPlayer viewer) {
		List<ModNetworking.RadarContact> out = new ArrayList<>();
		for (BlockEntity tower : Emitters.towers(level, c, range)) {
			out.add(DefenceTowers.contact(tower, c, viewer));
			if (out.size() >= MAX_TOWERS) {
				break;
			}
		}
		return out;
	}

	/** Radar picture within {@link #RANGE} blocks of {@code c}, positions relative to it; {@code self} is left out. */
	public static List<ModNetworking.RadarContact> scanAround(ServerLevel level, Vec3 c, @org.jspecify.annotations.Nullable Entity self,
		ServerPlayer viewer) {
		List<ModNetworking.RadarContact> out = towers(level, c, RANGE, viewer);
		for (Entity e : scanEntities(level, c, self, RANGE, MAX_CONTACTS, 160)) {
			out.add(contact(e, c));
		}
		return out;
	}

	/** Aircraft and missiles within {@code range} blocks of {@code c} that a radar picks up (the nearest first, at most {@link #MAX_CONTACTS}). */
	public static List<Entity> airTracks(ServerLevel level, Vec3 c, double range) {
		List<Entity> out = new ArrayList<>();
		for (Entity e : scanEntities(level, c, null, range, 0.0, MAX_CONTACTS, 160)) {
			if (isAir(radarType(e))) {
				out.add(e);
			}
		}
		return out;
	}

	/** Like {@link #scanAround} with entity ids, so contacts can be marked as targets. */
	public static List<ModNetworking.TrackContact> scanTracks(ServerLevel level, Vec3 c, @org.jspecify.annotations.Nullable Entity self, double range, int max) {
		return scanTracks(level, c, self, range, max, 160);
	}

	/** Like the above, for a radar that looks {@code below} blocks down (a high-flying aircraft). */
	public static List<ModNetworking.TrackContact> scanTracks(ServerLevel level, Vec3 c, @org.jspecify.annotations.Nullable Entity self, double range, int max, int below) {
		List<ModNetworking.TrackContact> out = new ArrayList<>();
		for (Entity e : scanEntities(level, c, self, range, max, below)) {
			out.add(new ModNetworking.TrackContact(e.getId(), contact(e, c)));
		}
		return out;
	}

	private static List<Entity> scanEntities(ServerLevel level, Vec3 c, @org.jspecify.annotations.Nullable Entity self, double range, int max, int below) {
		return scanEntities(level, c, self, range, range, max, below);
	}

	/** Aircraft and missiles are seen out to {@code range}, everything else only out to {@code groundRange}. */
	private static List<Entity> scanEntities(ServerLevel level, Vec3 c, @org.jspecify.annotations.Nullable Entity self, double range, double groundRange, int max, int below) {
		AABB box = new AABB(c.x - range, c.y - below, c.z - range, c.x + range, c.y + 640, c.z + range);
		// a small radar signature shrinks the range at which an entity shows up
		List<Entity> entities = level.getEntities(self, box, e -> e.isAlive() && radarType(e) >= 0 && e.getRootVehicle() != self && !de.militarymod.entity.Stealth.invisible(e)
			&& (e.getX() - c.x) * (e.getX() - c.x) + (e.getZ() - c.z) * (e.getZ() - c.z)
				<= Math.pow(de.militarymod.entity.Stealth.detectionRange(e, isAir(radarType(e)) ? range : groundRange), 2));
		// a ship ranks with the vehicles, so a crowd of monsters cannot push it off the screen
		entities.sort(Comparator.comparingInt((Entity e) -> radarType(e) == TYPE_SHIP ? TYPE_VEHICLE : radarType(e))
			.thenComparingDouble(e -> (e.getX() - c.x) * (e.getX() - c.x) + (e.getZ() - c.z) * (e.getZ() - c.z)));
		return entities.size() > max ? entities.subList(0, max) : entities;
	}

	/** Missiles and aircraft: what the long-range radar sees far out. */
	public static boolean isAir(int type) {
		return type == TYPE_MISSILE || type == TYPE_AIRCRAFT;
	}

	private static ModNetworking.RadarContact contact(Entity e, Vec3 c) {
		int type = radarType(e);
		String label = e instanceof Player p ? p.getGameProfile().name() : e.getType().getDescriptionId();
		Vec3 v = e.getDeltaMovement();
		float tx = Float.NaN;
		float tz = Float.NaN;
		if (e instanceof LongRangeMissile m && m.phase() != LongRangeMissile.ASCENT && m.target() != null) {
			tx = (float) (m.target().x - c.x);
			tz = (float) (m.target().z - c.z);
		}
		// a ship's position is its keel: report the sea surface
		int y = e instanceof de.militarymod.entity.ShipEntity ? (int) Math.round(e.getY() + de.militarymod.entity.ShipEntity.DRAFT)
			: e instanceof de.militarymod.entity.AswBoatEntity ? (int) Math.round(e.getY() + de.militarymod.entity.AswBoatEntity.DRAFT) : (int) e.getY();
		return new ModNetworking.RadarContact(type, (float) (e.getX() - c.x), (float) (e.getZ() - c.z), y, label,
			(float) v.x, (float) v.z, tx, tz);
	}

	/** Radar class of an entity, or -1 when the radar ignores it. */
	public static int radarType(Entity e) {
		if (e instanceof LongRangeMissile) {
			return TYPE_MISSILE;
		}
		if (e instanceof InterceptorMissile || e instanceof ExplosiveProjectile || e instanceof de.militarymod.entity.SamMissile) {
			return TYPE_ROCKET;
		}
		if (e instanceof FighterJetEntity || e instanceof de.militarymod.entity.GunshipEntity || e instanceof de.militarymod.entity.AttackHelicopterEntity) {
			return TYPE_AIRCRAFT;
		}
		if (e instanceof TankEntity || e instanceof MissileTruckEntity || e instanceof de.militarymod.entity.ConvoyVehicleEntity) {
			return TYPE_VEHICLE;
		}
		if (e instanceof de.militarymod.entity.ShipEntity || e instanceof de.militarymod.entity.SubmarineEntity || e instanceof de.militarymod.entity.AswBoatEntity) {
			return TYPE_SHIP;
		}
		if (e instanceof Player p) {
			return p.isSpectator() || p.getVehicle() != null ? -1 : TYPE_PLAYER;
		}
		if (e instanceof de.militarymod.entity.SoldierEntity) {
			return TYPE_PLAYER;
		}
		if (e instanceof Enemy) {
			return TYPE_HOSTILE;
		}
		return -1;
	}

	/**
	 * A point picked on the scope of a radar station (or of the radar vehicle {@code entityId}) goes onto the target
	 * memory the player carries. Contacts keep their height; under a flying contact (or a bare point) the ground is
	 * taken. Anything outside the radar's range or the player's reach is ignored.
	 */
	public static void storeTarget(ServerPlayer player, BlockPos pos, int entityId, int x, int y, int z, boolean ground) {
		ServerLevel level = player.level();
		Vec3 centre;
		double reach = RANGE + 16.0;
		if (entityId >= 0) {
			if (!(player.getVehicle() instanceof de.militarymod.entity.CommandVehicleEntity vehicle) || vehicle.getId() != entityId || !vehicle.deployed()) {
				return;
			}
			centre = vehicle.position();
		} else {
			if (!player.blockPosition().closerThan(pos, 10.0) || !(level.getBlockEntity(pos) instanceof RadarStationBlockEntity radar)) {
				return;
			}
			centre = Vec3.atBottomCenterOf(pos);
			reach = radar.range() + 16.0;
		}
		double dx = x + 0.5 - centre.x;
		double dz = z + 0.5 - centre.z;
		if (dx * dx + dz * dz > reach * reach || !level.getWorldBorder().isWithinBounds(x + 0.5, z + 0.5)) {
			return;
		}
		int ty;
		if (ground || y == Integer.MIN_VALUE) {
			ty = level.hasChunk(x >> 4, z >> 4) ? level.getHeight(net.minecraft.world.level.levelgen.Heightmap.Types.MOTION_BLOCKING, x, z) : level.getSeaLevel();
		} else {
			ty = net.minecraft.util.Mth.clamp(y, level.getMinY(), level.getMaxY());
		}
		de.militarymod.item.TargetMemoryItem.storeAndSay(player, new BlockPos(x, ty, z));
	}

	public void sendScreen(ServerPlayer player) {
		if (player.level() instanceof ServerLevel level) {
			ServerPlayNetworking.send(player, new ModNetworking.RadarDataPayload(this.worldPosition, scan(level, player), -1, Float.NaN, Float.NaN, 0.0F, range()));
		}
	}
}
