package de.militarymod.entity;

import de.militarymod.ModGameRules;
import de.militarymod.repair.Damage;
import java.util.ArrayDeque;
import java.util.Deque;
import java.util.List;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.tags.BlockTags;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.block.LeavesBlock;
import net.minecraft.world.level.block.RotatedPillarBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.gamerules.GameRules;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import org.jspecify.annotations.Nullable;

/**
 * A soldier at the wheel of a land vehicle. Following, the vehicle drives along the trail of whoever is ahead of it
 * (the player, or the vehicle in front in the column); for every other order it finds its way to the place, pushing
 * over the trees that are in the way. It backs up when it is stuck and then tries to get round, a follower that was left
 * far behind catches up, as soldiers on foot do, and on an assault the crew walks the rest if it cannot get through.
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
	/** How far ahead a way is planned to a place further away. */
	private static final double STRETCH = 24.0;
	/** The headings tried one after the other, in degrees off the straight line, while nothing gets the vehicle nearer. */
	private static final float[] DETOURS = {0.0F, 0.0F, 60.0F, -60.0F, 100.0F, -100.0F};
	/** This close to the objective of an assault a crew that cannot drive on gets out. */
	private static final double DISMOUNT_RANGE = 96.0;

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
	/** Where the vehicle is heading, the nearest it has been to that, and how often it got stuck without getting nearer. */
	private Vec3 goal = Vec3.ZERO;
	private Vec3 aim = Vec3.ZERO;
	private double best;
	private int hopeless;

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
		if (driving) {
			fellTrees(level, vehicle);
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
		return vehicle instanceof CrewCannon cannon && cannon.gunBlind();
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
		hopeless = 0;
		goal = Vec3.ZERO;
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
			driveTo(level, vehicle, at, modifier);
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
		if (goal.distanceToSqr(to) > 36.0) {
			goal = to;
			best = Double.MAX_VALUE;
			hopeless = 0;
		}
		if (detour <= 0 && hopeless < 2 && straightAhead(level, vehicle, to)) {
			vehicle.getNavigation().stop();
			vehicle.getMoveControl().setWantedPosition(to.x, to.y, to.z, modifier);
			driving = true;
		} else {
			findWay(level, vehicle, to, modifier);
		}
	}

	/**
	 * Is the ground towards {@code to} drivable for the next blocks: steps of one, no water, nothing in the way that the
	 * vehicle cannot push over?
	 */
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
		boolean felling = fells(level);
		for (int lane = -1; lane <= 1; lane++) {
			int y = Mth.floor(vehicle.getY() + 0.01);
			for (double d = half; d <= half + length; d += 1.0) {
				Vec3 p = vehicle.position().add(forward.scale(d)).add(side.scale(lane));
				pos.set(Mth.floor(p.x), y, Mth.floor(p.z));
				if (!level.isLoaded(pos)) {
					return false;
				}
				if (obstacle(level, pos, felling)) {
					y++; // a step up
				} else if (!solid(level, pos.setY(y - 1))) {
					y--; // a step down
				}
				if (obstacle(level, pos.setY(y), felling) || obstacle(level, pos.setY(y + 1), felling) || !solid(level, pos.setY(y - 1))
						|| !level.getFluidState(pos.setY(y)).isEmpty()) {
					return false;
				}
			}
		}
		return true;
	}

	private static boolean solid(ServerLevel level, BlockPos pos) {
		return !level.getBlockState(pos).getCollisionShape(level, pos).isEmpty();
	}

	private static boolean obstacle(ServerLevel level, BlockPos pos, boolean felling) {
		if (!solid(level, pos)) {
			return false;
		}
		BlockState state = level.getBlockState(pos);
		return !felling || !wildLeaves(state) && !trunk(level, pos, state);
	}

	// ------------------------------------------------------------------ trees

	private static boolean fells(ServerLevel level) {
		return level.getGameRules().get(ModGameRules.UNITS_FELL_TREES) && level.getGameRules().get(GameRules.MOB_GRIEFING);
	}

	/** Leaves that grew: placed ones (hedges, decoration) are left alone. */
	private static boolean wildLeaves(BlockState state) {
		return state.getBlock() instanceof LeavesBlock && !state.getValue(LeavesBlock.PERSISTENT);
	}

	/** A log of a tree: upright, growing out of the earth and with a crown that grew there. Never a wall of a house. */
	private static boolean trunk(ServerLevel level, BlockPos pos, BlockState state) {
		if (!state.is(BlockTags.LOGS)
				|| state.hasProperty(RotatedPillarBlock.AXIS) && state.getValue(RotatedPillarBlock.AXIS) != Direction.Axis.Y) {
			return false;
		}
		BlockPos.MutableBlockPos at = pos.mutable();
		int length = 0;
		while (length++ < 32 && level.getBlockState(at.move(Direction.DOWN)).is(BlockTags.LOGS)) {
		}
		if (!level.getBlockState(at).is(BlockTags.DIRT)) {
			return false;
		}
		at.set(pos);
		while (length++ < 64 && level.getBlockState(at.move(Direction.UP)).is(BlockTags.LOGS)) {
		}
		int leaves = 0;
		for (BlockPos near : BlockPos.betweenClosed(at.getX() - 1, at.getY() - 2, at.getZ() - 1,
				at.getX() + 1, at.getY() + 1, at.getZ() + 1)) {
			if (wildLeaves(level.getBlockState(near))) {
				leaves++;
			}
		}
		return leaves >= 3;
	}

	/** Pushes over what grows right in front of the vehicle. */
	private static void fellTrees(ServerLevel level, Mob vehicle) {
		if (!fells(level)) {
			return;
		}
		Vec3 forward = Vec3.directionFromRotation(0.0F, vehicle.getYRot());
		AABB box = vehicle.getBoundingBox().expandTowards(forward.scale(1.5)).inflate(0.4, 0.0, 0.4);
		// trees that stood in a place grow back like the rest of it
		Damage.run(() -> {
			for (BlockPos pos : BlockPos.betweenClosed(Mth.floor(box.minX), Mth.floor(vehicle.getY() + 0.01), Mth.floor(box.minZ),
					Mth.floor(box.maxX), Mth.floor(box.maxY + 1.0), Mth.floor(box.maxZ))) {
				BlockState state = level.getBlockState(pos);
				if (wildLeaves(state)) {
					level.destroyBlock(pos, false, vehicle);
				} else if (trunk(level, pos, state)) {
					BlockPos.MutableBlockPos log = pos.mutable();
					while (level.getBlockState(log.move(Direction.DOWN)).is(BlockTags.LOGS)) {
					}
					for (int i = 0; i < 32 && level.getBlockState(log.move(Direction.UP)).is(BlockTags.LOGS); i++) {
						level.destroyBlock(log, false, vehicle);
					}
				}
			}
		});
	}

	// ------------------------------------------------------------------ finding a way

	private void findWay(ServerLevel level, Mob vehicle, Vec3 to, double modifier) {
		var navigation = vehicle.getNavigation();
		if (repath <= 0 || navigation.isDone() && repath <= 20) {
			repath = 30;
			aim = stretch(level, vehicle, to);
			navigation.moveTo(aim.x, aim.y, aim.z, modifier);
		}
		if (navigation.isDone()) {
			// no way found (or in the air for a moment): head straight for it
			vehicle.getMoveControl().setWantedPosition(aim.x, aim.y, aim.z, modifier);
		} else {
			navigation.setSpeedModifier(modifier);
		}
		driving = true;
	}

	/** The next point to plan a way to: not too far ahead, and off to a side while going straight leads nowhere. */
	private Vec3 stretch(ServerLevel level, Mob vehicle, Vec3 to) {
		float off = DETOURS[hopeless % DETOURS.length];
		double distance = horizontal(vehicle.position(), to);
		if (off == 0.0F && distance <= STRETCH * 1.5) {
			return to;
		}
		Vec3 step = to.subtract(vehicle.position()).multiply(1.0, 0.0, 1.0).normalize()
			.yRot(off * Mth.DEG_TO_RAD).scale(Math.min(STRETCH, distance));
		BlockPos.MutableBlockPos pos = BlockPos.containing(vehicle.position().add(step)).mutable();
		pos.setY(level.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, pos.getX(), pos.getZ()));
		for (int i = 0; i < 24 && level.getBlockState(pos.below()).is(BlockTags.LOGS); i++) {
			pos.move(Direction.DOWN);
		}
		return new Vec3(pos.getX() + 0.5, pos.getY(), pos.getZ() + 0.5);
	}

	/** Stands still and turns towards the foe. */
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

	/** Whom the vehicle stops and turns for: the target of a gun fixed in the hull, else the foe a rider has in his sights. */
	private static @Nullable LivingEntity foe(Mob vehicle) {
		if (vehicle instanceof CrewCannon cannon && cannon.hullTarget() != null) {
			return cannon.hullTarget();
		}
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
		double left = horizontal(vehicle.position(), goal);
		if (left < best - 6.0) {
			best = left;
			hopeless = 0;
		} else if (++hopeless >= 3 && dismount(vehicle, driver)) {
			return;
		}
		if (failures % 2 == 1) {
			backing = 25;
		} else if (driver.order() == SoldierEntity.Order.FOLLOW && failures >= 4) {
			catchUp(level, vehicle, crewed, driver);
		}
	}

	/** Near the objective of an assault and no way through (a wall, a gate too narrow): the crew goes on foot. */
	private static boolean dismount(Mob vehicle, SoldierEntity driver) {
		BlockPos anchor = driver.anchor();
		if (driver.order() != SoldierEntity.Order.ASSAULT || driver.unit() == null || anchor == null
				|| horizontal(vehicle.position(), Vec3.atBottomCenterOf(anchor)) > DISMOUNT_RANGE) {
			return false;
		}
		List.copyOf(vehicle.getPassengers()).forEach(rider -> {
			if (rider instanceof SoldierEntity soldier) {
				soldier.stopRiding();
			}
		});
		return true;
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
