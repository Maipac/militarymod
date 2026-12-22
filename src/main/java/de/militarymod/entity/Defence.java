package de.militarymod.entity;

import de.militarymod.team.Team;
import de.militarymod.team.Teams;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.monster.Enemy;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.AABB;
import org.jspecify.annotations.Nullable;

/** Who has got into a defended area: one look per area and team every second, shared by all of its defenders. */
public final class Defence {
	private static final int INTERVAL = 20;
	/** Foot soldiers leave their posts for foes this far away; for monsters only when they are close. */
	private static final double FOOT_REACH = 96.0;
	private static final double MONSTER_REACH = 32.0;

	private record Area(ServerLevel level, BlockPos center, int radius, Team team) {}

	private record Watch(long time, List<LivingEntity> intruders) {}

	private static final Map<Area, Watch> WATCHES = new HashMap<>();

	private Defence() {}

	/**
	 * The nearest intruder {@code defender} should go after, or null. Soldiers on foot ({@code onFoot}) also see to
	 * monsters nearby; vehicles only move against other teams.
	 */
	static @Nullable LivingEntity intruder(ServerLevel level, SoldierEntity defender, boolean onFoot) {
		BlockPos center = defender.defendCenter();
		Team team = defender.team();
		if (center == null || team == null) {
			return null;
		}
		long now = level.getGameTime();
		Area area = new Area(level, center, defender.defendRadius(), team);
		Watch watch = WATCHES.get(area);
		if (watch == null || now - watch.time() >= INTERVAL || now < watch.time()) {
			WATCHES.values().removeIf(w -> now - w.time() > 200 || now < w.time());
			watch = new Watch(now, look(level, area));
			WATCHES.put(area, watch);
		}
		LivingEntity nearest = null;
		double best = Double.MAX_VALUE;
		for (LivingEntity e : watch.intruders()) {
			if (!e.isAlive() || e.isRemoved()) {
				continue;
			}
			double distance = defender.distanceToSqr(e);
			boolean monster = e instanceof Enemy;
			double reach = !onFoot ? (monster ? 0.0 : Double.MAX_VALUE) : monster ? MONSTER_REACH : FOOT_REACH;
			if (distance < best && (reach == Double.MAX_VALUE || distance <= reach * reach)) {
				best = distance;
				nearest = e;
			}
		}
		return nearest;
	}

	private static List<LivingEntity> look(ServerLevel level, Area area) {
		BlockPos c = area.center();
		int r = area.radius();
		AABB box = new AABB(c.getX() - r, c.getY() - 24, c.getZ() - r, c.getX() + r + 1, c.getY() + 48, c.getZ() + r + 1);
		return level.getEntitiesOfClass(LivingEntity.class, box, e -> e.isAlive() && !e.isInvisible() && !e.isSpectator()
			&& Teams.isFoe(area.team(), e)
			&& !(e instanceof Player p && p.isCreative())
			// monsters in the caves below are nobody's business
			&& !(e instanceof Enemy && Math.abs(e.getY() - c.getY()) > 10.0)
			&& Math.pow(e.getX() - c.getX() - 0.5, 2) + Math.pow(e.getZ() - c.getZ() - 0.5, 2) <= (double) r * r);
	}

	/** Forgets the world that was running. */
	public static void clear() {
		WATCHES.clear();
	}
}
