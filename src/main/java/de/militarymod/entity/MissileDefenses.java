package de.militarymod.entity;

import de.militarymod.missile.MissileType;
import java.util.List;
import java.util.Map;
import java.util.function.Predicate;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.phys.Vec3;
import org.jspecify.annotations.Nullable;

/**
 * Threat picking of the anti-missile defence of a mobile platform: long-range missiles whose impact point lies in the
 * protected zone, rockets and shells that would come down on the platform itself, and armed drones that are flown at
 * it. The same rules as the destroyer's interceptors.
 */
public final class MissileDefenses {
	/** Missiles are picked up this far out. */
	public static final double RANGE = 220.0;
	private static final int LOOKAHEAD = 140;
	/** Armed drones are engaged this far out (horizontally). */
	public static final double DRONE_RANGE = 110.0;
	/** A drone that would pass the platform closer than this is a threat. */
	private static final double DRONE_MISS = 40.0;
	/** A drone slower than this hovers: it is not on an attack run. */
	private static final double DRONE_MIN_SPEED = 0.25;
	/** Weapon entities that can be shot down: rockets and the high-arcing artillery shells. */
	private static final List<EntityType<ExplosiveProjectile>> SHOOT_DOWN = List.of(ModEntities.ROCKET, ModEntities.GUIDED_MISSILE,
		ModEntities.ARTILLERY_ROCKET, ModEntities.HOWITZER_SHELL, ModEntities.MORTAR_SHELL);

	private MissileDefenses() {}

	/**
	 * The threat that hits first, or null. {@code engaged} maps the entity id of a threat to the number of interceptors
	 * already sent at it; {@code friendlyShot} filters out what the own side fired and {@code friendlyDrone} the own
	 * side's drones. Missiles and shells come first, an armed drone is only picked when nothing else is coming.
	 */
	public static @Nullable Entity pickThreat(ServerLevel level, Vec3 center, double zoneRadius, double shellRadius, Map<Integer, Integer> engaged,
		Predicate<ExplosiveProjectile> friendlyShot, Predicate<DroneEntity> friendlyDrone) {
		Entity threat = null;
		double soonest = Double.MAX_VALUE;
		List<? extends LongRangeMissile> missiles = level.getEntities(ModEntities.LONG_RANGE_MISSILE,
			m -> engaged.getOrDefault(m.getId(), 0) < m.missileType().interceptorsPerThreat()
				&& (m.phase() == LongRangeMissile.DESCENT || m.phase() == LongRangeMissile.DIRECT && m.tickCount > 10)
				&& horizontalDistance(m.position(), center) < RANGE && horizontalDistance(m.target(), center) < zoneRadius);
		for (LongRangeMissile m : missiles) {
			double ticks = m.phase() == LongRangeMissile.DIRECT ? horizontalDistance(m.position(), m.target()) / LongRangeMissile.DIRECT_SPEED
				: (m.getY() - m.target().y) / 3.0;
			if (ticks < soonest) {
				soonest = ticks;
				threat = m;
			}
		}
		for (EntityType<ExplosiveProjectile> shellType : SHOOT_DOWN) {
			for (ExplosiveProjectile p : level.getEntities(shellType, p -> engaged.getOrDefault(p.getId(), 0) < 1 && !friendlyShot.test(p))) {
				double ticks = ticksToZone(p, center, shellRadius);
				if (ticks >= 0 && ticks < soonest) {
					soonest = ticks;
					threat = p;
				}
			}
		}
		return threat != null ? threat : pickDrone(level, center, engaged, friendlyDrone);
	}

	/**
	 * The nearest armed (kamikaze drone or falcon) drone that somebody is flying towards {@code center}, or null. Reconnaissance drones
	 * carry no warhead, and one that hovers or flies away is no attack: only the SAMs bother with those.
	 */
	public static @Nullable Entity pickDrone(ServerLevel level, Vec3 center, Map<Integer, Integer> engaged, Predicate<DroneEntity> friendlyDrone) {
		DroneEntity best = null;
		double nearest = Double.MAX_VALUE;
		for (EntityType<DroneEntity> type : List.of(ModEntities.KAMIKAZE_DRONE, ModEntities.FALCON_DRONE)) {
			for (DroneEntity d : level.getEntities(type, drone -> drone.piloted() && engaged.getOrDefault(drone.getId(), 0) < 1 && !friendlyDrone.test(drone))) {
				double distance = horizontalDistance(d.position(), center);
				if (distance < nearest && distance < DRONE_RANGE && attacks(d, center)) {
					nearest = distance;
					best = d;
				}
			}
		}
		return best;
	}

	/** Close-in defence: how many ticks a threat needs to hurt before the next one is more urgent. Reconnaissance drones come last. */
	private static final double RECON_URGENCY = 1000.0;
	/** The target the gun is already on counts this many ticks more urgent, so it does not jump between two similar threats. */
	private static final double KEEP_BONUS = 8.0;

	/**
	 * Threat picking of the close-in gun (C-RAM): rockets and shells that will come down on the zone around {@code center},
	 * cruise missiles in their final approach, armed drones that are flown at it and, last, reconnaissance drones. The most urgent
	 * one wins. Only what is closer than {@code range} (in all three directions), not hidden from the gun and not the own
	 * side's is considered. {@code keep} is the target the gun is on right now.
	 */
	public static @Nullable Entity pickClose(ServerLevel level, Vec3 center, double range, double zone, boolean drones, @Nullable Entity keep,
		Predicate<Entity> reachable, Predicate<ExplosiveProjectile> friendlyShot, Predicate<DroneEntity> friendlyDrone) {
		Entity best = null;
		double bestUrgency = Double.MAX_VALUE;
		for (EntityType<ExplosiveProjectile> shellType : SHOOT_DOWN) {
			for (ExplosiveProjectile p : level.getEntities(shellType, p -> p.position().distanceToSqr(center) < range * range && !friendlyShot.test(p))) {
				double ticks = ticksToZone(p, center, zone, range);
				if (ticks >= 0 && urgency(ticks, p, keep) < bestUrgency && reachable.test(p)) {
					bestUrgency = urgency(ticks, p, keep);
					best = p;
				}
			}
		}
		for (LongRangeMissile m : level.getEntities(ModEntities.LONG_RANGE_MISSILE, m -> m.missileType() == MissileType.CRUISE && m.phase() == LongRangeMissile.DIRECT
			&& m.tickCount > 10 && m.position().distanceToSqr(center) < range * range && horizontalDistance(m.target(), center) < zone)) {
			double ticks = horizontalDistance(m.position(), m.target()) / LongRangeMissile.DIRECT_SPEED;
			if (urgency(ticks, m, keep) < bestUrgency && reachable.test(m)) {
				bestUrgency = urgency(ticks, m, keep);
				best = m;
			}
		}
		if (drones) {
			for (EntityType<DroneEntity> type : List.of(ModEntities.KAMIKAZE_DRONE, ModEntities.FALCON_DRONE, ModEntities.RECON_DRONE)) {
				for (DroneEntity d : level.getEntities(type, drone -> drone.piloted() && drone.position().distanceToSqr(center) < range * range && !friendlyDrone.test(drone))) {
					double ticks;
					if (d.armed()) {
						if (!attacks(d, center)) {
							continue;
						}
						ticks = d.position().distanceTo(center) / Math.max(DRONE_MIN_SPEED, d.getDeltaMovement().length());
					} else {
						ticks = RECON_URGENCY + d.position().distanceTo(center);
					}
					if (urgency(ticks, d, keep) < bestUrgency && reachable.test(d)) {
						bestUrgency = urgency(ticks, d, keep);
						best = d;
					}
				}
			}
		}
		return best;
	}

	private static double urgency(double ticks, Entity e, @Nullable Entity keep) {
		return e == keep ? ticks - KEEP_BONUS : ticks;
	}

	/** Flying fast enough and in a direction that brings it past {@code center} closer than {@link #DRONE_MISS}. */
	private static boolean attacks(DroneEntity d, Vec3 center) {
		Vec3 v = d.getDeltaMovement();
		double speed = v.length();
		Vec3 to = center.subtract(d.position());
		if (speed < DRONE_MIN_SPEED || to.dot(v) <= 0.0) {
			return false;
		}
		return to.cross(v).length() / speed < DRONE_MISS;
	}

	/** Ticks until the shell would be over the zone and low enough to hit, or -1 when it passes by. */
	private static double ticksToZone(ExplosiveProjectile p, Vec3 center, double radius) {
		return ticksToZone(p, center, radius, RANGE);
	}

	/** Same, for a shell that is only looked at when it is closer than {@code range} (horizontally). */
	private static double ticksToZone(ExplosiveProjectile p, Vec3 center, double radius, double range) {
		if (horizontalDistance(p.position(), center) > range) {
			return -1.0;
		}
		Vec3 pos = p.position();
		Vec3 v = p.getDeltaMovement();
		if (v.lengthSqr() < 0.04) {
			return -1.0;
		}
		double gravity = p.kind().gravity;
		for (int t = 1; t <= LOOKAHEAD; t++) {
			pos = pos.add(v);
			v = new Vec3(v.x * ExplosiveProjectile.SHELL_DRAG, v.y * ExplosiveProjectile.SHELL_DRAG - gravity, v.z * ExplosiveProjectile.SHELL_DRAG);
			if (pos.y < center.y + 25.0 && pos.y > center.y - 6.0 && horizontalDistance(pos, center) < radius) {
				return t;
			}
			if (pos.y < center.y - 6.0 && v.y < 0.0) {
				return -1.0;
			}
		}
		return -1.0;
	}

	private static double horizontalDistance(Vec3 a, Vec3 b) {
		double dx = a.x - b.x;
		double dz = a.z - b.z;
		return Math.sqrt(dx * dx + dz * dz);
	}
}
