package de.militarymod.entity;

import de.militarymod.team.Team;
import de.militarymod.team.Teams;
import java.util.Comparator;
import java.util.function.Predicate;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import org.jspecify.annotations.Nullable;

/** The rules by which a soldier picks a target for a cannon, shared by the tank and the tank destroyer. */
final class CrewGunnery {
	/** A soldier gunner takes no closer shots than this: just outside the blast of a tank shell. */
	static final double MIN_RANGE = 7.0;

	private CrewGunnery() {}

	static Vec3 bodyPoint(LivingEntity e) {
		return e.position().add(0, e.getBbHeight() * 0.6, 0);
	}

	static boolean clearShot(ServerLevel level, Entity gun, Vec3 pivot, Vec3 point) {
		return level.clip(new ClipContext(pivot, point, ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, gun)).getType() == HitResult.Type.MISS
			&& !SmokeScreens.obscures(level, pivot, point);
	}

	/** Where the gun can hit {@code e}: the body, or else the head that shows over a wall; null if neither. */
	static @Nullable Vec3 visiblePoint(ServerLevel level, Entity gun, Vec3 pivot, LivingEntity e) {
		Vec3 body = bodyPoint(e);
		if (clearShot(level, gun, pivot, body)) {
			return body;
		}
		Vec3 head = e.position().add(0, e.getBbHeight() * 0.95, 0);
		return clearShot(level, gun, pivot, head) ? head : null;
	}

	/**
	 * The nearest foe of another team that the gun can see and may shell. Monsters are left to the rifles; {@code aims}
	 * says where this particular gun can be laid at all.
	 */
	static @Nullable LivingEntity target(ServerLevel level, Entity gun, SoldierEntity gunner, Vec3 pivot, double range, double blast,
			Predicate<Vec3> aims) {
		Team team = gunner.team();
		return level.getEntitiesOfClass(LivingEntity.class, gun.getBoundingBox().inflate(range, 16.0, range), e -> {
			if (e == gun || !e.isAlive() || e.isInvisible() || e.isSpectator() || e.getVehicle() == gun
					|| Teams.of(e) == null || !Teams.isFoe(team, e) || e instanceof Player p && p.isCreative()) {
				return false;
			}
			double d = e.distanceToSqr(pivot);
			if (d > range * range || d < MIN_RANGE * MIN_RANGE || !safe(level, gun, gunner, e, blast)) {
				return false;
			}
			Vec3 point = visiblePoint(level, gun, pivot, e);
			return point != null && aims.test(point) && !ownInTheWay(level, gun, gunner, e, pivot, point);
		}).stream().min(Comparator.comparingDouble(gun::distanceToSqr)).orElse(null);
	}

	/**
	 * No shell next to players or vehicles of the gunner's side. Own soldiers do not count: nothing of their own side
	 * hurts them.
	 */
	private static boolean safe(ServerLevel level, Entity gun, SoldierEntity gunner, LivingEntity target, double blast) {
		return level.getEntitiesOfClass(LivingEntity.class, target.getBoundingBox().inflate(blast),
			e -> e != target && e != gun && e.getVehicle() != gun && spared(gunner, e)).isEmpty();
	}

	/** An own vehicle (the one ahead in a column) or player between the gun and the point it aims at. */
	private static boolean ownInTheWay(ServerLevel level, Entity gun, SoldierEntity gunner, LivingEntity target, Vec3 pivot, Vec3 point) {
		return !level.getEntitiesOfClass(LivingEntity.class, gun.getBoundingBox().minmax(target.getBoundingBox()),
			e -> e != target && e != gun && e.getVehicle() != gun && spared(gunner, e)
				&& e.getBoundingBox().inflate(0.3).clip(pivot, point).isPresent()).isEmpty();
	}

	private static boolean spared(SoldierEntity gunner, LivingEntity e) {
		if (e instanceof SoldierEntity || e instanceof Player c && (c.isCreative() || c.isSpectator())) {
			return false;
		}
		return Teams.isFriend(gunner.team(), e) || e instanceof Player p && p.getUUID().equals(gunner.owner());
	}
}
