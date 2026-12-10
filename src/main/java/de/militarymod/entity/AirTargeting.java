package de.militarymod.entity;

import de.militarymod.block.SamSiteBlockEntity;
import de.militarymod.team.Team;
import de.militarymod.team.Teams;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.UUID;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.phys.shapes.CollisionContext;
import org.jspecify.annotations.Nullable;

/**
 * Targeting rules of a SAM launcher: which aircraft, flying players and flying monsters it may engage in which mode
 * ({@link SamSiteBlockEntity#MODE_FOREIGN} ... {@link SamSiteBlockEntity#MODE_OFF}). Shared by the SAM site and the
 * mobile anti-air vehicle, so both obey exactly the same rules.
 */
public final class AirTargeting {
	private AirTargeting() {}

	/** Nearest valid target: aircraft and flying players first, then monsters. */
	public static @Nullable Entity find(ServerLevel level, Vec3 site, int mode, double searchRange, @Nullable UUID owner, @Nullable Team team) {
		AABB box = new AABB(site.x - searchRange, site.y + 3, site.z - searchRange, site.x + searchRange, site.y + 420, site.z + searchRange);
		List<Entity> found = level.getEntities((Entity) null, box, e -> valid(level, site, mode, searchRange, owner, team, e));
		return found.stream().min(Comparator.<Entity>comparingInt(e -> SamSiteBlockEntity.isFlyingMonster(e) ? 1 : 0)
			.thenComparingDouble(e -> e.distanceToSqr(site))).orElse(null);
	}

	public static boolean valid(ServerLevel level, Vec3 site, int mode, double searchRange, @Nullable UUID owner, @Nullable Team team, Entity e) {
		if (!e.isAlive() || e.isRemoved()) {
			return false;
		}
		Vec3 c = Guidance.center(e);
		double dx = c.x - site.x;
		double dz = c.z - site.z;
		double search = Stealth.detectionRange(e, searchRange);
		if (dx * dx + dz * dz > search * search || c.y < site.y + 4) {
			return false;
		}
		if (SamSiteBlockEntity.isAircraft(e)) {
			if (mode == SamSiteBlockEntity.MODE_MONSTERS || heightAboveGround(level, e) < 3.0
				|| mode == SamSiteBlockEntity.MODE_FOREIGN && friendly(level, owner, team, e)) {
				return false;
			}
		} else if (e instanceof Player p) {
			if (mode == SamSiteBlockEntity.MODE_MONSTERS || !p.isFallFlying() || p.isCreative() || p.isSpectator() || p.getVehicle() != null
				|| mode == SamSiteBlockEntity.MODE_FOREIGN && friendly(level, owner, team, p)) {
				return false;
			}
		} else if (!SamSiteBlockEntity.isFlyingMonster(e) || heightAboveGround(level, e) < 4.0) {
			return false;
		}
		return level.clip(new ClipContext(site, c, ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, CollisionContext.empty())).getType() == HitResult.Type.MISS;
	}

	private static double heightAboveGround(ServerLevel level, Entity e) {
		return e.getY() - level.getHeight(Heightmap.Types.MOTION_BLOCKING, Mth.floor(e.getX()), Mth.floor(e.getZ()));
	}

	/** The owner or a team mate is flying it (or is it). */
	public static boolean friendly(ServerLevel level, @Nullable UUID owner, @Nullable Team team, Entity e) {
		if (owner == null && team == null) {
			return false;
		}
		Player ownerPlayer = owner == null ? null : level.getPlayerByUUID(owner);
		Team ownerTeam = team != null ? team : Teams.ofPlayer(level.getServer(), owner);
		List<Entity> people = new ArrayList<>();
		people.add(e);
		e.getIndirectPassengers().forEach(people::add);
		for (Entity p : people) {
			if (p instanceof Player player && (player.getUUID().equals(owner) || ownerPlayer != null && player.isAlliedTo(ownerPlayer)
				|| Teams.isFriend(ownerTeam, player))) {
				return true;
			}
		}
		return false;
	}
}
