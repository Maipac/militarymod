package de.militarymod.entity;

import de.militarymod.ModGameRules;
import de.militarymod.team.Team;
import de.militarymod.team.Teams;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.BlockTags;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;
import net.minecraft.world.Difficulty;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.pathfinder.Path;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.gamerules.GameRules;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.entity.EntityTypeTest;
import net.minecraft.world.phys.Vec3;
import org.jspecify.annotations.Nullable;

/**
 * Roaming enemy patrols: every few minutes a squad of soldiers (now and then in a jeep or an armoured personnel
 * carrier) appears out of sight of a player and marches a route that leads past him and back. They fight for one
 * of the four teams, so they are foes of every player who is not in that team. A patrol vanishes when no player is
 * near any more. The game rule {@code militarymod:enemy_patrols} switches them off.
 */
public final class PatrolSpawner {
	/** What a patrol consists of. */
	public enum Kind {
		/** Three to six soldiers on foot. */
		FOOT,
		/** Two soldiers in a reconnaissance jeep. */
		JEEP,
		/** Four soldiers in an armoured personnel carrier. */
		APC
	}

	/** What a spawned patrol looks like, for the command that calls one. */
	public record Result(Kind kind, Team team, int soldiers, BlockPos pos) {}

	/** Patrols vanish when no player is this near. */
	public static final double DESPAWN_DISTANCE = 144.0;

	/** Ticks between two patrols of a world: 7.5 to 15 minutes, the first one after 3 to 6. */
	private static final int FIRST_DELAY = 3600;
	private static final int DELAY = 9000;
	private static final int RETRY_DELAY = 1200;
	/** At most this many patrol soldiers in a world, and none new within this distance of a patrol. */
	private static final int MAX_PATROL_SOLDIERS = 14;
	private static final double CROWDED = 160.0;
	/** Where a patrol appears around a player. */
	private static final double MIN_DISTANCE = 58.0;
	private static final double MAX_DISTANCE = 86.0;
	/** The patrol's route: waypoints and the distance between them (soldiers, vehicles). */
	private static final int WAYPOINTS = 5;
	private static final double LEG_FOOT = 24.0;
	private static final double LEG_VEHICLE = 20.0;

	private static final Map<ResourceKey<Level>, Integer> COUNTDOWN = new HashMap<>();

	private PatrolSpawner() {}

	public static void clear() {
		COUNTDOWN.clear();
	}

	// ------------------------------------------------------------------ timing

	public static void tick(MinecraftServer server) {
		ServerLevel level = server.overworld();
		int left = COUNTDOWN.getOrDefault(level.dimension(), -1);
		if (left < 0) {
			left = FIRST_DELAY + level.getRandom().nextInt(FIRST_DELAY);
		}
		if (--left > 0) {
			COUNTDOWN.put(level.dimension(), left);
			return;
		}
		COUNTDOWN.put(level.dimension(), trySpawn(level) ? DELAY + level.getRandom().nextInt(DELAY) : RETRY_DELAY);
	}

	private static boolean trySpawn(ServerLevel level) {
		if (!level.getGameRules().get(ModGameRules.ENEMY_PATROLS) || !level.getGameRules().get(GameRules.SPAWN_MOBS)
			|| level.getDifficulty() == Difficulty.PEACEFUL) {
			return false;
		}
		List<ServerPlayer> players = new ArrayList<>();
		for (ServerPlayer p : level.players()) {
			if (p.isAlive() && !p.isSpectator()) {
				players.add(p);
			}
		}
		if (players.isEmpty()) {
			return false;
		}
		List<? extends SoldierEntity> patrolSoldiers = level.getEntities(EntityTypeTest.forClass(SoldierEntity.class), SoldierEntity::isPatrol);
		if (patrolSoldiers.size() >= MAX_PATROL_SOLDIERS) {
			return false;
		}
		RandomSource random = level.getRandom();
		ServerPlayer player = players.get(random.nextInt(players.size()));
		for (SoldierEntity soldier : patrolSoldiers) {
			if (soldier.distanceToSqr(player) < CROWDED * CROWDED) {
				return false; // there is a patrol around him already
			}
		}
		int roll = random.nextInt(100);
		Kind kind = roll < 78 ? Kind.FOOT : roll < 93 ? Kind.JEEP : Kind.APC;
		return spawn(level, player, kind, MIN_DISTANCE, MAX_DISTANCE) != null;
	}

	// ------------------------------------------------------------------ spawning

	/** Puts a patrol of the given kind {@code minDistance} to {@code maxDistance} blocks away from the player, or returns null when there is no good place. */
	public static @Nullable Result spawn(ServerLevel level, ServerPlayer player, Kind kind, double minDistance, double maxDistance) {
		RandomSource random = level.getRandom();
		int radius = kind == Kind.FOOT ? 0 : 1;
		double leg = kind == Kind.FOOT ? LEG_FOOT : LEG_VEHICLE;
		for (int attempt = 0; attempt < 24; attempt++) {
			double angle = random.nextDouble() * Math.PI * 2.0;
			double distance = minDistance + random.nextDouble() * (maxDistance - minDistance);
			BlockPos start = standable(level, Mth.floor(player.getX() + Math.cos(angle) * distance), Mth.floor(player.getZ() + Math.sin(angle) * distance), radius);
			if (start == null || Math.abs(start.getY() - player.getBlockY()) > 28) {
				continue;
			}
			List<BlockPos> route = route(level, start, player.position(), leg, random);
			if (route == null) {
				continue;
			}
			Team team = pickTeam(player, random);
			int soldiers = switch (kind) {
				case FOOT -> spawnOnFoot(level, start, route, team, random);
				case JEEP -> spawnMotorized(level, ModEntities.RECON_JEEP, 0.8, start, route, team,
					List.of(SoldierEntity.Role.RIFLEMAN, SoldierEntity.Role.GUNNER), random);
				case APC -> spawnMotorized(level, ModEntities.TROOP_CARRIER, 1.0, start, route, team,
					List.of(SoldierEntity.Role.RIFLEMAN, SoldierEntity.Role.GUNNER, SoldierEntity.Role.RIFLEMAN,
						random.nextBoolean() ? SoldierEntity.Role.SNIPER : SoldierEntity.Role.MEDIC), random);
			};
			if (soldiers > 0) {
				return new Result(kind, team, soldiers, start);
			}
		}
		return null;
	}

	/** A team that is a foe of the player (any team when he has none). */
	private static Team pickTeam(Player player, RandomSource random) {
		Team mine = Teams.of(player);
		List<Team> foes = new ArrayList<>();
		for (Team t : Team.values()) {
			if (t != mine) {
				foes.add(t);
			}
		}
		return foes.get(random.nextInt(foes.size()));
	}

	private static int spawnOnFoot(ServerLevel level, BlockPos start, List<BlockPos> route, Team team, RandomSource random) {
		List<SoldierEntity.Role> roles = new ArrayList<>(List.of(SoldierEntity.Role.RIFLEMAN, SoldierEntity.Role.RIFLEMAN, SoldierEntity.Role.GUNNER));
		if (random.nextInt(100) < 55) {
			roles.add(SoldierEntity.Role.MEDIC);
		}
		if (random.nextInt(100) < 35) {
			roles.add(SoldierEntity.Role.SNIPER);
		}
		if (random.nextInt(100) < 35) {
			roles.add(SoldierEntity.Role.RIFLEMAN);
		}
		long squad = random.nextLong();
		float yaw = yawTo(start, route.get(0));
		int count = 0;
		for (SoldierEntity.Role role : roles) {
			// loose column: everyone a little to the side and behind the leader, and with his own small detour on the route
			BlockPos place = jitter(level, start, 2, random);
			SoldierEntity soldier = create(level, team, role, squad, route, random);
			if (soldier == null) {
				continue;
			}
			soldier.snapTo(place.getX() + 0.5, place.getY(), place.getZ() + 0.5, yaw, 0.0F);
			soldier.setYHeadRot(yaw);
			soldier.setYBodyRot(yaw);
			level.addFreshEntity(soldier);
			count++;
		}
		return count;
	}

	private static <V extends ConvoyVehicleEntity> int spawnMotorized(ServerLevel level, EntityType<V> type, double speed, BlockPos start,
			List<BlockPos> route, Team team, List<SoldierEntity.Role> roles, RandomSource random) {
		V vehicle = type.create(level, EntitySpawnReason.PATROL);
		if (vehicle == null) {
			return 0;
		}
		float yaw = yawTo(start, route.get(0));
		vehicle.snapTo(start.getX() + 0.5, start.getY(), start.getZ() + 0.5, yaw, 0.0F);
		vehicle.startPatrol(route, speed);
		// it has to be able to get going at all: a way to the first waypoint
		BlockPos first = route.get(0);
		vehicle.setOnGround(true); // a path is only planned for something that stands on the ground
		Path way = vehicle.getNavigation().createPath(first.getX() + 0.5, first.getY(), first.getZ() + 0.5, 0);
		if (way == null || !way.canReach()) {
			vehicle.discard();
			return 0;
		}
		level.addFreshEntity(vehicle);
		long squad = random.nextLong();
		int count = 0;
		for (SoldierEntity.Role role : roles) {
			SoldierEntity soldier = create(level, team, role, squad, route, random);
			if (soldier == null) {
				continue;
			}
			soldier.snapTo(vehicle.getX(), vehicle.getY(), vehicle.getZ(), yaw, 0.0F);
			level.addFreshEntity(soldier);
			if (soldier.startRiding(vehicle, true, false)) {
				count++;
			} else {
				soldier.discard();
			}
		}
		if (count == 0) {
			vehicle.discard();
		}
		return count;
	}

	private static @Nullable SoldierEntity create(ServerLevel level, Team team, SoldierEntity.Role role, long squad, List<BlockPos> route, RandomSource random) {
		SoldierEntity soldier = ModEntities.SOLDIER.create(level, EntitySpawnReason.PATROL);
		if (soldier == null) {
			return null;
		}
		soldier.setup(team, role);
		soldier.setGarrison(true);
		soldier.setPatrol(squad);
		List<BlockPos> own = new ArrayList<>();
		for (BlockPos p : route) {
			own.add(jitter(level, p, 2, random));
		}
		soldier.orderPatrol(own);
		return soldier;
	}

	private static float yawTo(BlockPos from, BlockPos to) {
		return (float) (Mth.atan2(to.getZ() - from.getZ(), to.getX() - from.getX()) * Mth.RAD_TO_DEG) - 90.0F;
	}

	/** A standable place up to {@code spread} blocks beside {@code pos}, or {@code pos} itself. */
	private static BlockPos jitter(ServerLevel level, BlockPos pos, int spread, RandomSource random) {
		BlockPos p = standable(level, pos.getX() + random.nextInt(spread * 2 + 1) - spread, pos.getZ() + random.nextInt(spread * 2 + 1) - spread, 0);
		return p != null && Math.abs(p.getY() - pos.getY()) <= 2 ? p : pos;
	}

	// ------------------------------------------------------------------ route

	/**
	 * A route that leads from {@code start} roughly towards {@code target} (a little to one side, so the patrol passes
	 * him) and, from the last waypoint, back the same way: the patrol keeps walking up and down it.
	 */
	private static @Nullable List<BlockPos> route(ServerLevel level, BlockPos start, Vec3 target, double leg, RandomSource random) {
		double heading = Math.atan2(target.z - start.getZ(), target.x - start.getX()) + Math.toRadians(random.nextInt(61) - 30);
		List<BlockPos> points = new ArrayList<>();
		BlockPos here = start;
		for (int i = 0; i < WAYPOINTS; i++) {
			BlockPos next = null;
			for (int attempt = 0; attempt < 6 && next == null; attempt++) {
				double h = heading + Math.toRadians((random.nextInt(61) - 30) * (1.0 + attempt * 0.5));
				double d = leg * (0.8 + random.nextDouble() * 0.4);
				BlockPos p = standable(level, Mth.floor(here.getX() + 0.5 + Math.cos(h) * d), Mth.floor(here.getZ() + 0.5 + Math.sin(h) * d), 0);
				if (p != null && Math.abs(p.getY() - here.getY()) <= 5) {
					next = p;
				}
			}
			if (next == null) {
				break;
			}
			points.add(next);
			here = next;
		}
		if (points.size() < 3) {
			return null;
		}
		List<BlockPos> full = new ArrayList<>(points);
		for (int i = points.size() - 2; i >= 1; i--) {
			full.add(points.get(i));
		}
		return full;
	}

	/**
	 * The place on the surface at {@code x, z} where something can stand (a square of {@code 2 * radius + 1} blocks, even
	 * ground), or null. Only looks at ground that the server simulates: asking for the height of any other would load it.
	 */
	private static @Nullable BlockPos standable(ServerLevel level, int x, int z, int radius) {
		if (!level.isPositionEntityTicking(new BlockPos(x, level.getMinY(), z))) {
			return null;
		}
		int y = level.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, x, z);
		for (int dx = -radius; dx <= radius; dx++) {
			for (int dz = -radius; dz <= radius; dz++) {
				if (!level.isPositionEntityTicking(new BlockPos(x + dx, level.getMinY(), z + dz))) {
					return null;
				}
				int h = level.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, x + dx, z + dz);
				if (Math.abs(h - y) > 1 || !footing(level, new BlockPos(x + dx, h, z + dz))) {
					return null;
				}
			}
		}
		return new BlockPos(x, y, z);
	}

	/** Solid ground below, free room (two blocks) above, no liquid and nothing that hurts. */
	private static boolean footing(ServerLevel level, BlockPos feet) {
		if (!level.isInWorldBounds(feet)) {
			return false;
		}
		BlockState below = level.getBlockState(feet.below());
		BlockState at = level.getBlockState(feet);
		return below.isFaceSturdy(level, feet.below(), Direction.UP) && !below.is(BlockTags.LEAVES) && !below.is(BlockTags.LOGS)
			&& !below.is(Blocks.MAGMA_BLOCK) && !below.is(BlockTags.ICE)
			&& level.getFluidState(feet).isEmpty() && level.getFluidState(feet.below()).isEmpty()
			&& at.getCollisionShape(level, feet).isEmpty() && !at.is(BlockTags.FIRE) && !at.is(Blocks.SWEET_BERRY_BUSH) && !at.is(Blocks.WITHER_ROSE)
			&& level.getBlockState(feet.above()).getCollisionShape(level, feet.above()).isEmpty();
	}
}
