package de.militarymod.structure;

import de.militarymod.entity.ModEntities;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.phys.Vec3;
import org.jspecify.annotations.Nullable;

/**
 * The geometry of the big military base, shared by the builder (which builds it) and the pilots (who taxi on it). Local frame like
 * the carrier's: f runs along the runway, r to the right, one unit is one block, (0, 0) is the middle of the base.
 *
 * <p>From the south wall to the north: the runway (r -74..-50, 25 wide, 225 long), the apron that doubles as taxiway (r -49..-31,
 * middle line -40), the hangars (open to the apron at r -30, back wall at r 6, 35 deep inside), a service road and the inner
 * compound. The aircraft stand in the hangars with their noses to the apron, with generous room around each of them (the
 * bombers have a 37 block wingspan). A scrambling pilot rolls out forward, turns right onto the runway and takes off towards +f; a
 * landing pilot touches down from the +f end rolling towards -f, leaves the runway onto the apron and backs into its stall.
 * Helicopters and the two strike jets stand on pads at both ends of the compound.
 */
public final class BaseLayout {
	public static final int WALL_F = 116;
	/** The north wall (with the gate). */
	public static final int WALL_R = 58;
	/** The south wall, behind the runway. */
	public static final int WALL_RS = 92;
	public static final int RUNWAY_R0 = -74;
	public static final int RUNWAY_R1 = -50;
	public static final int RUNWAY_MID = -62;
	/** The runway is paved from -RUNWAY_HALF to +RUNWAY_HALF. */
	public static final int RUNWAY_HALF = 112;
	/** A landing pilot touches down this far from the middle (on the +f side) and rolls out towards -f; the rollout takes only about 10 blocks. */
	public static final int LANDING_HALF = 20;
	public static final int LANE_R0 = -49;
	public static final int LANE_R1 = -31;
	public static final int LANE_MID = -40;
	public static final int HANGAR_FRONT = -30;
	public static final int HANGAR_BACK = 6;
	/** Where the middle of an aircraft stands in its stall. */
	public static final int STALL_R = -13;
	/** Turning radius of the taxi curves. */
	private static final double TURN = 6.0;
	/** A taxi curve onto the apron or the runway needs this much straight room. */
	private static final double ROOM = 30.0;

	public enum Kind {
		FIGHTER, WARTHOG, BOMBER, STRIKE, HELICOPTER, RAPTOR
	}

	/**
	 * A hangar hall: its end walls along the runway, the width of one parking place and the pillars in the open front (the stalls lie
	 * between the pillars).
	 */
	public record Hangar(int f0, int f1, Kind kind, int pitch, int count, int[] pillars) {
		/** The f of the middle of stall k of this hangar. */
		public int centre(int k) {
			return f0 + 1 + pitch / 2 + pitch * k;
		}
	}

	/** An aircraft that stands in the open on a pad. */
	public record Pad(int f, int r, Kind kind) {}

	/**
	 * One parking place. {@code pilot}: a soldier sits in the cockpit and scrambles with the alarm, {@code delay}: ticks after the
	 * alarm that pilot waits before he rolls out, so the aircraft leave one after the other.
	 */
	public record Stall(int index, int hangar, int f, Kind kind, boolean pilot, int delay) {
		public int r() {
			return STALL_R;
		}
	}

	/** A taxi route: waypoints (world coordinates), and for a way back into the stall the point to reverse to. */
	public record Taxi(List<Vec3> route, @Nullable Vec3 reverseGoal, float yaw) {}

	/** The last this many stalls of the first hangar (the ones nearest the tower) hold an F-22 Raptor instead of a fighter jet. */
	private static final int RAPTORS = 2;

	/** Three fighters and two Raptors, four A-10s, then the gap for the control tower, then two heavy bombers. */
	public static final List<Hangar> HANGARS = List.of(
		hangar(-114, Kind.FIGHTER, 5, 12),
		hangar(-52, Kind.WARTHOG, 4, 16),
		hangar(28, Kind.BOMBER, 2, 42));

	/** Four helicopters and two strike jets on pads at the ends of the compound. */
	public static final List<Pad> PADS = List.of(
		new Pad(-107, 22, Kind.HELICOPTER), new Pad(-107, 34, Kind.HELICOPTER), new Pad(-107, 46, Kind.STRIKE),
		new Pad(107, 22, Kind.HELICOPTER), new Pad(107, 34, Kind.HELICOPTER), new Pad(107, 46, Kind.STRIKE));

	private static final List<Stall> STALLS = buildStalls();

	/**
	 * The air force base of the Militärwelt has the same runway and apron, but single arched shelters instead of hangar halls.
	 * Its parking places are numbered from here on.
	 */
	public static final int FIRST_SHELTER = 100;
	private static final List<Stall> SHELTERS = buildShelters();

	private static List<Stall> buildShelters() {
		int[] f = {-104, -86, -68, -50, -32, 30, 48};
		Kind[] kinds = {Kind.FIGHTER, Kind.RAPTOR, Kind.FIGHTER, Kind.RAPTOR, Kind.FIGHTER, Kind.WARTHOG, Kind.WARTHOG};
		List<Stall> shelters = new ArrayList<>();
		for (int k = 0; k < f.length; k++) {
			// the four next to the tower are manned; the one nearest the middle goes first
			boolean pilot = k >= 1 && k <= 4;
			shelters.add(new Stall(FIRST_SHELTER + k, -1, f[k], kinds[k], pilot, pilot ? (4 - k) * 110 : 0));
		}
		return List.copyOf(shelters);
	}

	/** The parking places of the air force base. */
	public static List<Stall> shelters() {
		return SHELTERS;
	}

	private BaseLayout() {}

	private static Hangar hangar(int f0, Kind kind, int count, int pitch) {
		int[] pillars = new int[count + 1];
		for (int k = 0; k <= count; k++) {
			pillars[k] = f0 + 1 + pitch * k;
		}
		return new Hangar(f0, f0 + 1 + pitch * count + 1, kind, pitch, count, pillars);
	}

	private static List<Stall> buildStalls() {
		List<int[]> raw = new ArrayList<>();
		for (int h = 0; h < HANGARS.size(); h++) {
			for (int k = 0; k < HANGARS.get(h).count(); k++) {
				raw.add(new int[] {h, HANGARS.get(h).centre(k), k});
			}
		}
		// who flies: four fighters (not the one at the far end) and the two A-10s next to the tower; the one nearest the runway goes first
		List<Integer> pilots = new ArrayList<>();
		for (int i = 0; i < raw.size(); i++) {
			int hangar = raw.get(i)[0];
			int k = raw.get(i)[2];
			if (hangar == 0 && k >= 1 || hangar == 1 && k >= 2) {
				pilots.add(i);
			}
		}
		pilots.sort((a, b) -> Integer.compare(raw.get(b)[1], raw.get(a)[1]));
		List<Stall> stalls = new ArrayList<>();
		for (int i = 0; i < raw.size(); i++) {
			int hangar = raw.get(i)[0];
			int rank = pilots.indexOf(i);
			Hangar hall = HANGARS.get(hangar);
			Kind kind = hall.kind() == Kind.FIGHTER && raw.get(i)[2] >= hall.count() - RAPTORS ? Kind.RAPTOR : hall.kind();
			stalls.add(new Stall(i, hangar, raw.get(i)[1], kind, rank >= 0, Math.max(rank, 0) * 110));
		}
		return List.copyOf(stalls);
	}

	public static List<Stall> stalls() {
		return STALLS;
	}

	public static @Nullable Stall stall(int index) {
		if (index >= FIRST_SHELTER) {
			return index - FIRST_SHELTER < SHELTERS.size() ? SHELTERS.get(index - FIRST_SHELTER) : null;
		}
		return index >= 0 && index < STALLS.size() ? STALLS.get(index) : null;
	}

	/** The entity type that stands in a stall. */
	public static EntityType<? extends Mob> typeOf(Kind kind) {
		return switch (kind) {
			case FIGHTER -> ModEntities.FIGHTER_JET;
			case WARTHOG -> ModEntities.WARTHOG;
			case RAPTOR -> ModEntities.RAPTOR;
			case BOMBER -> ModEntities.HEAVY_BOMBER;
			case STRIKE -> ModEntities.STRIKE_JET;
			case HELICOPTER -> ModEntities.ATTACK_HELICOPTER;
		};
	}

	/** Is this one of the aircraft with a taxi autopilot (the others stand there for the players to fly)? */
	public static boolean isJet(Kind kind) {
		return kind == Kind.FIGHTER || kind == Kind.WARTHOG || kind == Kind.RAPTOR;
	}

	// ------------------------------------------------------------------ coordinates

	/** The point at local (f, r) in world coordinates: the middle of that block column, at the height of the base floor. */
	public static Vec3 world(BlockPos origin, Direction facing, double f, double r) {
		Direction right = facing.getClockWise();
		return new Vec3(origin.getX() + 0.5 + facing.getStepX() * f + right.getStepX() * r, origin.getY(),
			origin.getZ() + 0.5 + facing.getStepZ() * f + right.getStepZ() * r);
	}

	/** Local (f, r) of a world position. */
	public static double[] local(BlockPos origin, Direction facing, Vec3 pos) {
		Direction right = facing.getClockWise();
		double dx = pos.x - (origin.getX() + 0.5);
		double dz = pos.z - (origin.getZ() + 0.5);
		return new double[] {dx * facing.getStepX() + dz * facing.getStepZ(), dx * right.getStepX() + dz * right.getStepZ()};
	}

	public static Vec3 stallPos(BlockPos origin, Direction facing, Stall stall) {
		return world(origin, facing, stall.f(), stall.r());
	}

	/** Yaw of a stalled aircraft: the nose points out of the hangar, towards the apron and the runway (-r). */
	public static float stallYaw(Direction facing) {
		return facing.getCounterClockWise().toYRot();
	}

	// ------------------------------------------------------------------ taxi routes

	/** From the stall forward onto the apron, a right turn, and an S-curve onto the runway: ends lined up at the runway, nose to +f. */
	public static Taxi routeOut(BlockPos origin, Direction facing, Stall stall) {
		List<double[]> p = new ArrayList<>();
		for (double r = stall.r() - 3.0; r > LANE_MID + 0.5; r -= 3.0) {
			p.add(new double[] {stall.f(), r});
		}
		double cf = stall.f() + TURN;
		for (int deg = 180; deg <= 270; deg += 15) {
			p.add(new double[] {cf + TURN * Math.cos(Math.toRadians(deg)), LANE_MID + TURN * Math.sin(Math.toRadians(deg))});
		}
		double f0 = cf;
		double r0 = LANE_MID - TURN;
		// the S-curve onto the runway is long, but a stall near the tower must not line up too far along the runway
		double len = Math.max(26.0, Math.min(40.0, 30.0 - cf));
		int steps = 10;
		for (int i = 1; i <= steps; i++) {
			double t = (double) i / steps;
			double s = t * t * (3.0 - 2.0 * t);
			p.add(new double[] {f0 + len * t, r0 + (RUNWAY_MID - r0) * s});
		}
		p.add(new double[] {f0 + len + 6.0, RUNWAY_MID});
		return new Taxi(toWorld(origin, facing, p), null, facing.toYRot());
	}

	/**
	 * From a stop on the runway or the apron to the stall: along the apron, a turn towards the runway and then in reverse into the
	 * stall. If the stall lies behind the aircraft it first turns round (a U-turn on the pavement). Null if the aircraft does not
	 * stand on the pavement, points across it, or there is no room.
	 */
	public static @Nullable Taxi routeIn(BlockPos origin, Direction facing, Stall stall, Vec3 pos, float yaw) {
		double[] at = local(origin, facing, pos);
		Vec3 dir = Vec3.directionFromRotation(0.0F, yaw);
		double heading = dir.x * facing.getStepX() + dir.z * facing.getStepZ();
		if (Math.abs(heading) < 0.7 || at[1] < RUNWAY_R0 - 1 || at[1] > LANE_R1 + 1) {
			return null;
		}
		int s = heading < 0 ? -1 : 1;
		List<double[]> p = new ArrayList<>();
		double fa = at[0];
		double ra = at[1];
		if (!approachRoom(stall, fa, s)) {
			// the stall is behind or too close: roll on to a point well past it, turn round there (on the pavement) and come back
			if (ra + 2 * TURN > LANE_R1 - 1) {
				return null;
			}
			double turnAt = s < 0 ? Math.min(fa, stall.f() - ROOM - 10.0) : Math.max(fa, stall.f() + ROOM + 10.0);
			if (Math.abs(turnAt + s * TURN) > RUNWAY_HALF) {
				return null;
			}
			for (double f = fa + s * 4.0; s < 0 ? f > turnAt : f < turnAt; f += s * 4.0) {
				p.add(new double[] {f, ra});
			}
			fa = turnAt;
			for (int deg = 0; deg <= 180; deg += 15) {
				double theta = Math.toRadians(s < 0 ? -90 - deg : -90 + deg);
				p.add(new double[] {fa + TURN * Math.cos(theta), ra + TURN + TURN * Math.sin(theta)});
			}
			ra += 2 * TURN;
			s = -s;
			if (!approachRoom(stall, fa, s)) {
				return null;
			}
		}
		double cf = s < 0 ? stall.f() + TURN : stall.f() - TURN;
		double room = s < 0 ? fa - (cf + 2.0) : (cf - 2.0) - fa;
		double shift = Math.min(40.0, room);
		int n = (int) Math.ceil(shift / 3.0);
		for (int i = 1; i <= n; i++) {
			double t = (double) i / n;
			double k = t * t * (3.0 - 2.0 * t);
			p.add(new double[] {fa + s * shift * t, ra + (LANE_MID - ra) * k});
		}
		for (double f = fa + s * (shift + 4.0); s < 0 ? f > cf + 1.0 : f < cf - 1.0; f += s * 4.0) {
			p.add(new double[] {f, LANE_MID});
		}
		for (int deg = 90; s < 0 ? deg <= 180 : deg >= 0; deg += s < 0 ? 15 : -15) {
			p.add(new double[] {cf + TURN * Math.cos(Math.toRadians(deg)), LANE_MID - TURN + TURN * Math.sin(Math.toRadians(deg))});
		}
		return new Taxi(toWorld(origin, facing, p), world(origin, facing, stall.f(), stall.r()), stallYaw(facing));
	}

	/** Is the stall far enough ahead of an aircraft at {@code f} rolling in direction {@code s} (-1: towards -f) to turn in to it? */
	private static boolean approachRoom(Stall stall, double f, int s) {
		double cf = s < 0 ? stall.f() + TURN : stall.f() - TURN;
		return (s < 0 ? f - (cf + 2.0) : (cf - 2.0) - f) >= ROOM;
	}

	private static List<Vec3> toWorld(BlockPos origin, Direction facing, List<double[]> local) {
		List<Vec3> out = new ArrayList<>(local.size());
		for (double[] q : local) {
			out.add(world(origin, facing, q[0], q[1]));
		}
		return out;
	}
}
