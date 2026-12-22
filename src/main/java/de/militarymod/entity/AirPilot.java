package de.militarymod.entity;

import de.militarymod.block.SamSiteBlockEntity;
import de.militarymod.structure.BaseLayout;
import de.militarymod.unit.Units;
import java.util.Comparator;
import java.util.List;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import org.jspecify.annotations.Nullable;

/**
 * The autopilot of an aircraft with a soldier in the cockpit. It does what a player does with mouse, W/S and the buttons:
 * every tick it tells the flight model where to point the nose ({@link #yaw()}, {@link #pitch()}) and how much throttle to
 * give, and fires the weapons. The flight itself is the normal flight model of {@link FighterJetEntity}, so a soldier's
 * aircraft takes off, turns, stalls and crashes exactly like a player's.
 *
 * <p>What the pilot does follows the soldier's order: the command tablet (or the world generation) gives it.
 * <ul>
 * <li>hold (idle): stays parked, or flies home and lands</li>
 * <li>follow: circles above its owner and attacks foes near him</li>
 * <li>patrol: flies the route again and again</li>
 * <li>guard: circles above the post (a base garrison waits parked and scrambles when a foe comes near)</li>
 * <li>assault: attacks the objective (or the creature that was picked) with its rockets, bombs and missiles; when they are
 * gone it flies home</li>
 * </ul>
 * Foes are those of the ground troops, except plain monsters. A damaged aircraft breaks off and lands.
 */
final class AirPilot {
	private enum Phase { PARKED, TAXI, TAKEOFF, FLIGHT, APPROACH, ROLLOUT, REVERSE }

	private enum Task { STAY, ROUTE, ORBIT, ASSAULT, LAND }

	/** How far a pilot sees foes. */
	private static final double DETECT = 170.0;
	/** A garrison pilot scrambles when a foe comes this close to the base. */
	private static final double ALERT = 135.0;
	/** The pilots of the big base look out further, because the base is 200 blocks long. */
	private static final double ALERT_BASE = 190.0;
	/** Speed of a rolling aircraft (blocks per tick) and how close a waypoint has to be reached. */
	private static final double TAXI_SPEED = 0.26;
	private static final double TAXI_REACH = 3.0;
	/** ... and does not chase further than this from the base. */
	private static final double LEASH = 250.0;
	private static final double ORBIT_RADIUS = 80.0;
	/** Glide path 5 degrees: height gained per block backwards from the touchdown point. */
	private static final double GLIDE = 0.085;
	private static final float GLIDE_DEG = 4.9F;
	/** The approach starts this far in front of the touchdown point. */
	private static final double APPROACH_START = 250.0;
	/** The pilots of the big base come in on a shorter final: aircraft only fly where players keep the world simulated. */
	private static final double APPROACH_START_BASE = 110.0;
	private static final int TELL_INTERVAL = 240;

	private final FighterJetEntity jet;
	private @Nullable Phase phase;
	private Task task = Task.STAY;
	private int tick;

	// commands for the flight model
	private float yaw;
	private float pitch;
	private float throttle;
	private boolean brake;

	// mission
	private Vec3 center = Vec3.ZERO;
	private double radius = ORBIT_RADIUS;
	private double altitude;
	private int alertUntil;
	private int passes;
	/** Ticks of an assault without any foe left to shoot at: the pilot gives up and flies home. */
	private int idleAssault;

	// target
	private @Nullable LivingEntity target;
	private @Nullable Vec3 targetPoint;
	private Vec3 lastTargetPos = Vec3.ZERO;
	private Vec3 targetVelocity = Vec3.ZERO;
	private boolean extending;
	private boolean diving;
	private boolean turnBack;
	private int extendTicks;
	private float extendYaw;
	private int burstShots;
	private int burstPause;
	private int rocketsThisPass;
	private int missileCooldown;
	private int evadeTicks;

	// take-off and landing
	private float takeoffYaw;
	private int takeoffTicks;
	private int airTicks;
	private int groundTicks;
	private int takeoffBlockedUntil;
	// rolling on the ground (the big base): route, where in it, and the way back into the stall
	private BaseLayout.@Nullable Taxi taxi;
	private int taxiIdx;
	private boolean taxiOut;
	private int scrambleAt;
	private int taxiBlocked;
	private @Nullable Vec3 stuckPos;
	private int stuckTicks;
	private int returnRetryAt;
	private @Nullable Vec3 reverseGoal;
	private float reverseYaw;
	private int landingBlockedUntil;
	private boolean approachChosen;
	/** The pilots of the big base first fly out to a point beyond the final approach fix, so that they come back on the course. */
	private boolean outerDone;
	private float approachYaw;
	private Vec3 touchdown = Vec3.ZERO;
	private int lastTell = -TELL_INTERVAL;
	private String lastTellKey = "";

	AirPilot(FighterJetEntity jet) {
		this.jet = jet;
	}

	float yaw() {
		return yaw;
	}

	float pitch() {
		return pitch;
	}

	float throttle() {
		return throttle;
	}

	boolean brake() {
		return brake;
	}

	/** While backing into a stall: the point the aircraft is rolled to (it creeps there tail first). */
	@Nullable Vec3 reverseGoal() {
		return phase == Phase.REVERSE ? reverseGoal : null;
	}

	/** An alarm: the pilot rolls out (after his turn in the queue) and flies for {@code ticks}. */
	void alarm(int ticks) {
		if (tick >= alertUntil) {
			scrambleAt = tick + jet.baseDelay();
		}
		alertUntil = Math.max(alertUntil, tick + ticks);
	}

	/** One line for logs and the status display: phase, task and what it is shooting at. */
	String describe() {
		return phase + "/" + task + (target != null ? " target=" + target.getName().getString() : "") + (extending ? (turnBack ? " turn" : " extend") : diving ? " dive" : "");
	}

	// ------------------------------------------------------------------ main loop

	void think(ServerLevel level, SoldierEntity pilot) {
		tick++;
		Vec3 pos = jet.position();
		if (phase == null) {
			// right after spawning or loading the "on ground" flag may not be set yet: judge by the height above the ground
			boolean low = pos.y - groundAt(level, pos.x, pos.z) < 2.0 && jet.speed() < 0.4;
			phase = jet.onGround() || low ? Phase.PARKED : Phase.FLIGHT;
			if (jet.home() == null) {
				jet.setHome(pos, jet.getYRot());
			}
		}
		if (burstPause > 0) {
			burstPause--;
		}
		if (missileCooldown > 0) {
			missileCooldown--;
		}
		if (jet.onGround()) {
			groundTicks++;
			airTicks = 0;
		} else {
			airTicks++;
			groundTicks = 0;
		}
		// pushed off the ground, or settled down after a rough landing
		if ((phase == Phase.PARKED || phase == Phase.ROLLOUT) && airTicks > 12) {
			phase = Phase.FLIGHT;
		} else if (phase == Phase.FLIGHT && groundTicks > 30 && jet.speed() < 0.15) {
			phase = Phase.PARKED;
		}
		if (task == null || tick % 5 == 0) {
			decide(level, pilot);
		}
		if (phase == Phase.FLIGHT || phase == Phase.APPROACH) {
			if (tick % 4 == 0) {
				defend(level);
			}
			if (tick % 8 == 0) {
				acquire(level, pilot);
			}
			if (target != null) {
				trackTarget();
			}
		}
		yaw = jet.getYRot();
		pitch = 0.0F;
		throttle = 0.0F;
		brake = false;
		switch (phase) {
			case PARKED -> parked(level, pilot);
			case TAXI -> taxi(level, pilot);
			case REVERSE -> reverse(level, pilot);
			case TAKEOFF -> takeoff(level);
			case FLIGHT -> flight(level, pilot);
			case APPROACH -> approach(level, pilot);
			case ROLLOUT -> rollout(level, pilot);
		}
		evade();
	}

	private boolean airborne() {
		return phase == Phase.FLIGHT || phase == Phase.APPROACH || phase == Phase.TAKEOFF && !jet.onGround();
	}

	// ------------------------------------------------------------------ what to do (from the soldier's order)

	private void decide(ServerLevel level, SoldierEntity pilot) {
		Vec3 home = jet.home() != null ? jet.home() : jet.position();
		Task wanted = Task.LAND;
		switch (pilot.order()) {
			case FOLLOW -> {
				Player owner = pilot.ownerPlayer();
				if (owner != null && owner.isAlive() && !owner.isSpectator()) {
					wanted = Task.ORBIT;
					center = owner.position();
					radius = ORBIT_RADIUS * 0.8;
					altitude = Math.max(owner.getY() + 45.0, groundAt(level, owner.getX(), owner.getZ()) + 55.0);
				}
			}
			case PATROL -> {
				BlockPos wp = pilot.currentWaypoint();
				if (wp != null) {
					wanted = Task.ROUTE;
					center = Vec3.atBottomCenterOf(wp);
					radius = ORBIT_RADIUS;
					altitude = Math.max(wp.getY() + 45.0, home.y + 45.0);
				}
			}
			case GUARD, DEFEND -> {
				if (pilot.isGarrison()) {
					if (tick % 15 == 0 && threatNear(level, pilot, home, jet.baseStall() >= 0 ? ALERT_BASE : ALERT)) {
						alarm(600);
					}
					if (tick < alertUntil) {
						wanted = Task.ORBIT;
						center = home;
						radius = ORBIT_RADIUS;
						altitude = home.y + 60.0;
					}
				} else if (pilot.anchor() != null) {
					wanted = Task.ORBIT;
					center = Vec3.atBottomCenterOf(pilot.anchor());
					radius = ORBIT_RADIUS;
					altitude = Math.max(pilot.anchor().getY() + 50.0, home.y + 45.0);
				}
			}
			case ASSAULT -> {
				BlockPos objective = pilot.anchor();
				boolean spent = jet.aiOrdnance() <= 0 && (passes >= 2 || !jet.aiHasCannon());
				idleAssault = target != null ? 0 : idleAssault + 5;
				if (objective != null && !spent && idleAssault < 600) {
					wanted = Task.ASSAULT;
					center = Vec3.atBottomCenterOf(objective);
					altitude = Math.max(objective.getY() + 50.0, home.y + 45.0);
				} else {
					pilot.orderIdle();
				}
			}
			default -> {
			}
		}
		if (jet.getHealth() < jet.getMaxHealth() * 0.3F) {
			wanted = Task.LAND;
		}
		if (wanted == Task.ORBIT) {
			// the aircraft of a wing circle one above the other instead of all in one spot
			altitude += Units.wingSlot(pilot) * 10.0;
		}
		altitude = Math.min(altitude, level.getMaxY() - 14);
		if (wanted == Task.LAND && !airborne() && phase != Phase.TAKEOFF) {
			wanted = Task.STAY;
		}
		if (wanted != task) {
			if (wanted == Task.LAND) {
				approachChosen = false;
				outerDone = false;
				if (jet.baseStall() >= 0) {
					// the aircraft of a base land one after the other
					landingBlockedUntil = tick + jet.baseDelay() * 2;
				}
				target = null;
			}
			if (wanted != Task.ASSAULT) {
				passes = 0;
			}
			idleAssault = 0;
		}
		task = wanted;
	}

	/** A foe (a player on a garrison's side counts too) close to {@code at}. */
	private boolean threatNear(ServerLevel level, SoldierEntity pilot, Vec3 at, double range) {
		AABB box = new AABB(at.x - range, at.y - 40, at.z - range, at.x + range, at.y + 200, at.z + range);
		return !level.getEntitiesOfClass(LivingEntity.class, box, e -> pilot.isAirFoe(e) && e.distanceToSqr(at) <= range * range && !e.isPassenger()).isEmpty();
	}

	// ------------------------------------------------------------------ on the ground

	private void parked(ServerLevel level, SoldierEntity pilot) {
		yaw = jet.getYRot();
		brake = true;
		BaseLayout.Stall stall = jet.baseStall() >= 0 ? BaseLayout.stall(jet.baseStall()) : null;
		if (stall != null && jet.baseOrigin() != null) {
			boolean inStall = atStall(stall);
			if (task == Task.STAY || task == Task.LAND) {
				// back from a flight: roll to the stall and back in
				if (!inStall && groundTicks > 40 && tick >= returnRetryAt) {
					BaseLayout.Taxi way = BaseLayout.routeIn(jet.baseOrigin(), jet.baseFacing(), stall, jet.position(), jet.getYRot());
					if (way != null) {
						startTaxi(way, false);
						return;
					}
					returnRetryAt = tick + 600;
				}
				return;
			}
			if (inStall) {
				if (tick >= scrambleAt && tick >= takeoffBlockedUntil) {
					tell(level, pilot, "pilot_takeoff");
					startTaxi(BaseLayout.routeOut(jet.baseOrigin(), jet.baseFacing(), stall), true);
				}
				return;
			}
		}
		if (task == Task.STAY || task == Task.LAND || tick < takeoffBlockedUntil) {
			return;
		}
		float base = jet.getYRot();
		float[] choices = {base, base + 180.0F, base + 90.0F, base - 90.0F};
		for (float candidate : choices) {
			if (corridorClear(level, jet.position(), candidate)) {
				takeoffYaw = Mth.wrapDegrees(candidate);
				takeoffTicks = 0;
				phase = Phase.TAKEOFF;
				tell(level, pilot, "pilot_takeoff");
				return;
			}
		}
		takeoffBlockedUntil = tick + 200;
		tell(level, pilot, "pilot_no_runway");
	}

	/** Is there room to roll, lift off and climb away along {@code heading}? */
	private boolean corridorClear(ServerLevel level, Vec3 from, float heading) {
		Vec3 dir = Vec3.directionFromRotation(0.0F, heading);
		for (int i = 0; i <= 150; i += i < 50 ? 2 : 6) {
			Vec3 p = from.add(dir.scale(i));
			if (i <= 50) {
				AABB box = new AABB(p.x - 2.0, from.y + 0.1, p.z - 2.0, p.x + 2.0, from.y + 2.4, p.z + 2.0);
				if (!level.noCollision(box)) {
					return false;
				}
			}
			// terrain along the way: at most a step up while rolling, and below the climb path (about 11 degrees, from block 40 on) after that
			double h = groundAt(level, p.x, p.z);
			double pathHeight = from.y + Math.max(0, i - 40) * 0.2;
			double margin = i <= 40 ? -1.0 : Math.min(4.0, (i - 40) * 0.1);
			if (h != Double.NEGATIVE_INFINITY && pathHeight - h < margin) {
				return false;
			}
		}
		return true;
	}

	private void takeoff(ServerLevel level) {
		takeoffTicks++;
		yaw = takeoffYaw;
		throttle = 1.0F;
		if (jet.onGround()) {
			// roll until rotation speed, then pull up
			pitch = jet.speed() >= jet.takeoffSpeed() * 1.08 ? -16.0F : 0.0F;
			if (takeoffTicks > 280) {
				phase = Phase.PARKED;
				takeoffBlockedUntil = tick + 200;
			}
		} else {
			pitch = -16.0F;
			if (jet.getY() - groundAt(level, jet.getX(), jet.getZ()) >= 22.0 && airTicks > 10) {
				phase = Phase.FLIGHT;
			}
		}
	}

	private boolean atStall(BaseLayout.Stall stall) {
		Vec3 spot = BaseLayout.stallPos(jet.baseOrigin(), jet.baseFacing(), stall);
		return flatDistance(jet.position(), spot) < 3.0;
	}

	private void startTaxi(BaseLayout.Taxi route, boolean out) {
		taxi = route;
		taxiIdx = 0;
		taxiOut = out;
		taxiBlocked = 0;
		stuckPos = jet.position();
		stuckTicks = 0;
		phase = Phase.TAXI;
	}

	/** Follows the waypoints: out of the hangar and onto the runway (then take-off), or from the runway towards the stall (then back in). */
	private void taxi(ServerLevel level, SoldierEntity pilot) {
		BaseLayout.Taxi route = taxi;
		if (route == null || route.route().isEmpty() || !jet.onGround()) {
			phase = Phase.PARKED;
			return;
		}
		Vec3 pos = jet.position();
		int last = route.route().size() - 1;
		while (taxiIdx < last && flatDistance(pos, route.route().get(taxiIdx)) < TAXI_REACH) {
			taxiIdx++;
		}
		Vec3 wp = route.route().get(taxiIdx);
		double d = flatDistance(pos, wp);
		if (taxiIdx == last && d < (taxiOut ? 4.0 : 2.5)) {
			if (taxiOut) {
				takeoffYaw = route.yaw();
				takeoffTicks = 0;
				phase = Phase.TAKEOFF;
			} else {
				reverseGoal = route.reverseGoal();
				reverseYaw = route.yaw();
				phase = Phase.REVERSE;
			}
			return;
		}
		yaw = yawTo(pos, wp);
		double error = Math.abs(Mth.wrapDegrees(yaw - jet.getYRot()));
		throttle = (float) Mth.clamp(TAXI_SPEED / jet.maxSpeed(), 0.04, 0.4) * (error > 35.0 ? 0.6F : 1.0F);
		// another aircraft right ahead: wait (but not for ever: a parked wreck must not block the base)
		if (taxiBlocked < 160 && aircraftAhead(level)) {
			taxiBlocked++;
			throttle = 0.0F;
			brake = true;
		} else if (taxiBlocked > 0 && taxiBlocked < 160) {
			taxiBlocked = 0;
		}
		// not getting anywhere: give up where it stands
		if (++stuckTicks >= 100) {
			if (stuckPos != null && flatDistance(pos, stuckPos) < 0.8 && taxiBlocked == 0) {
				phase = Phase.PARKED;
				taxi = null;
				takeoffBlockedUntil = tick + 400;
				returnRetryAt = tick + 400;
				tell(level, pilot, "pilot_no_runway");
			}
			stuckPos = pos;
			stuckTicks = 0;
		}
	}

	private boolean aircraftAhead(ServerLevel level) {
		Vec3 look = Vec3.directionFromRotation(0.0F, jet.getYRot());
		Vec3 c = jet.position().add(look.scale(6.5));
		AABB box = new AABB(c.x - 2.5, jet.getY() - 0.5, c.z - 2.5, c.x + 2.5, jet.getY() + 3.0, c.z + 2.5);
		return !level.getEntitiesOfClass(FighterJetEntity.class, box, e -> e != jet).isEmpty();
	}

	/** Backs into the stall, tail first, nose out. */
	private void reverse(ServerLevel level, SoldierEntity pilot) {
		yaw = reverseYaw;
		throttle = 0.0F;
		brake = true;
		if (reverseGoal == null || flatDistance(jet.position(), reverseGoal) < 0.35) {
			phase = Phase.PARKED;
			task = Task.STAY;
			taxi = null;
			reverseGoal = null;
			tell(level, pilot, "pilot_landed");
		}
	}

	private static double flatDistance(Vec3 a, Vec3 b) {
		return Math.hypot(a.x - b.x, a.z - b.z);
	}

	private void rollout(ServerLevel level, SoldierEntity pilot) {
		yaw = approachYaw;
		throttle = 0.0F;
		brake = true;
		if (jet.speed() < 0.04) {
			phase = Phase.PARKED;
			task = Task.STAY;
			tell(level, pilot, "pilot_landed");
		}
	}

	// ------------------------------------------------------------------ in the air

	private void flight(ServerLevel level, SoldierEntity pilot) {
		if (task == Task.LAND) {
			flyHome(level, pilot);
		} else if (target != null || task == Task.ASSAULT) {
			Vec3 point = target != null ? aimPoint(target) : center;
			attack(level, pilot, point, target != null ? targetVelocity : Vec3.ZERO, target != null && isAir(target), target);
		} else if (task == Task.ROUTE) {
			BlockPos wp = pilot.currentWaypoint();
			if (wp != null) {
				Vec3 goal = Vec3.atBottomCenterOf(wp);
				steerTo(goal, altitude);
				throttle = 0.72F;
				if (Math.hypot(goal.x - jet.getX(), goal.z - jet.getZ()) < 60.0) {
					pilot.nextWaypoint();
				}
			}
		} else if (task == Task.ORBIT) {
			orbit(center, radius, altitude);
		} else {
			// nothing to do in the air: hold the course at a safe altitude
			orbit(jet.position(), radius, Math.max(jet.getY(), altitude));
		}
		guard(level);
	}

	/** Keeps the nose up when the ground is coming near, and the aircraft out of a stall. */
	private void guard(ServerLevel level) {
		Vec3 pos = jet.position();
		Vec3 fwd = Vec3.directionFromRotation(0.0F, jet.getYRot());
		double climb = 0.0;
		for (double s : new double[] {10.0, 25.0, 45.0, 70.0, 100.0}) {
			double h = groundAt(level, pos.x + fwd.x * s, pos.z + fwd.z * s);
			double need = h + 16.0 - pos.y;
			if (need > 0.0) {
				climb = Math.max(climb, Math.toDegrees(Math.atan2(need, s)));
			}
		}
		double below = pos.y - groundAt(level, pos.x, pos.z);
		if (below < 14.0) {
			climb = Math.max(climb, 12.0);
		}
		if (climb > 0.0) {
			pitch = Math.min(pitch, -(float) Math.min(55.0, climb + 6.0));
			throttle = 1.0F;
		}
		if (pos.y > level.getMaxY() - 8) {
			pitch = Math.max(pitch, 6.0F);
		}
		if (jet.speed() < jet.stallSpeed() * 1.3) {
			pitch = Math.max(pitch, 0.0F);
			throttle = 1.0F;
		}
	}

	private void steerTo(Vec3 goal, double alt) {
		Vec3 pos = jet.position();
		yaw = yawTo(pos, goal);
		pitch = altitudePitch(alt - pos.y);
	}

	/** Pitch that gains or loses the given height gradually (negative pitch is nose up). */
	private static float altitudePitch(double heightToGain) {
		return (float) Mth.clamp(-heightToGain * 0.6, -18.0, 14.0);
	}

	private void orbit(Vec3 c, double r, double alt) {
		Vec3 pos = jet.position();
		double dx = pos.x - c.x;
		double dz = pos.z - c.z;
		double d = Math.hypot(dx, dz);
		Vec3 aim = c;
		if (d < r * 2.2 && d > 1.0E-3) {
			double a = Math.atan2(dz, dx) + 0.45;
			aim = new Vec3(c.x + Math.cos(a) * r, c.y, c.z + Math.sin(a) * r);
		}
		yaw = yawTo(pos, aim);
		pitch = altitudePitch(alt - pos.y);
		throttle = pitch < -9.0F ? 1.0F : 0.72F;
	}

	// ------------------------------------------------------------------ combat

	private boolean armed() {
		return jet.aiHasCannon() || jet.aiOrdnance() > 0 || jet instanceof StrikeJetEntity strike && strike.missiles() > 0;
	}

	private static boolean isAir(LivingEntity e) {
		return !Stealth.invisible(e) && (SamSiteBlockEntity.isAircraft(e) || e instanceof Player p && p.isFallFlying());
	}

	private static Vec3 aimPoint(LivingEntity e) {
		return e.position().add(0, e.getBbHeight() * 0.5, 0);
	}

	private void acquire(ServerLevel level, SoldierEntity pilot) {
		if (task == Task.LAND || !armed()) {
			target = null;
			return;
		}
		Vec3 pos = jet.position();
		Vec3 home = jet.home() != null ? jet.home() : pos;
		Vec3 leash = pilot.isGarrison() ? home : task == Task.ASSAULT ? center : task == Task.ORBIT ? center : pos;
		double leashRange = pilot.isGarrison() ? LEASH : task == Task.ASSAULT ? 90.0 : task == Task.ORBIT ? DETECT + 60.0 : DETECT;
		if (pilot.focus() != null && task == Task.ASSAULT && level.getEntity(pilot.focus()) instanceof LivingEntity f && f.isAlive()) {
			setTarget(f);
			return;
		}
		if (target != null && target.isAlive() && pilot.isAirFoe(target) && target.distanceToSqr(pos) < DETECT * DETECT * 1.4
			&& target.distanceToSqr(leash) < leashRange * leashRange) {
			return;
		}
		AABB box = new AABB(pos.x - DETECT, pos.y - 320, pos.z - DETECT, pos.x + DETECT, pos.y + 140, pos.z + DETECT);
		LivingEntity best = level.getEntitiesOfClass(LivingEntity.class, box, e -> pilot.isAirFoe(e) && !(e.getVehicle() instanceof LivingEntity)
				&& e.distanceToSqr(pos) <= DETECT * DETECT && e.distanceToSqr(leash) <= leashRange * leashRange)
			.stream().min(Comparator.comparingDouble(e -> e.distanceToSqr(pos) * (isAir(e) ? 0.35 : 1.0))).orElse(null);
		setTarget(best);
	}

	private void setTarget(@Nullable LivingEntity t) {
		if (t != target) {
			target = t;
			extending = false;
			diving = false;
			turnBack = false;
			rocketsThisPass = 0;
			if (t != null) {
				lastTargetPos = aimPoint(t);
				targetVelocity = Vec3.ZERO;
			}
		}
	}

	private void trackTarget() {
		LivingEntity t = target;
		if (t == null) {
			return;
		}
		if (!t.isAlive() || t.isRemoved()) {
			target = null;
			diving = false;
			return;
		}
		Vec3 now = aimPoint(t);
		targetVelocity = targetVelocity.scale(0.7).add(now.subtract(lastTargetPos).scale(0.3));
		lastTargetPos = now;
	}

	private void attack(ServerLevel level, SoldierEntity pilot, Vec3 tp, Vec3 tv, boolean air, @Nullable LivingEntity ent) {
		Vec3 pos = jet.position();
		Vec3 eye = pos.add(0, 0.8, 0);
		double dist = eye.distanceTo(tp);
		double hd = Math.hypot(tp.x - pos.x, tp.z - pos.z);
		double angle = angleBetween(jet.getLookAngle(), tp.subtract(eye));
		int id = ent == null ? -1 : ent.getId();
		if (air) {
			Vec3 lead = tp.add(tv.scale(Math.min(dist / 4.0, 18.0)));
			yaw = yawTo(pos, lead);
			pitch = pitchDownTo(pos, lead);
			throttle = dist > 110.0 ? 1.0F : dist < 30.0 ? 0.7F : 0.9F;
			// a fighter with air-to-air missiles tracks the target and fires once the lock is solid; it holds its distance for that
			// (a seeker cannot lock on at close range) and closes in only when it is out of missiles
			if (ent != null && jet.aiAirMissilesLeft() > 0) {
				throttle = dist > 150.0 ? 1.0F : dist < 45.0 ? 0.45F : (float) (0.45 + 0.55 * (dist - 45.0) / 105.0);
				jet.aiAirMissile(level, pilot, ent);
			}
			if (dist < 110.0 && angle < 4.5) {
				cannon(level, pilot);
			}
			if (dist > 35.0 && dist < 140.0 && angle < 4.0 && rocketsThisPass < 2 && safeToBlast(level, pilot, tp) && jet.aiRocket(level, pilot)) {
				rocketsThisPass++;
			}
			return;
		}
		// ground target: line up from a good distance at the attack altitude, dive on it, shoot, pull up, climb away,
		// turn round and come back. Slow enough to turn tightly.
		double above = pos.y - tp.y;
		double holdAlt = tp.y + 58.0;
		float bearing = yawTo(pos, tp);
		double yawErr = Math.abs(Mth.wrapDegrees(bearing - jet.getYRot()));
		throttle = 0.62F;
		if (extending) {
			extendTicks++;
			pitch = altitudePitch(holdAlt - pos.y);
			if (!turnBack) {
				// straight away from the target, climbing
				yaw = extendYaw;
				throttle = 0.8F;
				if (hd >= 165.0 && extendTicks > 25 || extendTicks > 220) {
					turnBack = true;
				}
				return;
			}
			yaw = bearing;
			if (yawErr < 10.0 && above > 20.0) {
				if (hd >= 100.0) {
					extending = false;
					diving = false;
					rocketsThisPass = 0;
				} else {
					// not enough room to line up: more distance first
					turnBack = false;
					extendTicks = 0;
					extendYaw = bearing + 180.0F;
				}
			} else if (extendTicks > 420) {
				extending = false;
				diving = false;
			}
			return;
		}
		if (!diving) {
			// not yet in position for the dive: fly towards the target at the attack altitude
			yaw = bearing;
			pitch = altitudePitch(holdAlt - pos.y);
			if (jet instanceof StrikeJetEntity && hd < 520.0 && missileCooldown <= 0 && ent != null && safeToBlast(level, pilot, tp)
				&& jet.aiMissile(level, pilot, tp, id)) {
				missileCooldown = 120;
			}
			if (hd <= 160.0 && hd >= 95.0 && yawErr < 9.0 && above >= 38.0) {
				diving = true;
			} else if (hd < 95.0) {
				startExtend();
			}
			return;
		}
		Vec3 aim = tp.add(0, 1.0, 0);
		yaw = yawTo(pos, aim);
		pitch = (float) Mth.clamp(pitchDownTo(pos, aim), 6.0, 38.0);
		boolean safe = safeToBlast(level, pilot, tp);
		if (hd < 100.0 && angle < 4.0) {
			cannon(level, pilot);
		}
		if (hd < 115.0 && hd > 40.0 && angle < 3.5 && rocketsThisPass < 2 && safe && jet.aiRocket(level, pilot)) {
			rocketsThisPass++;
		}
		if (hd < 22.0 && above > 8.0 && above < 100.0 && safe) {
			jet.aiBomb(level, pilot);
		}
		if (jet instanceof StrikeJetEntity && missileCooldown <= 0 && hd > 60.0 && safe && jet.aiMissile(level, pilot, tp, id)) {
			missileCooldown = 120;
		}
		// pull up in time: later with bombs (they have to be dropped from nearly overhead)
		double minAbove = jet.aiBombsLeft() > 0 ? 14.0 : 24.0;
		if (above < minAbove || hd < 6.0 || jet.getY() - groundAt(level, pos.x, pos.z) < 14.0) {
			startExtend();
		}
	}

	private void startExtend() {
		extending = true;
		diving = false;
		turnBack = false;
		extendTicks = 0;
		extendYaw = jet.getYRot();
		passes++;
	}

	private void cannon(ServerLevel level, SoldierEntity pilot) {
		if (burstPause > 0 || !jet.aiHasCannon()) {
			return;
		}
		if (jet.aiFireCannon(level, pilot)) {
			if (++burstShots >= 7) {
				burstShots = 0;
				burstPause = 45;
			}
		}
	}

	/** No friend near the point an explosive is going to: not the owner, not his team, not the pilot's own side. */
	private boolean safeToBlast(ServerLevel level, SoldierEntity pilot, Vec3 at) {
		AABB box = new AABB(at, at).inflate(18.0);
		Player owner = pilot.ownerPlayer();
		return level.getEntitiesOfClass(LivingEntity.class, box, e -> e != jet && e.getRootVehicle() != jet && (pilot.isFriendly(e) || e == owner)).isEmpty();
	}

	/** Missile warning: flares, and a hard turn. */
	private void defend(ServerLevel level) {
		if (!level.getEntities(ModEntities.SAM_MISSILE, m -> m.trackedTarget() == jet.getId() && m.distanceToSqr(jet) < 100.0 * 100.0).isEmpty()) {
			jet.aiFlares(level);
			if (evadeTicks <= 0) {
				evadeTicks = 30;
			}
		}
	}

	private void evade() {
		if (evadeTicks > 0) {
			evadeTicks--;
			if (phase == Phase.FLIGHT) {
				yaw = Mth.wrapDegrees(jet.getYRot() + (evadeTicks % 20 < 10 ? 75.0F : -75.0F));
			}
		}
	}

	// ------------------------------------------------------------------ landing

	/** Where the touchdown point is when the aircraft comes in along {@code heading}. */
	private Vec3 touchdownFor(float heading) {
		Vec3 c = jet.strip() != null ? jet.strip() : jet.position();
		double half = jet.stripHalf();
		boolean forward = Math.abs(Mth.wrapDegrees(heading - jet.stripYaw())) < 90.0F;
		Vec3 dir = Vec3.directionFromRotation(0.0F, jet.stripYaw());
		return forward ? c.subtract(dir.scale(half)) : c.add(dir.scale(half));
	}

	/** Is the glide path to {@code t} (heading {@code heading}) free of terrain, and the touchdown point dry land? */
	private boolean approachClear(ServerLevel level, Vec3 t, float heading) {
		Vec3 dir = Vec3.directionFromRotation(0.0F, heading);
		Vec3 side = new Vec3(-dir.z, 0.0, dir.x);
		BlockPos below = BlockPos.containing(t.x, t.y - 0.5, t.z);
		if (!level.getFluidState(below).isEmpty() || !level.getFluidState(below.below()).isEmpty()) {
			return false;
		}
		for (int d = 0; d <= approachStart() + 40; d += d < 40 ? 4 : 10) {
			for (int off : new int[] {-4, 0, 4}) {
				double x = t.x - dir.x * d + side.x * off;
				double z = t.z - dir.z * d + side.z * off;
				double h = groundAt(level, x, z);
				if (h == Double.NEGATIVE_INFINITY) {
					continue;
				}
				double path = t.y + 1.4 + d * GLIDE;
				// close in the glide path is only a few blocks above the strip: the margin grows with the distance
				if (path - h < (d < 14 ? 0.2 : Math.min(5.0, 1.0 + d * 0.03))) {
					return false;
				}
			}
		}
		return true;
	}

	private void flyHome(ServerLevel level, SoldierEntity pilot) {
		Vec3 pos = jet.position();
		Vec3 strip = jet.strip() != null ? jet.strip() : pos;
		if (!approachChosen) {
			if (tick < landingBlockedUntil) {
				orbit(strip, ORBIT_RADIUS, Math.max(pos.y, strip.y + 50.0));
				return;
			}
			float forward = jet.stripYaw();
			boolean ok = false;
			// the nearer end first; the pilots of the big base always come in from the +f end and roll out towards the apron
			float[] order = jet.baseStall() >= 0 ? new float[] {forward + 180.0F, forward}
				: pos.distanceToSqr(touchdownFor(forward).subtract(Vec3.directionFromRotation(0.0F, forward).scale(approachStart())))
				<= pos.distanceToSqr(touchdownFor(forward + 180.0F).add(Vec3.directionFromRotation(0.0F, forward).scale(approachStart())))
				? new float[] {forward, forward + 180.0F} : new float[] {forward + 180.0F, forward};
			for (float heading : order) {
				Vec3 t = touchdownFor(heading);
				if (approachClear(level, t, heading)) {
					approachYaw = Mth.wrapDegrees(heading);
					touchdown = t;
					approachChosen = true;
					ok = true;
					break;
				}
			}
			if (!ok) {
				landingBlockedUntil = tick + 600;
				tell(level, pilot, "pilot_no_landing");
				orbit(strip, ORBIT_RADIUS, Math.max(pos.y, strip.y + 50.0));
				return;
			}
		}
		Vec3 dir = Vec3.directionFromRotation(0.0F, approachYaw);
		Vec3 fix = touchdown.subtract(dir.scale(approachStart()));
		double fixAlt = touchdown.y + 1.4 + approachStart() * GLIDE + 6.0;
		if (jet.baseStall() >= 0 && !outerDone) {
			Vec3 outer = fix.subtract(dir.scale(50.0));
			steerTo(outer, fixAlt + 8.0);
			// well above the glide path: come down steeply (the pilots of the base circle high, and the final is short)
			pitch = (float) Mth.clamp(-(fixAlt + 8.0 - pos.y) * 0.6, -18.0, 22.0);
			throttle = pos.y - fixAlt > 22.0 ? 0.3F : 0.6F;
			if (Math.hypot(outer.x - pos.x, outer.z - pos.z) < 45.0) {
				outerDone = true;
			}
			return;
		}
		double toFix = Math.hypot(fix.x - pos.x, fix.z - pos.z);
		if (toFix < 70.0) {
			phase = Phase.APPROACH;
			return;
		}
		steerTo(fix, fixAlt);
		if (jet.baseStall() >= 0) {
			pitch = (float) Mth.clamp(-(fixAlt - pos.y) * 0.6, -18.0, 22.0);
		}
		throttle = pos.y - fixAlt > 15.0 ? 0.3F : 0.6F;
	}

	private void approach(ServerLevel level, SoldierEntity pilot) {
		Vec3 pos = jet.position();
		Vec3 dir = Vec3.directionFromRotation(0.0F, approachYaw);
		Vec3 side = new Vec3(-dir.z, 0.0, dir.x);
		Vec3 rel = pos.subtract(touchdown);
		double along = rel.x * dir.x + rel.z * dir.z;
		double cross = rel.x * side.x + rel.z * side.z;
		// the glide path ends one block below the surface at the touchdown point, so the aircraft settles onto the runway
		double ahead = Math.max(0.0, -along);
		double glideAlt = touchdown.y + 1.4 + ahead * GLIDE - (ahead < 40.0 ? 2.4 * (1.0 - ahead / 40.0) : 0.0);
		double agl = pos.y - groundAt(level, pos.x, pos.z);

		// lateral: pure pursuit of the centre line a short way ahead
		double lookahead = Mth.clamp(60.0 + Math.abs(cross) * 0.6, 60.0, 110.0);
		Vec3 aim = touchdown.add(dir.scale(along + lookahead));
		yaw = along > -25.0 ? approachYaw : yawTo(pos, aim);
		// vertical: hold the glide path (never pull up hard: the aircraft is slow)
		double err = glideAlt - pos.y;
		pitch = (float) Mth.clamp(GLIDE_DEG - err * (jet.baseStall() >= 0 ? 1.0 : 0.5), -6.0, 22.0);
		double wanted = jet.stallSpeed() * 1.5;
		throttle = (float) Mth.clamp(wanted / jet.maxSpeed() + (wanted - jet.speed()) * 1.4, 0.0, 1.0);
		if (agl < 6.0 && along > -30.0) {
			throttle = Math.min(throttle, 0.15F);
		}

		if (jet.onGround()) {
			phase = Phase.ROLLOUT;
			return;
		}
		// go around: far off the centre line near the threshold, or in danger of hitting the ground short of it
		boolean offline = along > -90.0 && Math.abs(cross) > 16.0;
		boolean low = agl < 3.5 && along < -45.0;
		boolean overshot = along > 70.0;
		if (offline || low || overshot) {
			approachChosen = false;
			outerDone = false;
			landingBlockedUntil = tick + 80;
			phase = Phase.FLIGHT;
		}
	}

	// ------------------------------------------------------------------ helpers

	private double approachStart() {
		return jet.baseStall() >= 0 ? APPROACH_START_BASE : APPROACH_START;
	}

	private static double groundAt(ServerLevel level, double x, double z) {
		int bx = Mth.floor(x);
		int bz = Mth.floor(z);
		if (!level.hasChunk(bx >> 4, bz >> 4)) {
			return Double.NEGATIVE_INFINITY;
		}
		return level.getHeight(Heightmap.Types.MOTION_BLOCKING, bx, bz);
	}

	private static float yawTo(Vec3 from, Vec3 to) {
		return (float) (Mth.atan2(-(to.x - from.x), to.z - from.z) * Mth.RAD_TO_DEG);
	}

	/** Pitch (positive nose down) that points at {@code to}. */
	private static float pitchDownTo(Vec3 from, Vec3 to) {
		return (float) (Mth.atan2(from.y + 0.8 - to.y, Math.hypot(to.x - from.x, to.z - from.z)) * Mth.RAD_TO_DEG);
	}

	private static double angleBetween(Vec3 a, Vec3 b) {
		double la = a.length();
		double lb = b.length();
		if (la < 1.0E-6 || lb < 1.0E-6) {
			return 180.0;
		}
		return Math.toDegrees(Math.acos(Mth.clamp(a.dot(b) / (la * lb), -1.0, 1.0)));
	}

	private void tell(ServerLevel level, SoldierEntity pilot, String key) {
		if (tick - lastTell < TELL_INTERVAL && key.equals(lastTellKey)) {
			return;
		}
		Player owner = pilot.ownerPlayer();
		if (owner != null && owner.distanceToSqr(jet) < 300.0 * 300.0) {
			owner.sendOverlayMessage(Component.translatable("message.militarymod." + key).withStyle(ChatFormatting.AQUA));
		}
		lastTell = tick;
		lastTellKey = key;
	}
}
