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
 * Targeting rules of a SAM launcher: which aircraft, drones, flying players and flying monsters it may engage in which mode
 * ({@link SamSiteBlockEntity#MODE_FOREIGN} ... {@link SamSiteBlockEntity#MODE_OFF}). Shared by the SAM site and the
 * mobile anti-air vehicle, so both obey exactly the same rules.
 */
public final class AirTargeting {
	/** Small drones may be engaged lower than aircraft: this far above the ground and above the launcher. */
	private static final double DRONE_MIN_HEIGHT = 2.0;
	private static final double DRONE_MIN_ABOVE_LAUNCHER = 2.0;

	private AirTargeting() {}

	/** Nearest valid target: aircraft and flying players first, then monsters. */
	public static @Nullable Entity find(ServerLevel level, Vec3 site, int mode, double searchRange, @Nullable UUID owner, @Nullable Team team) {
		AABB box = new AABB(site.x - searchRange, site.y + 1, site.z - searchRange, site.x + searchRange, site.y + 420, site.z + searchRange);
		List<Entity> found = level.getEntities((Entity) null, box, e -> valid(level, site, mode, searchRange, owner, team, e));
		return found.stream().min(Comparator.<Entity>comparingInt(e -> SamSiteBlockEntity.isFlyingMonster(e) ? 1 : 0)
			.thenComparingDouble(e -> e.distanceToSqr(site))).orElse(null);
	}

	public static boolean valid(ServerLevel level, Vec3 site, int mode, double searchRange, @Nullable UUID owner, @Nullable Team team, Entity e) {
		if (!e.isAlive() || e.isRemoved() || Stealth.invisible(e)) {
			return false;
		}
		Vec3 c = Guidance.center(e);
		double dx = c.x - site.x;
		double dz = c.z - site.z;
		double search = Stealth.detectionRange(e, searchRange);
		if (dx * dx + dz * dz > search * search || c.y < site.y + (e instanceof DroneEntity ? DRONE_MIN_ABOVE_LAUNCHER : 4.0)) {
			return false;
		}
		if (e instanceof DroneEntity drone) {
			if (mode == SamSiteBlockEntity.MODE_MONSTERS || heightAboveGround(level, e) < DRONE_MIN_HEIGHT
				|| mode == SamSiteBlockEntity.MODE_FOREIGN && friendlyDrone(level, owner, team, List.of(), drone)) {
				return false;
			}
		} else if (SamSiteBlockEntity.isAircraft(e)) {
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
			// a soldier at the controls of an aircraft: the owner's, or the team's
			if (p instanceof SoldierEntity soldier && (owner != null && owner.equals(soldier.owner()) || Teams.isFriend(ownerTeam, soldier))) {
				return true;
			}
		}
		return false;
	}

	/**
	 * The drone belongs to the owner, to a team mate or to somebody on {@code crew} (the people aboard a ship or
	 * vehicle that does the shooting). A drone has nobody sitting in it: its owner and its pilot count.
	 */
	public static boolean friendlyDrone(ServerLevel level, @Nullable UUID owner, @Nullable Team team, List<? extends Entity> crew, DroneEntity drone) {
		Team mine = team != null ? team : owner == null ? null : Teams.ofPlayer(level.getServer(), owner);
		Player ownerPlayer = owner == null ? null : level.getPlayerByUUID(owner);
		for (UUID id : new UUID[] {drone.owner(), drone.pilotId()}) {
			if (id == null) {
				continue;
			}
			if (id.equals(owner)) {
				return true;
			}
			for (Entity member : crew) {
				if (member.getUUID().equals(id)) {
					return true;
				}
			}
			Player p = level.getPlayerByUUID(id);
			if (p != null && ownerPlayer != null && p.isAlliedTo(ownerPlayer)) {
				return true;
			}
			if (mine != null && Teams.ofPlayer(level.getServer(), id) == mine) {
				return true;
			}
		}
		return false;
	}
}
