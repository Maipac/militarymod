package de.militarymod.entity;

import java.util.ArrayList;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.control.MoveControl;
import net.minecraft.world.entity.ai.navigation.PathNavigation;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;
import net.minecraft.world.phys.Vec3;
import org.jspecify.annotations.Nullable;

/**
 * The autopilot of a vehicle on enemy patrol: drives along a route (and back again), stops and turns towards a foe
 * as soon as one of its riders has one in his sights, and gives up when it cannot get on: the soldiers then climb
 * out and carry on on foot. Whoever sits in the vehicle as a player takes it over, the autopilot ends.
 */
final class VehiclePatrol {
	/** A waypoint counts as reached within this many blocks (horizontally). */
	private static final double ARRIVED = 3.5;
	private static final int STUCK_CHECK = 20;
	private static final int STUCK_LIMIT = 4;
	private static final int FAILURE_LIMIT = 6;
	/** Ticks of reversing after a failure. */
	private static final int BACK_UP = 30;

	private final List<BlockPos> route = new ArrayList<>();
	private int index;
	private final double speed;
	private boolean parked;

	private int repath;
	private int backing;
	private int checkTimer = STUCK_CHECK;
	private Vec3 lastPos = Vec3.ZERO;
	private int stuck;
	private int failures;
	/** Blocks driven since the last failure: a vehicle that gets on again is forgiven. */
	private double sinceFailure;

	VehiclePatrol(List<BlockPos> route, double speed) {
		this.route.addAll(route);
		this.speed = speed;
	}

	/** Turns slowly like a vehicle instead of on the spot like a mob. */
	static final class SteeringControl<T extends Mob> extends MoveControl<T> {
		private final float turnRate;
		/** A soldier driving for a player takes bends more slowly: he has to hit his place, not just roam. */
		boolean careful;

		SteeringControl(T vehicle, float turnRate) {
			super(vehicle);
			this.turnRate = turnRate;
		}

		@Override
		protected float rotlerp(float a, float b, float max) {
			return super.rotlerp(a, b, Math.min(max, turnRate));
		}

		@Override
		public void tick() {
			if (this.operation == Operation.MOVE_TO) {
				// a sharp bend is taken slowly
				double dx = this.wantedX - this.mob.getX();
				double dz = this.wantedZ - this.mob.getZ();
				float want = (float) (Mth.atan2(dz, dx) * Mth.RAD_TO_DEG) - 90.0F;
				float off = Math.abs(Mth.wrapDegrees(want - this.mob.getYRot()));
				double wanted = this.speedModifier;
				// (a mob's speed grows with the square of the modifier: 0.7 is about half the speed)
				if (careful) {
					this.speedModifier = wanted * (off > 60.0F ? 0.4 : off > 20.0F ? 0.65 : 1.0);
				} else if (off > 60.0F) {
					this.speedModifier = wanted * 0.7;
				}
				super.tick();
				this.speedModifier = wanted;
			} else {
				super.tick();
			}
		}
	}

	boolean parked() {
		return parked;
	}

	void tick(ServerLevel level, ConvoyVehicleEntity vehicle) {
		if (vehicle.tickCount % 100 == 0 && level.getNearestPlayer(vehicle, PatrolSpawner.DESPAWN_DISTANCE) == null) {
			vehicle.discard(); // nobody is around to see this patrol any more
			return;
		}
		vehicle.yBodyRot = vehicle.yHeadRot = vehicle.getYRot();
		if (parked) {
			return;
		}
		PathNavigation nav = vehicle.getNavigation();

		if (backing > 0) {
			// reverse out of whatever it is stuck in, then try again
			backing--;
			nav.stop();
			vehicle.getMoveControl().strafe(-1.0F, 0.0F);
			lastPos = vehicle.position();
			stuck = 0;
			return;
		}

		SoldierEntity lookout = null;
		int crew = 0;
		for (Entity rider : vehicle.getPassengers()) {
			if (rider instanceof SoldierEntity soldier && soldier.isAlive()) {
				crew++;
				// only a rider who has a foe in his sights stops the vehicle, not one whose foe is behind a hill
				if (lookout == null && soldier.aiming() && soldier.getTarget() != null && soldier.getTarget().isAlive()) {
					lookout = soldier;
				}
			}
		}
		if (crew == 0) {
			nav.stop(); // nobody left to drive it
			return;
		}

		if (lookout != null) {
			// halt and turn the riders' weapons towards the foe
			nav.stop();
			LivingEntity foe = lookout.getTarget();
			float want = (float) (Mth.atan2(foe.getZ() - vehicle.getZ(), foe.getX() - vehicle.getX()) * Mth.RAD_TO_DEG) - 90.0F;
			float diff = Mth.wrapDegrees(want - vehicle.getYRot());
			float turn = vehicle.patrolTurnRate();
			vehicle.setYRot(vehicle.getYRot() + Mth.clamp(diff, -turn, turn));
			vehicle.yBodyRot = vehicle.yHeadRot = vehicle.getYRot();
			lastPos = vehicle.position();
			stuck = 0;
			return;
		}

		BlockPos wp = route.get(index % route.size());
		double dx = wp.getX() + 0.5 - vehicle.getX();
		double dz = wp.getZ() + 0.5 - vehicle.getZ();
		if (dx * dx + dz * dz < ARRIVED * ARRIVED) {
			index = (index + 1) % route.size();
			failures = 0;
			repath = 0;
			wp = route.get(index);
		}

		if (repath > 0) {
			repath--;
		}
		if (nav.isDone() || repath <= 0) {
			if (nav.moveTo(wp.getX() + 0.5, wp.getY(), wp.getZ() + 0.5, speed)) {
				repath = 40;
			} else {
				fail(vehicle); // no way there
				return;
			}
		}

		if (--checkTimer <= 0) {
			checkTimer = STUCK_CHECK;
			double moved = Math.sqrt(vehicle.position().subtract(lastPos).horizontalDistanceSqr());
			lastPos = vehicle.position();
			stuck = moved < 0.7 ? stuck + 1 : 0;
			sinceFailure += moved;
			if (sinceFailure > 14.0) {
				failures = 0;
			}
			if (stuck >= STUCK_LIMIT) {
				stuck = 0;
				fail(vehicle);
			}
		}
	}

	/**
	 * This leg does not work out. The first time it backs up and tries again, the second time it gives up on the waypoint
	 * and goes for the next; after several failures without getting on in between, it parks and lets the crew out.
	 */
	private void fail(ConvoyVehicleEntity vehicle) {
		vehicle.getNavigation().stop();
		repath = 0;
		sinceFailure = 0.0;
		stuck = 0;
		if (++failures >= FAILURE_LIMIT) {
			parked = true;
			vehicle.ejectPassengers();
		} else if (failures % 2 == 1) {
			backing = BACK_UP;
		} else {
			index = (index + 1) % route.size();
		}
	}

	void save(ValueOutput output) {
		output.store("PatrolRoute", BlockPos.CODEC.listOf(), List.copyOf(route));
		output.putInt("PatrolIndex", index);
		output.putDouble("PatrolSpeed", speed);
		output.putBoolean("PatrolParked", parked);
	}

	static @Nullable VehiclePatrol load(ValueInput input) {
		List<BlockPos> route = input.read("PatrolRoute", BlockPos.CODEC.listOf()).orElse(List.of());
		if (route.isEmpty()) {
			return null;
		}
		VehiclePatrol patrol = new VehiclePatrol(route, input.getDoubleOr("PatrolSpeed", 0.5));
		patrol.index = Math.floorMod(input.getIntOr("PatrolIndex", 0), route.size());
		patrol.parked = input.getBooleanOr("PatrolParked", false);
		return patrol;
	}
}
