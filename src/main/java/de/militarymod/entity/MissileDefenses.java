package de.militarymod.entity;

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
 * protected zone, and rockets and shells that would come down on the platform itself. The same rules as the
 * destroyer's interceptors.
 */
public final class MissileDefenses {
	/** Missiles are picked up this far out. */
	public static final double RANGE = 220.0;
	private static final int LOOKAHEAD = 140;
	/** Weapon entities that can be shot down: rockets and the high-arcing artillery shells. */
	private static final List<EntityType<ExplosiveProjectile>> SHOOT_DOWN = List.of(ModEntities.ROCKET, ModEntities.GUIDED_MISSILE,
		ModEntities.ARTILLERY_ROCKET, ModEntities.HOWITZER_SHELL, ModEntities.MORTAR_SHELL);

	private MissileDefenses() {}

	/**
	 * The threat that hits first, or null. {@code engaged} maps the entity id of a threat to the number of interceptors
	 * already sent at it; {@code friendlyShot} filters out what the own side fired.
	 */
	public static @Nullable Entity pickThreat(ServerLevel level, Vec3 center, double zoneRadius, double shellRadius, Map<Integer, Integer> engaged,
		Predicate<ExplosiveProjectile> friendlyShot) {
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
		return threat;
	}

	/** Ticks until the shell would be over the zone and low enough to hit, or -1 when it passes by. */
	private static double ticksToZone(ExplosiveProjectile p, Vec3 center, double radius) {
		if (horizontalDistance(p.position(), center) > RANGE) {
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
