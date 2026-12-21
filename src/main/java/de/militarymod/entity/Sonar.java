package de.militarymod.entity;

import de.militarymod.team.Team;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.UUID;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import org.jspecify.annotations.Nullable;

/**
 * Active sonar. A ship sends a ping every two seconds and hears what answers under water: submarines (the louder, the
 * farther: a boat that lies still under water is heard from half the range, one under full power or on the surface from all of it), mines (small and quiet, a fraction of the
 * range) and torpedoes (a ping would give them away, so a warning is all a ship gets).
 *
 * <p>Every sonar contact of a foreign submarine is also held on the radars for a few seconds (see {@link SubmarineEntity#tracked}),
 * so it shows up on the radar stations and the target memory like any other ship. The submarine hears every ping that reaches it.
 */
public final class Sonar {
	/** Ticks between two pings. */
	public static final int PING_INTERVAL = 40;
	/** How long a contact stays on the radars after the last ping that heard it. */
	public static final int TRACK_TICKS = 3 * PING_INTERVAL;
	/** A mine is a small, silent target: only this share of the range. */
	public static final double MINE_REACH = 0.4;
	public static final double TORPEDO_REACH = 0.8;
	/** A submarine hears the ping of a sonar from this many times the range of the sonar. */
	public static final double EAR_REACH = 1.6;

	public enum Kind { SUBMARINE, MINE, TORPEDO }

	/** One echo: what it is, how far, the bearing as a Minecraft yaw (what the pinging ship would have to turn to) and whose it is. */
	public record Contact(Entity entity, Kind kind, double distance, float bearing, boolean friendly) {}

	private Sonar() {}

	/** Minecraft yaw of the direction from {@code from} to {@code to}. */
	public static float yawTo(Vec3 from, Vec3 to) {
		return Mth.wrapDegrees((float) Math.toDegrees(Math.atan2(-(to.x - from.x), to.z - from.z)));
	}

	/** Compass heading in degrees (0 north, 90 east) of a Minecraft yaw. */
	public static int compass(float yaw) {
		return Math.floorMod(Math.round(yaw + 180.0F), 360);
	}

	/** The eight-point compass letter for a Minecraft yaw, as a translation key suffix (0 north, 1 north-east, ...). */
	public static int octant(float yaw) {
		return Math.floorMod(Math.round(compass(yaw) / 45.0F), 8);
	}

	/** Does {@code e} belong to the owner or to the team? Things without an owner never do. */
	public static boolean friendly(@Nullable UUID owner, @Nullable Team team, @Nullable Entity e) {
		if (e != null) {
			e = ShipPart.resolve(e);
		}
		if (e instanceof Owned owned) {
			UUID theirs = owned.owner();
			if (owner != null && owner.equals(theirs)) {
				return true;
			}
			return team != null && owned.team() == team;
		}
		return false;
	}

	/**
	 * Is {@code e} (a hull part, a ship, a boat, a swimmer) on the side of the owner or the team? A boat counts for the people on board.
	 */
	public static boolean friendlyTo(@Nullable UUID owner, @Nullable Team team, Entity e) {
		Entity hull = ShipPart.resolve(e);
		if (hull instanceof Owned) {
			return friendly(owner, team, hull);
		}
		java.util.List<Entity> people = new ArrayList<>();
		people.add(hull);
		hull.getIndirectPassengers().forEach(people::add);
		for (Entity p : people) {
			if (owner != null && p.getUUID().equals(owner)) {
				return true;
			}
			if (p instanceof net.minecraft.world.entity.player.Player || p instanceof SoldierEntity) {
				if (team != null && de.militarymod.team.Teams.of(p) == team) {
					return true;
				}
			}
		}
		return false;
	}

	/** Everything this sonar hears around {@code origin}, nearest first. */
	public static List<Contact> scan(ServerLevel level, Vec3 origin, double range, @Nullable UUID owner, @Nullable Team team, @Nullable Entity self) {
		AABB box = new AABB(origin, origin).inflate(range);
		List<Contact> out = new ArrayList<>();
		for (Entity e : level.getEntities((Entity) null, box, e -> e.isAlive() && (e instanceof SubmarineEntity || e instanceof SeaMineEntity || e instanceof TorpedoEntity))) {
			if (e == self) {
				continue;
			}
			Vec3 at = e.getBoundingBox().getCenter();
			double distance = at.distanceTo(origin);
			Kind kind;
			double reach;
			if (e instanceof SubmarineEntity sub) {
				kind = Kind.SUBMARINE;
				reach = range * sub.noise();
			} else if (e instanceof SeaMineEntity) {
				kind = Kind.MINE;
				reach = range * MINE_REACH;
			} else {
				kind = Kind.TORPEDO;
				reach = range * TORPEDO_REACH;
			}
			if (distance <= reach) {
				out.add(new Contact(e, kind, distance, yawTo(origin, at), friendly(owner, team, e)));
			}
		}
		out.sort(Comparator.comparingDouble(Contact::distance));
		return out;
	}

	/**
	 * One ping: the contacts, with the foreign submarines among them held on the radars, and every foreign submarine in earshot told
	 * that somebody is pinging it.
	 */
	public static List<Contact> ping(ServerLevel level, Vec3 origin, double range, @Nullable UUID owner, @Nullable Team team, @Nullable Entity self) {
		List<Contact> contacts = scan(level, origin, range, owner, team, self);
		for (Contact c : contacts) {
			if (c.kind() == Kind.SUBMARINE && !c.friendly() && c.entity() instanceof SubmarineEntity sub) {
				sub.tracked(TRACK_TICKS);
			}
		}
		double ear = range * EAR_REACH;
		for (SubmarineEntity sub : level.getEntitiesOfClass(SubmarineEntity.class, new AABB(origin, origin).inflate(ear))) {
			if (sub != self && sub.isAlive() && !friendly(owner, team, sub)) {
				Vec3 at = sub.getBoundingBox().getCenter();
				if (at.distanceTo(origin) <= ear) {
					sub.hearPing(yawTo(at, origin), at.distanceTo(origin));
				}
			}
		}
		return contacts;
	}

	/** The nearest foreign submarine among the contacts, or null. */
	public static @Nullable Contact nearestSubmarine(List<Contact> contacts) {
		for (Contact c : contacts) {
			if (c.kind() == Kind.SUBMARINE && !c.friendly()) {
				return c;
			}
		}
		return null;
	}

	/** Is there a foreign mine closer than {@code within} blocks? */
	public static boolean mineNear(List<Contact> contacts, double within) {
		for (Contact c : contacts) {
			if (c.kind() == Kind.MINE && !c.friendly() && c.distance() <= within) {
				return true;
			}
		}
		return false;
	}

	/** Is a foreign torpedo among the contacts? */
	public static boolean torpedoIncoming(List<Contact> contacts) {
		for (Contact c : contacts) {
			if (c.kind() == Kind.TORPEDO && !c.friendly()) {
				return true;
			}
		}
		return false;
	}

	/** "Sonar contact: submarine, 120 m, north-east (045)". */
	public static Component contactMessage(Contact c) {
		return Component.translatable("message.militarymod.sonar_contact", (int) c.distance(),
			Component.translatable("compass." + octant(c.bearing())), compass(c.bearing())).withStyle(ChatFormatting.AQUA);
	}

	/** Shows a message to everyone aboard {@code vehicle} who is a player. */
	public static void warn(Entity vehicle, Component message) {
		for (Entity passenger : vehicle.getPassengers()) {
			if (passenger instanceof ServerPlayer player) {
				player.sendOverlayMessage(message);
			}
		}
	}

	/** What a sonar display shows: the nearest foreign submarine or, when there is none, the nearest friendly one (so you can see that it works). */
	public static @Nullable Contact shown(List<Contact> contacts) {
		Contact friend = null;
		for (Contact c : contacts) {
			if (c.kind() != Kind.SUBMARINE) {
				continue;
			}
			if (!c.friendly()) {
				return c;
			}
			if (friend == null) {
				friend = c;
			}
		}
		return friend;
	}

	/** Bit 0 of the flags: a foreign mine within 70 blocks, bit 1: a foreign torpedo in the water. */
	public static final int FLAG_MINE = 1;
	public static final int FLAG_TORPEDO = 2;
	/** Bit 2: the contact on the display is a friendly submarine. */
	public static final int FLAG_FRIENDLY = 4;

	public static int flags(List<Contact> contacts, @Nullable Contact shown) {
		return (mineNear(contacts, 70.0) ? FLAG_MINE : 0) | (torpedoIncoming(contacts) ? FLAG_TORPEDO : 0)
			| (shown != null && shown.friendly() ? FLAG_FRIENDLY : 0);
	}

	/** The warning for the mine and torpedo bits of the flags, torpedo before mine. */
	public static Component flagMessage(int flags) {
		return Component.translatable((flags & FLAG_TORPEDO) != 0 ? "message.militarymod.sonar_torpedo" : "message.militarymod.sonar_mine").withStyle(ChatFormatting.RED);
	}
}
