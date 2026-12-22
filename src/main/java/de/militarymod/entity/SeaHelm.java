package de.militarymod.entity;

import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.phys.Vec3;
import org.jspecify.annotations.Nullable;

/**
 * A soldier at the helm of a ship or boat: turns the order of the soldier into throttle and rudder. Following, the vessel
 * keeps station astern of whoever is ahead of it; it steers round the shore as far as it can see.
 */
final class SeaHelm {
	/** Throttle from -1 to 1, steering from -1 (right) to 1 (left). */
	record Command(float throttle, float steer) {
		static final Command STOP = new Command(0.0F, 0.0F);
	}

	/** Whether there is open water at this spot. */
	interface Water {
		boolean open(double x, double z);
	}

	/** Room between two vessels of a column, on top of their half lengths. */
	private static final double GAP = 12.0;
	private static final float[] WAYS_ROUND = {35.0F, -35.0F, 70.0F, -70.0F, 110.0F, -110.0F};

	/** The place the vessel has reached: it lies there instead of circling back for the last few blocks. */
	private @Nullable Vec3 arrived;
	private int detour;
	private float detourYaw;
	private int slow;
	private int backing;

	Command steer(ServerLevel level, Entity vessel, Crewed crewed, SoldierEntity driver, double maxSpeed, double beam, double speed, Water water) {
		double half = crewed.halfLength();
		Vec3 goal = null;
		double stop = 0.0;
		double leaderSpeed = 0.0;
		float holdYaw = Float.NaN;
		boolean fixed = false;
		switch (driver.order()) {
			case FOLLOW -> {
				Entity leader = GroundDriver.leader(level, vessel, driver);
				if (leader != null) {
					leaderSpeed = Math.sqrt(Mth.square(leader.getX() - leader.xo) + Mth.square(leader.getZ() - leader.zo));
					if (leader instanceof Crewed other && other.afloat()) {
						// station astern
						Vec3 forward = Vec3.directionFromRotation(0.0F, leader.getYRot());
						goal = leader.position().subtract(forward.scale(other.halfLength() + half + GAP));
						holdYaw = leader.getYRot();
						stop = 6.0;
					} else {
						goal = leader.position();
						stop = half + GAP;
					}
				}
			}
			case GUARD, ASSAULT, DEFEND -> {
				BlockPos anchor = driver.anchor();
				if (anchor != null) {
					goal = Vec3.atBottomCenterOf(anchor);
					stop = driver.order() == SoldierEntity.Order.ASSAULT ? crewed.standoff() : half;
					fixed = true;
				}
			}
			case PATROL -> {
				BlockPos waypoint = driver.currentWaypoint();
				if (waypoint != null) {
					goal = Vec3.atBottomCenterOf(waypoint);
					if (distance(vessel.position(), goal) <= half + 10.0) {
						driver.nextWaypoint();
					}
					stop = 4.0;
				}
			}
			default -> {
			}
		}
		if (goal == null) {
			detour = 0;
			backing = 0;
			return Command.STOP;
		}
		Vec3 aim = fixed && !water.open(goal.x, goal.z) ? offShore(vessel.position(), goal, half, water) : goal;
		if (aim != goal) {
			// the stand-off counts from the real place, not from the water in front of it
			stop = Math.max(4.0, stop - distance(aim, goal));
		}
		double distance = distance(vessel.position(), aim);
		float wantYaw = Sonar.yawTo(vessel.position(), aim);
		// a ship runs on for a good while: ease off early on the way to a fixed place
		double wanted = fixed ? Math.max(0.1, (distance - stop) * 0.006) : leaderSpeed + Math.max(0.0, distance - stop) * 0.01;
		if (fixed) {
			boolean passing = distance < stop + 30.0 && Math.abs(Mth.wrapDegrees(wantYaw - vessel.getYRot())) > 90.0F;
			if (goal.equals(arrived) && distance < stop + 35.0 || distance <= stop + 8.0 || passing) {
				arrived = goal;
				detour = 0;
				return Command.STOP;
			}
		}
		arrived = null;
		// ahead of its station already (side by side at the start): no turning round, let the one in front pull ahead
		boolean ahead = !Float.isNaN(holdYaw) && distance < (leaderSpeed > 0.05 ? 90.0 : 60.0) && Math.abs(Mth.wrapDegrees(wantYaw - holdYaw)) > 100.0F;
		if (ahead) {
			wantYaw = holdYaw;
			wanted = leaderSpeed * 0.6;
		} else if (distance <= stop + 4.0) {
			wanted = leaderSpeed;
			if (!Float.isNaN(holdYaw)) {
				wantYaw = holdYaw;
			} else if (leaderSpeed < 0.05) {
				wanted = 0.0;
			}
		}
		float throttle = (float) (Mth.clamp(wanted, 0.0, maxSpeed) / maxSpeed);
		if (throttle < 0.03F) {
			slow = 0;
			detour = 0;
			return Command.STOP;
		}
		float off = Math.abs(Mth.wrapDegrees(wantYaw - vessel.getYRot()));
		if (off > 60.0F) {
			// a ship only turns while it moves
			throttle = distance < half + 40.0 ? 0.3F : Mth.clamp(throttle, 0.35F, 0.55F);
		}

		if (!courseClear(vessel.position(), wantYaw, half, beam, water)) {
			if (distance < half + 40.0) {
				return Command.STOP; // the goal lies on the shore: this is as near as it gets
			}
			if (detour <= 0 || !courseClear(vessel.position(), detourYaw, half, beam, water)) {
				detourYaw = vessel.getYRot() + 180.0F;
				for (float way : WAYS_ROUND) {
					if (courseClear(vessel.position(), vessel.getYRot() + way, half, beam, water)) {
						detourYaw = vessel.getYRot() + way;
						break;
					}
				}
			}
			detour = 60;
		}
		if (detour > 0) {
			detour--;
			wantYaw = detourYaw;
			throttle = Math.min(throttle, 0.45F);
		}

		// stuck on something: back off and turn
		if (backing > 0) {
			backing--;
			return new Command(-0.3F, 1.0F);
		}
		slow = throttle > 0.25F && speed < 0.03 ? slow + 1 : 0;
		if (slow > 100) {
			slow = 0;
			backing = 80;
		}
		float diff = Mth.wrapDegrees(wantYaw - vessel.getYRot());
		return new Command(throttle, Mth.clamp(-diff / 20.0F, -1.0F, 1.0F));
	}

	/** A place on land (or a shore): the nearest water in front of it, seen from the ship, with room for the hull. */
	private static Vec3 offShore(Vec3 from, Vec3 place, double half, Water water) {
		Vec3 back = from.subtract(place).multiply(1.0, 0.0, 1.0);
		double length = back.length();
		Vec3 way = back.normalize();
		for (double d = 4.0; d < length; d += 4.0) {
			Vec3 p = place.add(way.scale(d));
			if (water.open(p.x, p.z)) {
				return place.add(way.scale(Math.min(length, d + half)));
			}
		}
		return place;
	}

	/** Is there water ahead of the bow on the course {@code yaw}, over the whole beam? */
	private static boolean courseClear(Vec3 from, float yaw, double half, double beam, Water water) {
		Vec3 forward = Vec3.directionFromRotation(0.0F, yaw);
		Vec3 side = new Vec3(-forward.z, 0.0, forward.x);
		for (double ahead : new double[] {4.0, 12.0, 22.0}) {
			for (double lateral : new double[] {-beam / 2.0, 0.0, beam / 2.0}) {
				Vec3 p = from.add(forward.scale(half + ahead)).add(side.scale(lateral));
				if (!water.open(p.x, p.z)) {
					return false;
				}
			}
		}
		return true;
	}

	private static double distance(Vec3 a, Vec3 b) {
		return Math.sqrt(Mth.square(a.x - b.x) + Mth.square(a.z - b.z));
	}
}
