package de.militarymod.entity;

import java.util.ArrayDeque;
import java.util.Deque;
import java.util.List;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.Vec3;
import org.jspecify.annotations.Nullable;

/**
 * A soldier at the wheel of a land vehicle. Following, the vehicle drives along the trail of whoever is ahead of it
 * (the player, or the vehicle in front in the column); for every other order it finds its way to the place. It backs up
 * when it is stuck, and a follower that was left far behind catches up, as soldiers on foot do.
 */
final class GroundDriver {
	private static final double TRAIL_STEP = 2.0;
	private static final int TRAIL_MAX = 128;
	/** Room between two vehicles of a column, on top of their half lengths. */
	private static final double GAP = 5.0;
	/** Attribute speed that every follower can keep up with, so that the slow ones do not fall out of the column. */
	private static final double CONVOY_SPEED = 0.34;
	private static final double CATCH_UP_RANGE = 40.0;
	private static final int STUCK_CHECK = 20;
	/** How close a tank without a shot closes in on the foe, and how far from the objective it goes for that. */
	private static final double SHOT_DISTANCE = 10.0;
	private static final double SEEK_RANGE = 48.0;

	private final Deque<Vec3> trail = new ArrayDeque<>();
	private @Nullable UUID followed;
	private int repath;
	private int backing;
	/** Ticks during which a stuck follower looks for a way round instead of steering straight at the trail. */
	private int detour;
	private int checkTimer = STUCK_CHECK;
	private Vec3 lastPos = Vec3.ZERO;
	private int stuck;
	private int failures;
	private boolean driving;

	void tick(ServerLevel level, Mob vehicle, Crewed crewed, SoldierEntity driver, float turnRate) {
		careful(vehicle, true);
		vehicle.yBodyRot = vehicle.yHeadRot = vehicle.getYRot();
		if (backing > 0) {
			backing--;
			vehicle.getNavigation().stop();
			vehicle.getMoveControl().strafe(-1.0F, 0.0F);
			return;
		}
		if (repath > 0) {
			repath--;
		}
		if (detour > 0) {
			detour--;
		}
		switch (driver.order()) {
			case FOLLOW -> follow(level, vehicle, crewed, driver, turnRate);
			case GUARD, ASSAULT -> {
				BlockPos anchor = driver.anchor();
				boolean assault = driver.order() == SoldierEntity.Order.ASSAULT;
				boolean blind = assault && gunBlind(vehicle);
				if (anchor == null || assault && !blind && inContact(vehicle)) {
					halt(vehicle, turnRate);
					return;
				}
				double stop = assault ? crewed.standoff() : 3.0 + crewed.halfLength();
				Vec3 to = Vec3.atBottomCenterOf(anchor);
				if (horizontal(vehicle.position(), to) <= stop) {
					if (blind) {
						seekShot(level, vehicle, to, turnRate);
					} else {
						halt(vehicle, turnRate);
					}
				} else {
					double left = horizontal(vehicle.position(), to) - stop;
					driveTo(level, vehicle, to, modifier(vehicle, Mth.clamp(left / 16.0, 0.3, 1.0)));
				}
			}
			case PATROL -> {
				BlockPos waypoint = driver.currentWaypoint();
				if (waypoint == null || inContact(vehicle) && !gunBlind(vehicle)) {
					halt(vehicle, turnRate);
					return;
				}
				Vec3 to = Vec3.atBottomCenterOf(waypoint);
				if (horizontal(vehicle.position(), to) <= 3.0 + crewed.halfLength()) {
					driver.nextWaypoint();
					repath = 0;
				}
				driveTo(level, vehicle, to, modifier(vehicle, 0.6));
			}
			case DEFEND -> defend(level, vehicle, crewed, driver, turnRate);
			default -> halt(vehicle, turnRate);
		}
		watchProgress(level, vehicle, crewed, driver);
	}

	/** Stands at its post in the area, moves against intruders and lets the troops get out on the post. */
	private void defend(ServerLevel level, Mob vehicle, Crewed crewed, SoldierEntity driver, float turnRate) {
		BlockPos anchor = driver.anchor();
		BlockPos center = driver.defendCenter();
		boolean blind = gunBlind(vehicle);
		if (anchor == null || center == null || !blind && inContact(vehicle)) {
			halt(vehicle, turnRate);
			return;
		}
		LivingEntity intruder = Defence.intruder(level, driver, false);
		if (intruder != null) {
			double far = blind ? SHOT_DISTANCE : Math.max(6.0, crewed.standoff());
			if (horizontal(vehicle.position(), intruder.position()) > far) {
				driveTo(level, vehicle, intruder.position(), modifier(vehicle, 1.0));
			} else {
				halt(vehicle, turnRate);
			}
			return;
		}
		Vec3 to = Vec3.atBottomCenterOf(anchor);
		double left = horizontal(vehicle.position(), to) - 3.0 - crewed.halfLength();
		if (left > 0.0) {
			driveTo(level, vehicle, to, modifier(vehicle, Mth.clamp(left / 16.0, 0.3, 1.0)));
			return;
		}
		halt(vehicle, turnRate);
		deploy(vehicle, crewed);
		// on the post and nothing going on: the front looks outwards
		float want = (float) (Mth.atan2(vehicle.getZ() - center.getZ(), vehicle.getX() - center.getX()) * Mth.RAD_TO_DEG) - 90.0F;
		float diff = Mth.wrapDegrees(want - vehicle.getYRot());
		vehicle.setYRot(vehicle.getYRot() + Mth.clamp(diff, -turnRate / 2.0F, turnRate / 2.0F));
		vehicle.yBodyRot = vehicle.yHeadRot = vehicle.getYRot();
	}

	/** The cannon has no shot at whom the crew fights: closer to them, as long as that does not lead far off the objective. */
	private void seekShot(ServerLevel level, Mob vehicle, Vec3 objective, float turnRate) {
		LivingEntity foe = foe(vehicle);
		if (foe != null && horizontal(vehicle.position(), foe.position()) > SHOT_DISTANCE && horizontal(objective, foe.position()) < SEEK_RANGE) {
			driveTo(level, vehicle, foe.position(), modifier(vehicle, 0.6));
		} else {
			halt(vehicle, turnRate);
		}
	}

	private static boolean gunBlind(Mob vehicle) {
		return vehicle instanceof TankEntity tank && tank.gunBlind();
	}

	/** Troops riding along (everybody but the driver and the gunner) get out and take up posts around the vehicle. */
	private static void deploy(Mob vehicle, Crewed crewed) {
		if (crewed.crewSeats() < 3) {
			return;
		}
		var riders = List.copyOf(vehicle.getPassengers());
		for (int i = 2; i < riders.size(); i++) {
			if (riders.get(i) instanceof SoldierEntity soldier && !soldier.isPatrol() && soldier.order() == SoldierEntity.Order.DEFEND) {
				BlockPos center = soldier.defendCenter();
				if (center == null) {
					continue;
				}
				soldier.stopRiding();
				double angle = (vehicle.getYRot() + 60.0 * i) * Mth.DEG_TO_RAD;
				BlockPos spot = BlockPos.containing(vehicle.getX() + Math.cos(angle) * 5.0, soldier.getY(), vehicle.getZ() + Math.sin(angle) * 5.0);
				soldier.orderDefend(spot, center, soldier.defendRadius());
			}
		}
	}

	/** Forgets the trail: nobody drives any more. */
	void reset(Mob vehicle) {
		if (driving) {
			driving = false;
			vehicle.getNavigation().stop();
		}
		careful(vehicle, false);
		trail.clear();
		followed = null;
		backing = 0;
		detour = 0;
		stuck = 0;
		failures = 0;
	}

	private static void careful(Mob vehicle, boolean careful) {
		if (vehicle.getMoveControl() instanceof VehiclePatrol.SteeringControl<?> steering) {
			steering.careful = careful;
		}
	}

	// ------------------------------------------------------------------ following

	/** Whom to follow: the vehicle ahead in the column as long as it runs, otherwise the owner (or what they ride in). */
	static @Nullable Entity leader(ServerLevel level, Entity vehicle, SoldierEntity driver) {
		UUID ahead = driver.convoyAhead();
		if (ahead != null) {
			Entity e = level.getEntity(ahead);
			if (e != null && e != vehicle && e.isAlive() && (e.isVehicle() || driver.escorting())) {
				return e;
			}
		}
		Player owner = driver.ownerPlayer();
		if (owner == null || owner.isSpectator() || owner.level() != level) {
			return null;
		}
		Entity ride = owner.getRootVehicle();
		return ride == vehicle ? null : ride;
	}

	private void follow(ServerLevel level, Mob vehicle, Crewed crewed, SoldierEntity driver, float turnRate) {
		Entity leader = leader(level, vehicle, driver);
		if (leader == null) {
			trail.clear();
			halt(vehicle, turnRate);
			return;
		}
		if (!leader.getUUID().equals(followed)) {
			followed = leader.getUUID();
			trail.clear();
		}
		Vec3 at = leader.position();
		if (trail.isEmpty() || horizontal(trail.peekLast(), at) >= TRAIL_STEP) {
			trail.addLast(at);
			while (trail.size() > TRAIL_MAX) {
				trail.pollFirst();
			}
		}
		double distance = horizontal(vehicle.position(), at);
		double gap = crewed.halfLength() + (leader instanceof Crewed c ? c.halfLength() : leader.getBbWidth() / 2.0) + GAP;
		if (distance <= gap && Math.abs(at.y - vehicle.getY()) < 8.0) {
			trail.clear();
			halt(vehicle, turnRate);
			return;
		}
		// drop the points that are reached or lie behind
		while (trail.size() > 1) {
			Vec3 first = trail.peekFirst();
			var rest = trail.iterator();
			rest.next();
			Vec3 second = rest.next();
			if (horizontal(vehicle.position(), first) < 3.5 || horizontal(vehicle.position(), second) < horizontal(vehicle.position(), first)) {
				trail.pollFirst();
			} else {
				break;
			}
		}
		Vec3 aim = trail.isEmpty() ? at : trail.peekFirst();
		double own = vehicle.getAttributeValue(Attributes.MOVEMENT_SPEED);
		double wanted = Math.max(own, CONVOY_SPEED) * (distance > gap + 12.0 ? 1.4 : Mth.clamp((distance - gap) / 12.0, 0.35, 1.0));
		double modifier = Math.sqrt(wanted) / own;
		if (detour > 0) {
			findWay(vehicle, at, modifier);
		} else {
			vehicle.getNavigation().stop();
			vehicle.getMoveControl().setWantedPosition(aim.x, aim.y, aim.z, modifier);
			driving = true;
		}
	}

	// ------------------------------------------------------------------ driving

	/**
	 * The speed modifier that makes a mob drive at {@code fraction} of the speed a player would get out of the vehicle
	 * (a mob's speed grows with the square of modifier times speed, a ridden one's with the speed).
	 */
	private static double modifier(Mob vehicle, double fraction) {
		return Math.sqrt(fraction / vehicle.getAttributeValue(Attributes.MOVEMENT_SPEED));
	}

	/** Straight ahead while the ground allows it (smoother than following path nodes), round obstacles otherwise. */
	private void driveTo(ServerLevel level, Mob vehicle, Vec3 to, double modifier) {
		if (detour <= 0 && straightAhead(level, vehicle, to)) {
			vehicle.getNavigation().stop();
			vehicle.getMoveControl().setWantedPosition(to.x, to.y, to.z, modifier);
			driving = true;
		} else {
			findWay(vehicle, to, modifier);
		}
	}

	/** Is the ground towards {@code to} drivable for the next blocks: steps of one, no water, nothing in the way? */
	private static boolean straightAhead(ServerLevel level, Mob vehicle, Vec3 to) {
		Vec3 line = to.subtract(vehicle.position()).multiply(1.0, 0.0, 1.0);
		double length = Math.min(line.length(), 14.0);
		if (length < 0.5) {
			return true;
		}
		Vec3 forward = line.normalize();
		double half = vehicle.getBbWidth() / 2.0;
		Vec3 side = new Vec3(-forward.z, 0.0, forward.x).scale(half);
		BlockPos.MutableBlockPos pos = new BlockPos.MutableBlockPos();
		for (int lane = -1; lane <= 1; lane++) {
			int y = Mth.floor(vehicle.getY() + 0.01);
			for (double d = half; d <= half + length; d += 1.0) {
				Vec3 p = vehicle.position().add(forward.scale(d)).add(side.scale(lane));
				pos.set(Mth.floor(p.x), y, Mth.floor(p.z));
				if (!level.isLoaded(pos)) {
					return false;
				}
				if (solid(level, pos)) {
					y++; // a step up
				} else if (!solid(level, pos.setY(y - 1))) {
					y--; // a step down
				}
				if (solid(level, pos.setY(y)) || solid(level, pos.setY(y + 1)) || !solid(level, pos.setY(y - 1)) || !level.getFluidState(pos.setY(y)).isEmpty()) {
					return false;
				}
			}
		}
		return true;
	}

	private static boolean solid(ServerLevel level, BlockPos pos) {
		return !level.getBlockState(pos).getCollisionShape(level, pos).isEmpty();
	}

	private void findWay(Mob vehicle, Vec3 to, double modifier) {
		var navigation = vehicle.getNavigation();
		if (repath <= 0 || navigation.isDone()) {
			repath = 30;
			if (!navigation.moveTo(to.x, to.y, to.z, modifier)) {
				// no way found (too far, or in the air for a moment): head straight for it
				vehicle.getMoveControl().setWantedPosition(to.x, to.y, to.z, modifier);
				repath = 0;
			}
		} else {
			navigation.setSpeedModifier(modifier);
		}
		driving = true;
	}

	/** Stands still and turns towards the foe a rider has in his sights. */
	private void halt(Mob vehicle, float turnRate) {
		if (driving) {
			driving = false;
			vehicle.getNavigation().stop();
		}
		stuck = 0;
		failures = 0;
		LivingEntity foe = foe(vehicle);
		if (foe != null) {
			float want = (float) (Mth.atan2(foe.getZ() - vehicle.getZ(), foe.getX() - vehicle.getX()) * Mth.RAD_TO_DEG) - 90.0F;
			float diff = Mth.wrapDegrees(want - vehicle.getYRot());
			vehicle.setYRot(vehicle.getYRot() + Mth.clamp(diff, -turnRate, turnRate));
			vehicle.yBodyRot = vehicle.yHeadRot = vehicle.getYRot();
		}
	}

	private static @Nullable LivingEntity foe(Mob vehicle) {
		for (Entity rider : vehicle.getPassengers()) {
			if (rider instanceof SoldierEntity soldier && soldier.aiming() && soldier.getTarget() != null && soldier.getTarget().isAlive()) {
				return soldier.getTarget();
			}
		}
		return null;
	}

	private static boolean inContact(Mob vehicle) {
		return foe(vehicle) != null;
	}

	private void watchProgress(ServerLevel level, Mob vehicle, Crewed crewed, SoldierEntity driver) {
		if (!driving) {
			lastPos = vehicle.position();
			return;
		}
		if (--checkTimer > 0) {
			return;
		}
		checkTimer = STUCK_CHECK;
		double moved = horizontal(lastPos, vehicle.position());
		lastPos = vehicle.position();
		if (moved >= 0.7) {
			stuck = 0;
			if (moved > 3.0) {
				failures = 0;
			}
			return;
		}
		if (++stuck < 2) {
			return;
		}
		stuck = 0;
		failures++;
		repath = 0;
		detour = 100;
		if (failures % 2 == 1) {
			backing = 25;
		} else if (driver.order() == SoldierEntity.Order.FOLLOW && failures >= 4) {
			catchUp(level, vehicle, crewed, driver);
		}
	}

	/** Far behind and stuck: turn up again on the leader's trail, a bit behind it. */
	private void catchUp(ServerLevel level, Mob vehicle, Crewed crewed, SoldierEntity driver) {
		Entity leader = leader(level, vehicle, driver);
		if (leader == null || !leader.onGround() || horizontal(vehicle.position(), leader.position()) < CATCH_UP_RANGE) {
			return;
		}
		double near = crewed.halfLength() + 6.0;
		var points = trail.descendingIterator();
		while (points.hasNext()) {
			Vec3 p = points.next();
			double d = horizontal(p, leader.position());
			if (d < near || d > near + 20.0) {
				continue;
			}
			if (level.noCollision(vehicle, vehicle.getBoundingBox().move(p.subtract(vehicle.position())))) {
				vehicle.teleportTo(p.x, p.y, p.z);
				vehicle.setYRot((float) (Mth.atan2(leader.getZ() - p.z, leader.getX() - p.x) * Mth.RAD_TO_DEG) - 90.0F);
				trail.clear();
				failures = 0;
				detour = 0;
				return;
			}
		}
	}

	private static double horizontal(Vec3 a, Vec3 b) {
		return Math.sqrt(Mth.square(a.x - b.x) + Mth.square(a.z - b.z));
	}
}
