package de.militarymod.entity;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import org.jspecify.annotations.Nullable;

import net.minecraft.core.BlockPos;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.pathfinder.Node;
import net.minecraft.world.level.pathfinder.Path;
import net.minecraft.world.phys.Vec3;

/**
 * Gets one soldier around walls and buildings. As long as vanilla's navigation brings it nearer, this does nothing. Once
 * it no longer does, a {@link WaySearch} looks for a way around and the soldier walks that one.
 *
 * <p>All soldiers share the computing time, and they share what they have found: a whole unit in front of the same wall
 * searches only once.
 */
final class Walker {
	/** Cells all searching soldiers together may look at per tick. */
	private static final int PER_TICK = 1200;
	private static final int PER_SOLDIER = 400;
	private static final int MAX_SEARCHES = 4;
	/** How often the progress towards the goal is checked. */
	private static final int WATCH = 40;
	/** After a search that found nothing, and how long a found way is passed on to others. */
	private static final int REMEMBER = 200;
	private static final int SHARE = 600;

	/** A search result others may use; {@code cells} is null if there was no way. */
	private record Found(ResourceKey<Level> level, BlockPos start, BlockPos goal, @Nullable List<BlockPos> cells, long time) {
	}

	private record Running(ResourceKey<Level> level, BlockPos start, BlockPos goal, long time) {
	}

	private static final List<Found> FOUND = new ArrayList<>();
	private static final Map<Walker, Running> RUNNING = new HashMap<>();
	private static @Nullable MinecraftServer server;
	private static long budgetTick;
	private static int budget;

	private final SoldierEntity soldier;
	private Vec3 goal = Vec3.ZERO;
	private double best = Double.MAX_VALUE;
	private int watch;
	private @Nullable WaySearch search;
	private @Nullable Path way;
	private int wayNode;
	private int wayIdle;
	private int givenUp;
	private long retryAt;
	private long lastWalked;
	private boolean noWay;

	Walker(SoldierEntity soldier) {
		this.soldier = soldier;
	}

	/**
	 * Call every tick while walking to {@code to}. Returns true while the way around is being looked for or walked; the
	 * caller then leaves the navigation alone.
	 */
	boolean detour(Vec3 to, double speed) {
		if (!(soldier.level() instanceof ServerLevel level)) {
			return false;
		}
		long now = now(level);
		lastWalked = now;
		double distance = soldier.position().distanceTo(to);
		double moved = to.distanceTo(goal);
		if (moved > Math.max(6.0, distance * 0.2)) {
			// somewhere else to go: the way found so far leads to the old place
			way = null;
			if (moved > Math.max(16.0, distance * 0.4)) {
				stopSearching();
				retryAt = 0;
				watch = 0;
			}
			goal = to;
			best = distance;
			givenUp = 0;
			noWay = false;
		}
		if (way != null) {
			return follow(level, speed, now);
		}
		if (search != null) {
			return search(level, speed, now);
		}
		if (++watch >= WATCH) {
			watch = 0;
			if (distance < best - 1.5) {
				best = distance;
				givenUp = 0;
				noWay = false;
			} else if (distance > 3.0) {
				plan(level, speed, now);
			}
		}
		return way != null || search != null;
	}

	/**
	 * Call right after sending the navigation straight to {@code to}: a path that ends short of it without getting any
	 * nearer means a wall right here, no need to wait.
	 */
	void checkDirect(Vec3 to, double speed) {
		Path path = soldier.getNavigation().getPath();
		if (path == null || path.canReach() || path.getEndNode() == null || !(soldier.level() instanceof ServerLevel level)) {
			return;
		}
		double distance = soldier.position().distanceTo(to);
		if (distance > 3.0 && Vec3.atBottomCenterOf(path.getEndNode().asBlockPos()).distanceTo(to) > distance - 2.0) {
			plan(level, speed, now(level));
		}
	}

	/** Lets go of a search or way the soldier has not walked for a while (it fights, or stands): they take up memory. */
	void forgetIfUnused() {
		if ((search != null || way != null) && soldier.level() instanceof ServerLevel level && now(level) - lastWalked > 100) {
			stopSearching();
			way = null;
		}
	}

	/** The last search found no way around; true once per such search. */
	boolean noWay() {
		boolean result = noWay;
		noWay = false;
		return result;
	}

	void reset() {
		stopSearching();
		way = null;
		goal = Vec3.ZERO;
		best = Double.MAX_VALUE;
		watch = 0;
		givenUp = 0;
		retryAt = 0;
		noWay = false;
	}

	private void plan(ServerLevel level, double speed, long now) {
		if (now < retryAt || search != null) {
			return;
		}
		BlockPos from = soldier.blockPosition();
		BlockPos to = BlockPos.containing(goal);
		FOUND.removeIf(f -> now - f.time > (f.cells == null ? REMEMBER : SHARE));
		for (int i = FOUND.size() - 1; i >= 0; i--) {
			Found found = FOUND.get(i);
			if (found.level != level.dimension() || found.goal.distSqr(to) > 16.0) {
				continue;
			}
			if (found.cells == null) {
				if (found.start.distSqr(from) <= 36.0) {
					noWay = true;
					retryAt = now + REMEMBER;
					return;
				}
			} else if (givenUp == 0 && join(found.cells, speed)) {
				return;
			}
		}
		RUNNING.values().removeIf(r -> now - r.time > 20);
		if (RUNNING.size() >= MAX_SEARCHES || RUNNING.values().stream().anyMatch(
				r -> r.level == level.dimension() && r.goal.distSqr(to) <= 16.0 && r.start.distSqr(from) <= 64.0)) {
			watch = WATCH - 10; // somebody else is at it: look again shortly
			return;
		}
		search = WaySearch.begin(level, from, to);
		if (search != null) {
			RUNNING.put(this, new Running(level.dimension(), from, to, now));
		} else {
			noWay = true; // nowhere to stand (caught in leaves, say)
			retryAt = now + REMEMBER;
		}
	}

	private boolean search(ServerLevel level, double speed, long now) {
		if (now != budgetTick) {
			budgetTick = now;
			budget = PER_TICK;
		}
		budget -= search.run(Math.min(PER_SOLDIER, budget));
		RUNNING.put(this, new Running(level.dimension(), search.start, search.goal, now));
		if (!search.done()) {
			return true;
		}
		List<BlockPos> cells = search.way();
		FOUND.add(new Found(level.dimension(), search.start, search.goal, cells, now));
		if (FOUND.size() > 24) {
			FOUND.removeFirst();
		}
		stopSearching();
		if (cells == null) {
			noWay = true;
			retryAt = now + REMEMBER;
			return false;
		}
		walk(cells, speed);
		return true;
	}

	/** Takes over a way another soldier found, if this one can get onto it from here and it still leads on. */
	private boolean join(List<BlockPos> cells, double speed) {
		if (Vec3.atBottomCenterOf(cells.getLast()).distanceTo(goal) > soldier.position().distanceTo(goal) - 4.0) {
			return false; // already as far as it goes
		}
		int nearest = -1;
		double nearestDistance = 36.0;
		for (int i = 0; i < cells.size() - 2; i++) {
			BlockPos cell = cells.get(i);
			double d = cell.distToCenterSqr(soldier.position());
			if (d <= nearestDistance && Math.abs(cell.getY() - soldier.getY()) <= 1.5) {
				nearest = i;
				nearestDistance = d;
			}
		}
		if (nearest < 0) {
			return false;
		}
		Path onto = soldier.getNavigation().createPath(cells.get(nearest), 0);
		if (onto == null || !onto.canReach()) {
			return false; // the way is on the other side of something
		}
		walk(cells.subList(nearest, cells.size()), speed);
		return true;
	}

	private void walk(List<BlockPos> cells, double speed) {
		List<Node> nodes = new ArrayList<>(cells.size());
		for (BlockPos cell : cells) {
			nodes.add(new Node(cell.getX(), cell.getY(), cell.getZ()));
		}
		way = new Path(nodes, cells.getLast(), true);
		wayNode = 0;
		wayIdle = 0;
		soldier.getNavigation().moveTo(way, speed);
	}

	private boolean follow(ServerLevel level, double speed, long now) {
		Path path = way;
		if (path.isDone()) {
			way = null;
			best = soldier.position().distanceTo(goal);
			watch = 0;
			if (best > 3.0) {
				// straight on from here, unless that only leads back into the dead end: then the next stretch
				Path direct = soldier.getNavigation().createPath(BlockPos.containing(goal), 1);
				if (direct == null || !direct.canReach()) {
					retryAt = 0;
					plan(level, speed, now);
				}
			}
			return way != null || search != null;
		}
		if (path.getNextEntityPos(soldier).distanceToSqr(soldier.position()) > 36.0) {
			way = null; // pushed or carried somewhere else
			return false;
		}
		// vanilla may have dropped the path (stuck, a block changed): put it back
		if (soldier.getNavigation().getPath() != path) {
			soldier.getNavigation().moveTo(path, speed);
		} else {
			soldier.getNavigation().setSpeedModifier(speed);
		}
		if (path.getNextNodeIndex() != wayNode) {
			wayNode = path.getNextNodeIndex();
			wayIdle = 0;
		} else if (++wayIdle > 60) {
			way = null;
			if (++givenUp >= 2) {
				noWay = true;
				retryAt = now + REMEMBER;
			}
			return false;
		}
		return true;
	}

	private void stopSearching() {
		search = null;
		RUNNING.remove(this);
	}

	/** The server's tick; what was found on another server (another world) is forgotten. */
	private static long now(ServerLevel level) {
		if (server != level.getServer()) {
			server = level.getServer();
			FOUND.clear();
			RUNNING.clear();
			budgetTick = -1;
		}
		return server.getTickCount();
	}
}
