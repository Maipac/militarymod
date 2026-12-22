package de.militarymod.unit;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Optional;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.core.GlobalPos;
import net.minecraft.core.UUIDUtil;
import org.jspecify.annotations.Nullable;

/**
 * A named unit: soldiers that belong together for good, each with the post the player gave them (a seat in a vehicle,
 * or on foot), and the order the whole unit carries out.
 */
public final class MilitaryUnit {
	public static final int MAX_MEMBERS = 64;
	public static final int MAX_NAME = 32;

	/** What the unit as a whole is doing. */
	public enum Mission {
		NONE, FOLLOW, HOLD, PATROL, GUARD, ASSAULT, DEFEND, CONQUER, ESCORT, HOME;

		public String key() {
			return name().toLowerCase(Locale.ROOT);
		}

		static Mission byName(String name) {
			for (Mission m : values()) {
				if (m.key().equals(name)) {
					return m;
				}
			}
			return NONE;
		}

		/** Whether the unit has something to do that goes on while the player is elsewhere. */
		boolean active() {
			return this != NONE && this != HOLD;
		}
	}

	/** One soldier of the unit. */
	public static final class Member {
		private static final Codec<Member> CODEC = RecordCodecBuilder.create(i -> i.group(
			UUIDUtil.CODEC.fieldOf("id").forGetter(m -> m.id),
			Codec.STRING.fieldOf("role").forGetter(m -> m.role),
			UUIDUtil.CODEC.optionalFieldOf("vehicle").forGetter(m -> Optional.ofNullable(m.vehicle)),
			Codec.BOOL.optionalFieldOf("driver", false).forGetter(m -> m.driver),
			Codec.BOOL.optionalFieldOf("fallen", false).forGetter(m -> m.fallen),
			GlobalPos.CODEC.fieldOf("pos").forGetter(m -> m.pos),
			Codec.INT.optionalFieldOf("health", 100).forGetter(m -> m.health),
			Codec.STRING.optionalFieldOf("vehicle_name", "").forGetter(m -> m.vehicleName)
		).apply(i, (id, role, vehicle, driver, fallen, pos, health, vehicleName) -> {
			Member m = new Member(id, role, pos);
			m.vehicle = vehicle.orElse(null);
			m.driver = driver;
			m.fallen = fallen;
			m.health = health;
			m.vehicleName = vehicleName;
			return m;
		}));

		UUID id;
		/** The soldier's role by name, so that a fallen one can be replaced with the same. */
		String role;
		/** The vehicle or aircraft this soldier's post is in (null: on foot). */
		@Nullable UUID vehicle;
		/** The translation key of that vehicle, for the menu when it is far away. */
		String vehicleName = "";
		boolean driver;
		boolean fallen;
		/** Where the soldier was last seen: the world there is kept running while the unit has something to do. */
		GlobalPos pos;
		/** Health in percent when last seen. */
		int health = 100;

		Member(UUID id, String role, GlobalPos pos) {
			this.id = id;
			this.role = role;
			this.pos = pos;
		}

		public UUID id() {
			return id;
		}

		public String role() {
			return role;
		}

		public boolean fallen() {
			return fallen;
		}
	}

	static final Codec<MilitaryUnit> CODEC = RecordCodecBuilder.create(i -> i.group(
		UUIDUtil.CODEC.fieldOf("id").forGetter(u -> u.id),
		UUIDUtil.CODEC.fieldOf("owner").forGetter(u -> u.owner),
		Codec.STRING.fieldOf("name").forGetter(u -> u.name),
		Member.CODEC.listOf().fieldOf("members").forGetter(u -> u.members),
		Codec.STRING.optionalFieldOf("mission", "none").forGetter(u -> u.mission.key()),
		GlobalPos.CODEC.optionalFieldOf("target").forGetter(u -> Optional.ofNullable(u.target)),
		Codec.STRING.optionalFieldOf("place", "").forGetter(u -> u.place),
		UUIDUtil.CODEC.optionalFieldOf("escort").forGetter(u -> Optional.ofNullable(u.escort)),
		BlockPos.CODEC.listOf().optionalFieldOf("route", List.of()).forGetter(u -> u.route),
		GlobalPos.CODEC.optionalFieldOf("home").forGetter(u -> Optional.ofNullable(u.home))
	).apply(i, (id, owner, name, members, mission, target, place, escort, route, home) -> {
		MilitaryUnit u = new MilitaryUnit(id, owner, name);
		u.members.addAll(members);
		u.mission = Mission.byName(mission);
		u.target = target.orElse(null);
		u.place = place;
		u.escort = escort.orElse(null);
		u.route = List.copyOf(route);
		u.home = home.orElse(null);
		return u;
	}));

	final UUID id;
	final UUID owner;
	String name;
	final List<Member> members = new ArrayList<>();
	Mission mission = Mission.NONE;
	/** Where the order leads. */
	@Nullable GlobalPos target;
	/** The city the order is about, by name ("" for open country). */
	String place = "";
	/** The vehicle the unit escorts. */
	@Nullable UUID escort;
	List<BlockPos> route = List.of();
	/** The unit's base: the fallen are replaced there. */
	@Nullable GlobalPos home;
	/** Ticks the order still waits for members whose surroundings are being loaded (not saved: given again then). */
	int pending;

	MilitaryUnit(UUID id, UUID owner, String name) {
		this.id = id;
		this.owner = owner;
		this.name = name;
	}

	public UUID id() {
		return id;
	}

	public UUID owner() {
		return owner;
	}

	public String name() {
		return name;
	}

	public List<Member> members() {
		return members;
	}

	public Mission mission() {
		return mission;
	}

	@Nullable Member member(UUID soldier) {
		for (Member m : members) {
			if (m.id.equals(soldier)) {
				return m;
			}
		}
		return null;
	}

	int alive() {
		int n = 0;
		for (Member m : members) {
			if (!m.fallen) {
				n++;
			}
		}
		return n;
	}
}
