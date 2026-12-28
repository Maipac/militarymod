package de.militarymod.world;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;

/**
 * The map of the "Militärwelt", computed from the world seed alone: where the sea is, which cities, bases and countryside
 * the world consists of and where the highways run. No Minecraft classes, so that the same answers come out on every thread
 * and in every chunk.
 *
 * <p>The world is a grid of cells of {@value #CELL} blocks. Every cell has a node; neighbouring nodes are joined by a
 * highway. A cell holds a city around its node, a military base next to it, one of the special places ({@link Site}: airport,
 * air force base, harbour, naval base, island) or countryside. Around the spawn the cells follow a fixed pattern (turned by the
 * seed), so that there is always something to see and something to fight. Further out stand the strongholds of the enemy
 * with their generals: one close to the start, and then one in every square of {@value #PROVINCE} x {@value #PROVINCE} cells.
 *
 * <p>The special places came later than the first worlds. Cells in which something had been generated before keep exactly their
 * old content (see {@link #protect}), so that nothing is ever cut off at the edge of the explored land.
 */
public final class WorldLayout {
	public static final int CELL = 768;
	private static final int HALF_CELL = CELL / 2;
	/** Top solid block of the flat land; players stand one above it. */
	public static final int SURFACE_Y = 63;
	/** First block above the water. */
	public static final int SEA_LEVEL = 63;
	/** Half width of a highway (the road itself; {@code 2 * ROAD_HALF + 1} blocks wide). */
	public static final int ROAD_HALF = 5;

	/** A highway or avenue piece: a straight axis parallel stretch of its centre line. */
	public record Road(int x0, int z0, int x1, int z1, boolean alongX) {
		/** Signed offset of (x, z) from the centre line, or {@link Integer#MIN_VALUE} if further away than {@code half}. */
		public int offset(int x, int z, int half) {
			if (x < x0 - half || x > x1 + half || z < z0 - half || z > z1 + half) {
				return Integer.MIN_VALUE;
			}
			return alongX ? z - z0 : x - x0;
		}
	}

	public enum Style {
		AMERICAN, EUROPEAN
	}

	public enum Kind {
		METROPOLIS, CITY, TOWN, BASE, COUNTRY, SEA, SITE;

		public boolean isCity() {
			return this == METROPOLIS || this == CITY || this == TOWN;
		}
	}

	/** A military base: centre of the compound, whether its runway looks east (gate south) or west (gate north), team. */
	public record Base(int x, int z, boolean facingEast, int team) {}

	/**
	 * One cell of the map. {@code city} and {@code base} are null unless the kind says so. {@code site} is set in cells of the
	 * kind SITE, and in cells of the kind SEA that have an island or a harbour.
	 */
	public record Cell(int i, int j, int nodeX, int nodeZ, Kind kind, City city, Base base, Site site) {}

	/** A city around the node of its cell. */
	public final class City {
		public final int i;
		public final int j;
		public final int x;
		public final int z;
		public final Kind kind;
		public final Style style;
		/** Half the edge of the square the city lives in. */
		public final int half;
		/** Distance of the street lines. */
		public final int period;
		public final boolean occupied;
		public final String name;
		public final long seed;

		private City(int i, int j, int x, int z, Kind kind, Style style, boolean occupied, long seed) {
			this.i = i;
			this.j = j;
			this.x = x;
			this.z = z;
			this.kind = kind;
			this.style = style;
			this.occupied = occupied;
			this.seed = seed;
			this.half = halfOf(kind);
			this.period = periodOf(kind, style);
			this.name = cityName(style, seed);
		}

		public String id() {
			return i + "," + j;
		}

		/** Half width of the street with its sidewalks on the street line {@code k}; line 0 is the main avenue (the highway). */
		public int streetHalf(int k) {
			return k == 0 ? 7 : 5;
		}

		/** Is there a city block between the street lines bi, bi+1 (in x) and bj, bj+1 (in z)? */
		public boolean block(int bi, int bj) {
			double cu = (bi + 0.5) * period;
			double cv = (bj + 0.5) * period;
			double du = Math.abs(cu) / half;
			double dv = Math.abs(cv) / half;
			double dist = Math.sqrt(Math.sqrt(du * du * du * du + dv * dv * dv * dv));
			double ragged = (unit(seed, bi, bj, 91) - 0.5) * 0.24;
			boolean centre = bi >= -1 && bi <= 0 && bj >= -1 && bj <= 0;
			if (!centre && dist + ragged > 0.93) {
				return false;
			}
			int x0 = x + bi * period;
			int z0 = z + bj * period;
			return natural(x0 + 4, z0 + 4) > SHORE && natural(x0 + period - 4, z0 + 4) > SHORE && natural(x0 + 4, z0 + period - 4) > SHORE
				&& natural(x0 + period - 4, z0 + period - 4) > SHORE && natural(x0 + period / 2, z0 + period / 2) > SHORE;
		}

		/** How far from the centre a block is: 0 in the middle, 1 at the edge. */
		public double zone(int bi, int bj) {
			double cu = (bi + 0.5) * period;
			double cv = (bj + 0.5) * period;
			return Math.sqrt(cu * cu + cv * cv) / half;
		}

		public boolean contains(int px, int pz, int margin) {
			return Math.abs(px - x) <= half + margin && Math.abs(pz - z) <= half + margin;
		}
	}

	private static final double SHORE = 0.02;
	private static final int SEA_RADIUS = 1150;
	private static final Map<Long, WorldLayout> CACHE = new ConcurrentHashMap<>();
	/** Keys of the cells that keep their old content in the world that is running. */
	private static volatile Set<Long> protectedCells = Set.of();
	/** Keys of the cells whose cities stay occupied or free as they were before the roll for it was mended. */
	private static volatile Set<Long> oldOccupationCells = Set.of();
	/** Keys of the cells that had been explored before there were strongholds: they never get one. */
	private static volatile Set<Long> noStrongholdCells = Set.of();
	/** Edge, in cells, of the squares that hold one stronghold each. */
	private static final int PROVINCE = 4;
	/** No key of a cell: nothing fits. */
	private static final long NOWHERE = Long.MIN_VALUE;

	private final long seed;
	private final Set<Long> explored;
	private final Set<Long> oldOccupation;
	private final Set<Long> noStronghold;
	private final Map<Long, Long> provinces = new ConcurrentHashMap<>();
	private volatile Long nearStronghold;
	/** Quarter turns of the fixed pattern around the spawn. */
	private final int turn;
	private final int seaX;
	private final int seaZ;
	private final Map<Long, Cell> cells = new ConcurrentHashMap<>();
	private final Map<Long, List<Road>> roads = new ConcurrentHashMap<>();

	private WorldLayout(long seed, Set<Long> explored, Set<Long> oldOccupation, Set<Long> noStronghold) {
		this.seed = seed;
		this.explored = explored;
		this.oldOccupation = oldOccupation;
		this.noStronghold = noStronghold;
		this.turn = (int) (mix(seed, 0, 0, 1) & 3);
		int[] sea = turned(0, 1);
		this.seaX = sea[0] * 2900;
		this.seaZ = sea[1] * 2900;
	}

	public static WorldLayout of(long seed) {
		return CACHE.computeIfAbsent(seed, s -> new WorldLayout(s, protectedCells, oldOccupationCells, noStrongholdCells));
	}

	/**
	 * Sets the cells (see {@link #key}) of the world that is about to run which were explored before the map changed:
	 * {@code cells} have no special places, the cities in {@code occupation} stay occupied or free as before, and
	 * {@code strongholds} get no stronghold. Forgets every map computed so far, so call it before the world is generated.
	 */
	public static void protect(Set<Long> cells, Set<Long> occupation, Set<Long> strongholds) {
		protectedCells = Set.copyOf(cells);
		oldOccupationCells = Set.copyOf(occupation);
		noStrongholdCells = Set.copyOf(strongholds);
		CACHE.clear();
	}

	public long seed() {
		return seed;
	}

	// ------------------------------------------------------------------ hashing and noise

	public static long mix(long seed, long a, long b, long salt) {
		long h = seed ^ 0x9E3779B97F4A7C15L;
		h = (h + a * 0xC2B2AE3D27D4EB4FL) * 0xBF58476D1CE4E5B9L;
		h ^= h >>> 29;
		h = (h + b * 0x165667B19E3779F9L) * 0x94D049BB133111EBL;
		h ^= h >>> 32;
		h = (h + salt * 0x27D4EB2F165667C5L) * 0xD6E8FEB86659FD93L;
		h ^= h >>> 32;
		return h;
	}

	/** A number in [0, 1) that depends only on the arguments. */
	public static double unit(long seed, long a, long b, long salt) {
		return (mix(seed, a, b, salt) >>> 11) * 0x1.0p-53;
	}

	/**
	 * Like {@link #unit}, but independent of the rolls with other salts. {@code unit} alone is not: for the same cell its
	 * results for two salts lie a fixed distance apart, so one roll would follow the other.
	 */
	static double roll(long seed, long a, long b, long salt) {
		long h = mix(seed, a, b, salt);
		h = (h ^ (h >>> 30)) * 0xBF58476D1CE4E5B9L;
		h = (h ^ (h >>> 27)) * 0x94D049BB133111EBL;
		h ^= h >>> 31;
		return (h >>> 11) * 0x1.0p-53;
	}

	/** Smooth value noise in [-1, 1]. */
	private double noise(double x, double z, int salt) {
		int ix = (int) Math.floor(x);
		int iz = (int) Math.floor(z);
		double fx = x - ix;
		double fz = z - iz;
		double sx = fx * fx * (3.0 - 2.0 * fx);
		double sz = fz * fz * (3.0 - 2.0 * fz);
		double a = unit(seed, ix, iz, salt);
		double b = unit(seed, ix + 1, iz, salt);
		double c = unit(seed, ix, iz + 1, salt);
		double d = unit(seed, ix + 1, iz + 1, salt);
		double top = a + (b - a) * sx;
		double bottom = c + (d - c) * sx;
		return (top + (bottom - top) * sz) * 2.0 - 1.0;
	}

	// ------------------------------------------------------------------ land and sea

	/**
	 * Positive on land, negative in the sea; small values are the coast. Special places change the natural coast: harbours and
	 * naval bases straighten it, islands rise out of the water.
	 */
	public double land(int x, int z) {
		double natural = natural(x, z);
		Site site = cellAt(x, z).site();
		return site == null ? natural : shaped(site, x, z, natural);
	}

	private double shaped(Site site, int x, int z, double natural) {
		switch (site.type()) {
			case HARBOR, NAVY -> {
				int half = site.type() == Site.Type.NAVY ? Site.NAVY_HALF : Site.HARBOR_HALF;
				int land = site.type() == Site.Type.NAVY ? Site.NAVY_LAND : Site.HARBOR_LAND;
				int sea = site.type() == Site.Type.NAVY ? Site.NAVY_SEA : Site.HARBOR_SEA;
				int f = site.f(x, z);
				int r = site.r(x, z);
				if (Math.abs(f) > half || r < -land || r > sea) {
					return natural;
				}
				// firm ground behind the quay, deep water in front of it
				return r <= 0 ? 0.3 : -0.085;
			}
			case ISLAND -> {
				double inside = inland(site, x, z);
				if (inside >= 0.0) {
					// a ring of sand, then grass
					return inside < 5.0 ? SHORE * 0.5 : 0.2;
				}
				if (inside < -Site.ISLAND_SHELF) {
					return natural;
				}
				// shallow water around the island
				return Math.max(natural, -0.008 + inside * 0.005);
			}
			default -> {
				return natural;
			}
		}
	}

	/** How far inside the coast of an island a spot is (negative: in the water around it). */
	public double inland(Site island, int x, int z) {
		double distance = Math.hypot(x - island.x(), z - island.z());
		double wobble = island.radius() * (0.13 * noise(x / 37.0, z / 37.0, 15) + 0.04 * noise(x / 11.0, z / 11.0, 16));
		return island.radius() * 0.86 + wobble - distance;
	}

	/** The top solid block of a column of dry land: flat, except for the hills of some islands. */
	public int height(int x, int z) {
		Site site = cellAt(x, z).site();
		if (site == null || site.type() != Site.Type.ISLAND) {
			return SURFACE_Y;
		}
		int hill = switch (site.variant()) {
			case Site.ISLAND_TROPICAL -> 9;
			case Site.ISLAND_LIGHTHOUSE -> 7;
			default -> 0;
		};
		if (hill == 0) {
			return SURFACE_Y;
		}
		double inside = inland(site, x, z) - 8.0;
		if (inside <= 0.0) {
			return SURFACE_Y;
		}
		double t = Math.min(1.0, inside / (site.radius() * 0.6));
		double bumps = 1.0 + 0.3 * noise(x / 19.0, z / 19.0, 17);
		return SURFACE_Y + (int) Math.round(hill * t * t * (3.0 - 2.0 * t) * bumps);
	}

	/** The coast as it would be without any special place; the map itself is planned on this. */
	double natural(int x, int z) {
		double s = 0.27 + 0.62 * noise(x / 2300.0, z / 2300.0, 11) + 0.24 * noise(x / 800.0, z / 800.0, 12);
		double dx = x - seaX;
		double dz = z - seaZ;
		double toSea = Math.sqrt(dx * dx + dz * dz) + 240.0 * noise(x / 520.0, z / 520.0, 13);
		s = Math.min(s, (toSea - SEA_RADIUS) / 700.0);
		double fromSpawn = Math.sqrt((double) x * x + (double) z * z);
		if (fromSpawn < 1150.0) {
			s = Math.max(s, (1150.0 - fromSpawn) / 1150.0 * 0.8);
		}
		return s + 0.025 * noise(x / 70.0, z / 70.0, 14);
	}

	public boolean water(int x, int z) {
		return land(x, z) < 0.0;
	}

	/** Water depth in blocks (0 on land): shallow at the coast, about 32 far out, deep enough for submarines. */
	public int depth(int x, int z) {
		double s = land(x, z);
		return s >= 0.0 ? 0 : 1 + (int) Math.min(31.0, -s * 150.0);
	}

	public boolean beach(int x, int z) {
		double s = land(x, z);
		return s >= 0.0 && s < SHORE;
	}

	// ------------------------------------------------------------------ cells

	public static int cellOf(int coordinate) {
		return Math.floorDiv(coordinate + HALF_CELL, CELL);
	}

	public static long key(int i, int j) {
		return (long) i << 32 | (j & 0xFFFFFFFFL);
	}

	public Cell cell(int i, int j) {
		Cell cell = cells.get(key(i, j));
		if (cell == null) {
			cell = makeCell(i, j);
			Cell old = cells.putIfAbsent(key(i, j), cell);
			if (old != null) {
				cell = old;
			}
		}
		return cell;
	}

	public Cell cellAt(int x, int z) {
		return cell(cellOf(x), cellOf(z));
	}

	/** The pattern coordinates (a, b) turned by the quarter turns of this seed. */
	private int[] turned(int a, int b) {
		return switch (turn) {
			case 1 -> new int[] {-b, a};
			case 2 -> new int[] {-a, -b};
			case 3 -> new int[] {b, -a};
			default -> new int[] {a, b};
		};
	}

	/** Back from cell coordinates to pattern coordinates. */
	private int[] unturned(int i, int j) {
		return switch (turn) {
			case 1 -> new int[] {j, -i};
			case 2 -> new int[] {-i, -j};
			case 3 -> new int[] {-j, i};
			default -> new int[] {i, j};
		};
	}

	private record Plan(Kind kind, Style style, boolean occupied) {}

	/** The fixed neighbourhood of the spawn; null where the dice decide. */
	private Plan pattern(int i, int j) {
		int[] p = unturned(i, j);
		int a = p[0];
		int b = p[1];
		if (a == 0 && b == 0) {
			return new Plan(Kind.METROPOLIS, Style.AMERICAN, false);
		}
		if (a == -1 && b == 0) {
			return new Plan(Kind.METROPOLIS, Style.EUROPEAN, false);
		}
		if (a == 1 && b == 0) {
			return new Plan(Kind.CITY, Style.EUROPEAN, true);
		}
		if (a == 0 && b == -1) {
			return new Plan(Kind.BASE, Style.AMERICAN, false);
		}
		if (a == 0 && b == 1) {
			return new Plan(Kind.TOWN, Style.AMERICAN, true);
		}
		if (a == 1 && b == 1) {
			return new Plan(Kind.COUNTRY, Style.EUROPEAN, false);
		}
		if (a == -1 && b == -1) {
			return new Plan(Kind.CITY, Style.AMERICAN, false);
		}
		if (a == 1 && b == -1) {
			return new Plan(Kind.TOWN, Style.EUROPEAN, false);
		}
		return null;
	}

	/** What the second ring around the spawn should hold, if it fits there. */
	private Site.Type wantedSite(int i, int j) {
		int[] p = unturned(i, j);
		int a = p[0];
		int b = p[1];
		if (a == 2 && b == 0 || a == -1 && b == -2) {
			return Site.Type.AIRPORT;
		}
		if (a == 0 && b == -2 || a == -2 && b == 1) {
			return Site.Type.AIRBASE;
		}
		return null;
	}

	private Cell makeCell(int i, int j) {
		Cell plain = plainCell(i, j);
		Site stronghold = strongholdIn(i, j);
		if (stronghold != null) {
			return new Cell(i, j, plain.nodeX(), plain.nodeZ(), Kind.SITE, null, null, stronghold);
		}
		if (explored.contains(key(i, j)) || pattern(i, j) != null) {
			return plain;
		}
		Site site = SitePlanner.plan(this, plain, wantedSite(i, j));
		if (site == null) {
			return plain;
		}
		// the node stays where it is, and water stays water: the highways are the same with and without the site
		Kind kind = plain.kind() == Kind.SEA ? Kind.SEA : Kind.SITE;
		return new Cell(i, j, plain.nodeX(), plain.nodeZ(), kind, null, null, site);
	}

	// ------------------------------------------------------------------ strongholds

	/** The stronghold this cell could hold: only open country or a base makes way for one, never a city. */
	private Site strongholdFit(int i, int j) {
		if (noStronghold.contains(key(i, j)) || pattern(i, j) != null || wantedSite(i, j) != null
			|| Math.max(Math.abs(i), Math.abs(j)) < 2) {
			return null;
		}
		Cell plain = plainCell(i, j);
		return plain.kind() == Kind.COUNTRY || plain.kind() == Kind.BASE ? SitePlanner.stronghold(this, plain) : null;
	}

	/** The one close to the start: the first cell that can hold it, ring by ring around the spawn. */
	private long nearStronghold() {
		Long near = nearStronghold;
		if (near == null) {
			near = NOWHERE;
			for (int ring = 2; ring <= 6 && near == NOWHERE; ring++) {
				long best = Long.MAX_VALUE;
				for (int i = -ring; i <= ring; i++) {
					for (int j = -ring; j <= ring; j++) {
						if (Math.max(Math.abs(i), Math.abs(j)) != ring || strongholdFit(i, j) == null) {
							continue;
						}
						long order = mix(seed, i, j, 90);
						if (order < best) {
							best = order;
							near = key(i, j);
						}
					}
				}
			}
			nearStronghold = near;
		}
		return near;
	}

	/**
	 * The cell of a province that holds its stronghold. Only the first 3 x 3 cells of a province are in the running, so two
	 * neighbours are never right next to each other, and none stands close to the one by the start.
	 */
	private long strongholdOfProvince(int pi, int pj) {
		Long chosen = provinces.get(key(pi, pj));
		if (chosen == null) {
			chosen = NOWHERE;
			long best = Long.MAX_VALUE;
			long near = nearStronghold();
			for (int i = pi * PROVINCE; i < pi * PROVINCE + PROVINCE - 1; i++) {
				for (int j = pj * PROVINCE; j < pj * PROVINCE + PROVINCE - 1; j++) {
					long order = mix(seed, i, j, 91);
					boolean crowded = near != NOWHERE && Math.abs(i - (int) (near >> 32)) <= 2 && Math.abs(j - (int) near) <= 2;
					if (order < best && !crowded && strongholdFit(i, j) != null) {
						best = order;
						chosen = key(i, j);
					}
				}
			}
			provinces.put(key(pi, pj), chosen);
		}
		return chosen;
	}

	private Site strongholdIn(int i, int j) {
		long here = key(i, j);
		if (here == nearStronghold() || here == strongholdOfProvince(Math.floorDiv(i, PROVINCE), Math.floorDiv(j, PROVINCE))) {
			return strongholdFit(i, j);
		}
		return null;
	}

	/** The name of the general of a stronghold. */
	public static String generalName(Site stronghold) {
		return SitePlanner.general(stronghold);
	}

	/** The cell without special places. */
	private Cell plainCell(int i, int j) {
		boolean origin = i == 0 && j == 0;
		Plan plan = pattern(i, j);
		long cellSeed = mix(seed, i, j, 21);
		Kind kind;
		Style style;
		boolean occupied;
		if (plan != null) {
			kind = plan.kind;
			style = plan.style;
			occupied = plan.occupied;
		} else {
			double r = unit(seed, i, j, 22);
			kind = r < 0.27 ? Kind.METROPOLIS : r < 0.47 ? Kind.CITY : r < 0.70 ? Kind.TOWN : r < 0.82 ? Kind.BASE : Kind.COUNTRY;
			// the style changes by region: 2 x 2 cells share it
			style = unit(seed, Math.floorDiv(i, 2), Math.floorDiv(j, 2), 23) < 0.5 ? Style.AMERICAN : Style.EUROPEAN;
			// with unit() every small town was occupied and no big city; explored cells keep it, so nothing flips under the player
			double r24 = oldOccupation.contains(key(i, j)) ? unit(seed, i, j, 24) : roll(seed, i, j, 24);
			occupied = r24 < 0.36;
		}
		int jitter = switch (kind) {
			case METROPOLIS -> 40;
			case CITY -> 64;
			case TOWN -> 110;
			case BASE -> 32;
			default -> 200;
		};
		int nodeX = i * CELL + (origin ? 0 : (int) Math.round((unit(seed, i, j, 25) * 2.0 - 1.0) * jitter));
		int nodeZ = j * CELL + (origin ? 0 : (int) Math.round((unit(seed, i, j, 26) * 2.0 - 1.0) * jitter));
		if (natural(nodeX, nodeZ) < 0.03) {
			return new Cell(i, j, nodeX, nodeZ, Kind.SEA, null, null, null);
		}
		if (kind.isCity()) {
			if (landShare(nodeX - halfOf(kind), nodeZ - halfOf(kind), nodeX + halfOf(kind), nodeZ + halfOf(kind)) < 0.55) {
				return new Cell(i, j, nodeX, nodeZ, Kind.COUNTRY, null, null, null);
			}
			City city = new City(i, j, nodeX, nodeZ, kind, style, occupied, cellSeed);
			return new Cell(i, j, nodeX, nodeZ, kind, city, null, null);
		}
		if (kind == Kind.BASE) {
			Base base = placeBase(i, j, nodeX, nodeZ, cellSeed);
			if (base != null) {
				return new Cell(i, j, nodeX, nodeZ, kind, null, base, null);
			}
			kind = Kind.COUNTRY;
		}
		return new Cell(i, j, nodeX, nodeZ, kind, null, null, null);
	}

	/**
	 * A base lies in one of the four quarters between the highways through the node, its gate towards the highway that runs
	 * east to west. The quarter is picked by the dice; the first one that is all dry wins.
	 */
	private Base placeBase(int i, int j, int nodeX, int nodeZ, long cellSeed) {
		int first = (int) (mix(cellSeed, 1, 2, 3) & 3);
		for (int n = 0; n < 4; n++) {
			int quarter = (first + n) & 3;
			int sx = (quarter & 1) == 0 ? 1 : -1;
			int sz = (quarter & 2) == 0 ? -1 : 1;
			int x = nodeX + sx * 156;
			int z = nodeZ + sz * 92;
			// north of the highway the base looks east (gate south), south of it west (gate north)
			boolean facingEast = sz < 0;
			Base base = new Base(x, z, facingEast, (int) Math.floorMod(mix(cellSeed, 4, 5, 6), 4L));
			int[] area = baseArea(base);
			if (landShare(area[0], area[1], area[2], area[3]) > 0.999) {
				return base;
			}
		}
		return null;
	}

	/** x0, z0, x1, z1 of everything that belongs to a base, minefield included. */
	public static int[] baseArea(Base base) {
		int north = base.facingEast ? 101 : 71;
		int south = base.facingEast ? 71 : 101;
		return new int[] {base.x - 125, base.z - north, base.x + 125, base.z + south};
	}

	double landShare(int x0, int z0, int x1, int z1) {
		int dry = 0;
		int all = 0;
		for (int x = x0; x <= x1; x += 24) {
			for (int z = z0; z <= z1; z += 24) {
				all++;
				if (natural(x, z) > SHORE) {
					dry++;
				}
			}
		}
		return (double) dry / all;
	}

	private static int halfOf(Kind kind) {
		return switch (kind) {
			case METROPOLIS -> 232;
			case CITY -> 160;
			default -> 96;
		};
	}

	private static int periodOf(Kind kind, Style style) {
		int american = switch (kind) {
			case METROPOLIS -> 48;
			case CITY -> 44;
			default -> 40;
		};
		return style == Style.AMERICAN ? american : american - 4;
	}

	// ------------------------------------------------------------------ names

	private static final String[] US_FIRST = {"Liberty", "Cedar", "Oak", "Maple", "Silver", "Golden", "River", "Lake", "Harbor", "Franklin",
		"Madison", "Clear", "Eagle", "Stone", "Pine", "Sunset", "Spring", "Victory", "Fair", "Grand"};
	private static final String[] US_SECOND = {" City", "ville", " Falls", " Springs", " Heights", "ton", " Harbor", " Ridge", "field", " Grove"};
	private static final String[] EU_FIRST = {"Neu", "Alt", "Birken", "Adler", "König", "Stein", "Rosen", "Eichen", "Falken", "Linden",
		"Wolfs", "Silber", "Grün", "Hohen", "Kirch", "Mühl", "Schön", "Bären", "Sonnen", "Ober"};
	private static final String[] EU_SECOND = {"stadt", "burg", "berg", "dorf", "au", "feld", "hafen", "bach", "heim", "brück", "tal", "hausen", "walde", "furt"};

	private static String cityName(Style style, long seed) {
		String[] first = style == Style.AMERICAN ? US_FIRST : EU_FIRST;
		String[] second = style == Style.AMERICAN ? US_SECOND : EU_SECOND;
		String a = first[(int) (unit(seed, 1, 1, 31) * first.length)];
		int b = (int) (unit(seed, 2, 2, 32) * second.length);
		if (second[b].trim().equalsIgnoreCase(a)) {
			b = (b + 1) % second.length;
		}
		return a + second[b];
	}

	// ------------------------------------------------------------------ queries

	/** The city whose square (plus {@code margin}) contains the point, or null. */
	public City cityAt(int x, int z, int margin) {
		City city = cellAt(x, z).city();
		return city != null && city.contains(x, z, margin) ? city : null;
	}

	/** The base whose area (plus {@code margin}) contains the point, or null. */
	public Base baseAt(int x, int z, int margin) {
		Base base = cellAt(x, z).base();
		if (base == null) {
			return null;
		}
		int[] a = baseArea(base);
		return x >= a[0] - margin && x <= a[2] + margin && z >= a[1] - margin && z <= a[3] + margin ? base : null;
	}

	/** The special place whose area (plus {@code margin}) contains the point, or null. */
	public Site siteAt(int x, int z, int margin) {
		Site site = cellAt(x, z).site();
		return site != null && site.contains(x, z, margin) ? site : null;
	}

	/** Cities of the cells within {@code radius} cells around the point. */
	public List<City> citiesAround(int x, int z, int radius) {
		List<City> list = new ArrayList<>();
		for (int i = cellOf(x) - radius; i <= cellOf(x) + radius; i++) {
			for (int j = cellOf(z) - radius; j <= cellOf(z) + radius; j++) {
				City city = cell(i, j).city();
				if (city != null) {
					list.add(city);
				}
			}
		}
		return list;
	}

	// ------------------------------------------------------------------ roads

	/** The pieces that start in a cell: its highways to the east and to the south, and the drive of its base. */
	private List<Road> roadsOf(int i, int j) {
		List<Road> list = roads.get(key(i, j));
		if (list == null) {
			list = makeRoads(i, j);
			List<Road> old = roads.putIfAbsent(key(i, j), list);
			if (old != null) {
				list = old;
			}
		}
		return list;
	}

	private List<Road> makeRoads(int i, int j) {
		List<Road> list = new ArrayList<>();
		Cell here = cell(i, j);
		if (here.kind() == Kind.SEA) {
			return list;
		}
		Cell east = cell(i + 1, j);
		if (east.kind() != Kind.SEA) {
			int border = i * CELL + HALF_CELL;
			List<Road> path = new ArrayList<>();
			path.add(piece(here.nodeX(), here.nodeZ(), border, here.nodeZ()));
			path.add(piece(border, here.nodeZ(), border, east.nodeZ()));
			path.add(piece(border, east.nodeZ(), east.nodeX(), east.nodeZ()));
			if (waterLength(path) <= 220) {
				list.addAll(path);
			}
		}
		Cell south = cell(i, j + 1);
		if (south.kind() != Kind.SEA) {
			int border = j * CELL + HALF_CELL;
			List<Road> path = new ArrayList<>();
			path.add(piece(here.nodeX(), here.nodeZ(), here.nodeX(), border));
			path.add(piece(here.nodeX(), border, south.nodeX(), border));
			path.add(piece(south.nodeX(), border, south.nodeX(), south.nodeZ()));
			if (waterLength(path) <= 220) {
				list.addAll(path);
			}
		}
		Base base = here.base();
		if (base != null) {
			// the drive from the gate to the highway
			int gate = base.z + (base.facingEast ? 61 : -61);
			list.add(piece(base.x, gate, base.x, here.nodeZ()));
		}
		Site site = here.site();
		if (site != null) {
			drive(list, here, site);
		}
		return list;
	}

	/** Airfields, harbours and naval bases have their own access road from the gate to the highway behind it. */
	private void drive(List<Road> list, Cell cell, Site site) {
		if (site.type() == Site.Type.ISLAND) {
			return;
		}
		int gateR = switch (site.type()) {
			case AIRPORT, AIRBASE -> 62;
			case STRONGHOLD -> Site.STRONGHOLD_WALL + 2;
			case HARBOR -> -Site.HARBOR_LAND + 2;
			default -> -Site.NAVY_LAND + 2;
		};
		// the gate looks away from the middle of the site, towards +r at airfields and towards the land at the coast
		Site.Facing out = site.type().airfield() || site.type() == Site.Type.STRONGHOLD ? site.facing().right() : site.facing().left();
		int gx = site.wx(0, gateR);
		int gz = site.wz(0, gateR);
		int ex = out.dx == 0 ? gx : cell.nodeX();
		int ez = out.dz == 0 ? gz : cell.nodeZ();
		if ((ex - gx) * out.dx + (ez - gz) * out.dz <= 0 || cell.kind() == Kind.SEA) {
			return;
		}
		Road road = piece(gx, gz, ex, ez);
		if (waterLength(List.of(road)) == 0) {
			list.add(road);
		}
	}

	private static Road piece(int ax, int az, int bx, int bz) {
		boolean alongX = az == bz;
		return new Road(Math.min(ax, bx), Math.min(az, bz), Math.max(ax, bx), Math.max(az, bz), alongX);
	}

	private int waterLength(List<Road> path) {
		int wet = 0;
		for (Road road : path) {
			for (int x = road.x0; x <= road.x1; x += road.alongX ? 8 : Integer.MAX_VALUE / 2) {
				for (int z = road.z0; z <= road.z1; z += road.alongX ? Integer.MAX_VALUE / 2 : 8) {
					if (water(x, z)) {
						wet += 8;
					}
				}
			}
		}
		return wet;
	}

	/** All road pieces that come within {@code margin} blocks of the rectangle. */
	public List<Road> roadsNear(int x0, int z0, int x1, int z1, int margin) {
		List<Road> found = new ArrayList<>();
		for (int i = cellOf(x0 - margin) - 1; i <= cellOf(x1 + margin) + 1; i++) {
			for (int j = cellOf(z0 - margin) - 1; j <= cellOf(z1 + margin) + 1; j++) {
				for (Road road : roadsOf(i, j)) {
					if (road.x1 + margin >= x0 && road.x0 - margin <= x1 && road.z1 + margin >= z0 && road.z0 - margin <= z1) {
						found.add(road);
					}
				}
			}
		}
		return found;
	}

	/** Is the rectangle free of cities, bases and highways (for fields, farms and vanilla buildings)? */
	public boolean free(int x0, int z0, int x1, int z1, int margin) {
		for (int cx = cellOf(x0 - margin); cx <= cellOf(x1 + margin); cx++) {
			for (int cz = cellOf(z0 - margin); cz <= cellOf(z1 + margin); cz++) {
				Cell cell = cell(cx, cz);
				City city = cell.city();
				if (city != null && x1 >= city.x - city.half - margin && x0 <= city.x + city.half + margin
					&& z1 >= city.z - city.half - margin && z0 <= city.z + city.half + margin) {
					return false;
				}
				Base base = cell.base();
				if (base != null) {
					int[] a = baseArea(base);
					if (x1 >= a[0] - margin && x0 <= a[2] + margin && z1 >= a[1] - margin && z0 <= a[3] + margin) {
						return false;
					}
				}
				Site site = cell.site();
				if (site != null && site.overlaps(x0, z0, x1, z1, margin)) {
					return false;
				}
			}
		}
		return roadsNear(x0, z0, x1, z1, ROAD_HALF + 2 + margin).isEmpty();
	}

	// ------------------------------------------------------------------ countryside climate

	public enum Land {
		PLAINS, MEADOW, FLOWERS, FOREST, BIRCH, TAIGA, SNOW, DESERT, SAVANNA
	}

	/** The kind of countryside, in big regions. Around the spawn it is always temperate. */
	public Land countryside(int x, int z) {
		double heat = noise(x / 2600.0, z / 2600.0, 41) + 0.08 * noise(x / 140.0, z / 140.0, 43);
		double wet = noise(x / 620.0, z / 620.0, 42) + 0.12 * noise(x / 90.0, z / 90.0, 44);
		if ((double) x * x + (double) z * z < 1600.0 * 1600.0) {
			heat *= 0.3;
		}
		if (heat < -0.45) {
			return wet > 0.1 ? Land.TAIGA : Land.SNOW;
		}
		if (heat > 0.45) {
			return wet < 0.0 ? Land.DESERT : Land.SAVANNA;
		}
		if (wet > 0.28) {
			return noise(x / 300.0, z / 300.0, 45) > 0.0 ? Land.FOREST : Land.BIRCH;
		}
		if (wet > -0.05) {
			return noise(x / 250.0, z / 250.0, 46) > 0.35 ? Land.FLOWERS : Land.MEADOW;
		}
		return Land.PLAINS;
	}
}
