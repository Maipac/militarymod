package de.militarymod.missile;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import de.militarymod.team.Team;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.util.StringRepresentable;
import org.jspecify.annotations.Nullable;

/**
 * One satellite in orbit.
 *
 * @param team       ordinal of the team that launched it, {@link #NO_TEAM} for a satellite that belongs to everybody
 * @param launched   game time of the launch
 * @param readyAt    game time from which a combat satellite (or a space station) may fire again
 * @param hull       condition of a space station in percent; every other kind of satellite is destroyed by one hit
 */
public record Satellite(int id, Kind kind, int team, long launched, long readyAt, int hull) {
	public static final int NO_TEAM = -1;
	public static final int FULL_HULL = 100;
	public static final Codec<Satellite> CODEC = RecordCodecBuilder.create(i -> i.group(
		Codec.INT.fieldOf("id").forGetter(Satellite::id),
		Kind.CODEC.fieldOf("kind").forGetter(Satellite::kind),
		Codec.INT.optionalFieldOf("team", NO_TEAM).forGetter(Satellite::team),
		Codec.LONG.optionalFieldOf("launched", 0L).forGetter(Satellite::launched),
		Codec.LONG.optionalFieldOf("ready", 0L).forGetter(Satellite::readyAt),
		Codec.INT.optionalFieldOf("hull", FULL_HULL).forGetter(Satellite::hull)).apply(i, Satellite::new));

	public Satellite(int id, Kind kind, int team, long launched, long readyAt) {
		this(id, kind, team, launched, readyAt, FULL_HULL);
	}

	public Satellite withReadyAt(long ready) {
		return new Satellite(id, kind, team, launched, ready, hull);
	}

	public Satellite withHull(int newHull) {
		return new Satellite(id, kind, team, launched, readyAt, Math.max(0, Math.min(FULL_HULL, newHull)));
	}

	public enum Kind implements StringRepresentable {
		/** Takes reconnaissance pictures for the satellite terminal. */
		RECON("recon"),
		/** Orbital laser and kinetic rod. */
		WEAPON("weapon"),
		/** A crewed space station: takes pictures, fires the orbital weapons (faster with a crew aboard) and can be boarded. */
		STATION("station");

		public static final Codec<Kind> CODEC = StringRepresentable.fromEnum(Kind::values);

		private final String name;

		Kind(String name) {
			this.name = name;
		}

		@Override
		public String getSerializedName() {
			return name;
		}

		public static Kind byId(int id) {
			Kind[] v = values();
			return id >= 0 && id < v.length ? v[id] : RECON;
		}

		/** Takes reconnaissance pictures for the satellite terminal. */
		public boolean canScan() {
			return this == RECON || this == STATION;
		}

		/** Carries the orbital laser and the rod of god. */
		public boolean canFire() {
			return this == WEAPON || this == STATION;
		}

		public Component displayName() {
			return Component.translatable("space.militarymod.kind." + name);
		}
	}

	public static int teamId(@Nullable Team team) {
		return team == null ? NO_TEAM : team.ordinal();
	}

	public static @Nullable Team teamOf(int id) {
		Team[] v = Team.values();
		return id >= 0 && id < v.length ? v[id] : null;
	}

	public @Nullable Team teamEnum() {
		return teamOf(team);
	}

	/** Free satellites (launched by someone without a team) can be used by everyone, team satellites only by the team. */
	public boolean usableBy(@Nullable Team viewer) {
		return team == NO_TEAM || viewer != null && team == viewer.ordinal();
	}

	public boolean ready(long now) {
		return now >= readyAt;
	}

	public static Component teamName(int team) {
		Team t = teamOf(team);
		return t == null ? Component.translatable("space.militarymod.free").withStyle(ChatFormatting.GRAY) : t.displayName();
	}

	/** The shooter of an anti-satellite rocket: the team, or "no team". */
	public static Component shooterName(int team) {
		Team t = teamOf(team);
		return t == null ? Component.translatable("space.militarymod.no_team").withStyle(ChatFormatting.GRAY) : t.displayName();
	}

	/** "SAT-3". */
	public Component name() {
		return Component.literal("SAT-" + id);
	}

	/** "SAT-3 (Aufklärer, Team Rot)". */
	public MutableComponent describe() {
		return Component.empty().append(name()).append(" (").append(kind.displayName()).append(", ").append(teamName(team)).append(")");
	}
}
