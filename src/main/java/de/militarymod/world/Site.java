package de.militarymod.world;

/**
 * A special place of the map: a civil airport, an air force base, a harbour, a naval base, an island or an enemy stronghold. Like the rest of
 * {@link WorldLayout} this is plain geometry without Minecraft classes.
 *
 * <p>Every site has a local frame: {@code f} runs along the runway or the quay, {@code r} to the right of it. For harbours and
 * naval bases the sea lies towards {@code +r}, the land towards {@code -r}, and {@code (0, 0)} is the middle of the quay edge.
 * For airfields the frame is the one of the military base, for islands {@code (0, 0)} is the middle of the island. A
 * stronghold has its gate towards {@code +r}.
 *
 * @param facing  the direction of {@code +f}
 * @param team    0..3, the side that holds a military site
 * @param variant islands: one of the {@code ISLAND_} constants
 * @param radius  islands: the radius of the land
 */
public record Site(Type type, int x, int z, Facing facing, int team, long seed, int variant, int radius, String name) {

	public enum Type {
		AIRPORT, AIRBASE, HARBOR, NAVY, ISLAND, STRONGHOLD;

		public boolean coastal() {
			return this == HARBOR || this == NAVY;
		}

		public boolean airfield() {
			return this == AIRPORT || this == AIRBASE;
		}
	}

	/** The four directions, clockwise, seen from above (x east, z south). */
	public enum Facing {
		EAST(1, 0), SOUTH(0, 1), WEST(-1, 0), NORTH(0, -1);

		public final int dx;
		public final int dz;

		Facing(int dx, int dz) {
			this.dx = dx;
			this.dz = dz;
		}

		public Facing right() {
			return values()[(ordinal() + 1) & 3];
		}

		public Facing left() {
			return values()[(ordinal() + 3) & 3];
		}
	}

	public static final int ISLAND_TROPICAL = 0;
	public static final int ISLAND_LIGHTHOUSE = 1;
	public static final int ISLAND_MILITARY = 2;
	public static final int ISLAND_AIRSTRIP = 3;

	/** Harbour: half length of the quay, depth of the yard on land, how far the piers and the basin reach into the sea. */
	public static final int HARBOR_HALF = 76;
	public static final int HARBOR_LAND = 74;
	public static final int HARBOR_SEA = 100;
	/** The same for a naval base. */
	public static final int NAVY_HALF = 104;
	public static final int NAVY_LAND = 90;
	public static final int NAVY_SEA = 116;
	/** A stronghold: half the edge of its ground (minefield included), and where its outer wall stands. */
	public static final int STRONGHOLD_HALF = 92;
	public static final int STRONGHOLD_WALL = 58;
	/** The command post in the war room of the keep, in the frame of the stronghold. */
	public static final int STRONGHOLD_POST_R = -18;
	/** The shallow water around an island belongs to it. */
	public static final int ISLAND_SHELF = 24;

	/** World x of the local point (f, r). */
	public int wx(int f, int r) {
		return x + facing.dx * f + facing.right().dx * r;
	}

	public int wz(int f, int r) {
		return z + facing.dz * f + facing.right().dz * r;
	}

	/** The local f of a world position. */
	public int f(int px, int pz) {
		return (px - x) * facing.dx + (pz - z) * facing.dz;
	}

	public int r(int px, int pz) {
		return (px - x) * facing.right().dx + (pz - z) * facing.right().dz;
	}

	/** x0, z0, x1, z1 of the local box. */
	public int[] box(int f0, int f1, int r0, int r1) {
		int ax = wx(f0, r0);
		int az = wz(f0, r0);
		int bx = wx(f1, r1);
		int bz = wz(f1, r1);
		return new int[] {Math.min(ax, bx), Math.min(az, bz), Math.max(ax, bx), Math.max(az, bz)};
	}

	/** x0, z0, x1, z1 of everything that belongs to the site. */
	public int[] area() {
		return switch (type) {
			// the same ground as a military base: the south side (behind the runway) is the deeper one
			case AIRPORT, AIRBASE -> box(-125, 125, -101, 71);
			case HARBOR -> box(-HARBOR_HALF, HARBOR_HALF, -HARBOR_LAND, HARBOR_SEA);
			case NAVY -> box(-NAVY_HALF, NAVY_HALF, -NAVY_LAND, NAVY_SEA);
			case ISLAND -> new int[] {x - radius - ISLAND_SHELF, z - radius - ISLAND_SHELF, x + radius + ISLAND_SHELF, z + radius + ISLAND_SHELF};
			case STRONGHOLD -> box(-STRONGHOLD_HALF, STRONGHOLD_HALF, -STRONGHOLD_HALF, STRONGHOLD_HALF);
		};
	}

	public boolean contains(int px, int pz, int margin) {
		int[] a = area();
		return px >= a[0] - margin && px <= a[2] + margin && pz >= a[1] - margin && pz <= a[3] + margin;
	}

	public boolean overlaps(int x0, int z0, int x1, int z1, int margin) {
		int[] a = area();
		return x1 >= a[0] - margin && x0 <= a[2] + margin && z1 >= a[1] - margin && z0 <= a[3] + margin;
	}
}
