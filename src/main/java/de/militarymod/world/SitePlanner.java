package de.militarymod.world;

import de.militarymod.team.Team;
import java.util.ArrayList;
import java.util.List;

/**
 * Decides where the special places of the map lie (see {@link Site}). Every site stays inside its own cell and clear of the
 * highways, so that the rest of the map is exactly what it would be without it.
 *
 * <p>Only the natural coast line is looked at here: the sites change the terrain themselves.
 */
final class SitePlanner {
	private SitePlanner() {}

	/** Free ground between a site and the border of its cell. */
	private static final int BORDER = 12;
	/** Half width of the strips along the highways that a site stays out of. */
	private static final int ROAD_STRIP = 18;

	/**
	 * The site of a cell, or null. Cells with a city or town never get one, so no city makes way for a site. {@code wanted} is what the fixed neighbourhood of the spawn asks for; if that does not fit,
	 * the dice decide as anywhere else.
	 */
	static Site plan(WorldLayout map, WorldLayout.Cell cell, Site.Type wanted) {
		long seed = map.seed();
		int i = cell.i();
		int j = cell.j();
		if (cell.city() != null) {
			return null;
		}
		long siteSeed = WorldLayout.mix(seed, i, j, 70);
		boolean sea = cell.kind() == WorldLayout.Kind.SEA;

		if (wanted != null && wanted.airfield() && !sea) {
			Site site = airfield(map, cell, wanted, siteSeed);
			if (site != null) {
				return site;
			}
		}

		// ---- a harbour or a naval base wherever there is a proper stretch of coast
		double coastRoll = WorldLayout.roll(seed, i, j, 71);
		if (coastRoll < 0.75) {
			Site.Type first = coastRoll < 0.36 ? Site.Type.NAVY : Site.Type.HARBOR;
			Site site = coast(map, cell, first, siteSeed);
			if (site == null && first == Site.Type.NAVY) {
				site = coast(map, cell, Site.Type.HARBOR, siteSeed);
			}
			if (site != null) {
				return site;
			}
		}

		// ---- islands in open water
		if (WorldLayout.roll(seed, i, j, 72) < 0.65) {
			Site site = island(map, cell, siteSeed);
			if (site != null) {
				return site;
			}
		}

		// ---- airfields inland
		if (!sea) {
			double roll = WorldLayout.roll(seed, i, j, 73);
			// BASE cells hold a military base of their own, or nothing if its site was too wet
			double airport = cell.kind() == WorldLayout.Kind.COUNTRY ? 0.55 : 0.0;
			double airbase = cell.kind() == WorldLayout.Kind.COUNTRY ? 0.35 : 0.30;
			if (roll < airport) {
				return airfield(map, cell, Site.Type.AIRPORT, siteSeed);
			}
			if (roll < airport + airbase) {
				return airfield(map, cell, Site.Type.AIRBASE, siteSeed);
			}
		}
		return null;
	}

	// ------------------------------------------------------------------ checks

	private static boolean insideCell(WorldLayout.Cell cell, int[] a) {
		int half = WorldLayout.CELL / 2 - BORDER;
		int cx = cell.i() * WorldLayout.CELL;
		int cz = cell.j() * WorldLayout.CELL;
		return a[0] >= cx - half && a[1] >= cz - half && a[2] <= cx + half && a[3] <= cz + half;
	}

	/** Highways run through the node of a cell from west to east and from north to south; water cells have none. */
	private static boolean offRoads(WorldLayout.Cell cell, int[] a) {
		if (cell.kind() == WorldLayout.Kind.SEA) {
			return true;
		}
		boolean x = a[2] < cell.nodeX() - ROAD_STRIP || a[0] > cell.nodeX() + ROAD_STRIP;
		boolean z = a[3] < cell.nodeZ() - ROAD_STRIP || a[1] > cell.nodeZ() + ROAD_STRIP;
		return x && z;
	}

	// ------------------------------------------------------------------ airfields

	/** Like a military base: in one of the four quarters between the highways, the gate towards the east-west one. */
	private static Site airfield(WorldLayout map, WorldLayout.Cell cell, Site.Type type, long siteSeed) {
		int first = (int) (WorldLayout.mix(siteSeed, 1, 2, 3) & 3);
		for (int n = 0; n < 4; n++) {
			int quarter = (first + n) & 3;
			int sx = (quarter & 1) == 0 ? 1 : -1;
			int sz = (quarter & 2) == 0 ? -1 : 1;
			int x = cell.nodeX() + sx * 156;
			int z = cell.nodeZ() + sz * 92;
			Site.Facing facing = sz < 0 ? Site.Facing.EAST : Site.Facing.WEST;
			int team = (int) Math.floorMod(WorldLayout.mix(siteSeed, 4, 5, 6), 4L);
			Site site = new Site(type, x, z, facing, team, siteSeed, 0, 0, name(type, siteSeed));
			int[] a = site.area();
			if (insideCell(cell, a) && offRoads(cell, a) && map.landShare(a[0], a[1], a[2], a[3]) > 0.999) {
				return site;
			}
		}
		return null;
	}

	// ------------------------------------------------------------------ strongholds

	/**
	 * A stronghold in this cell, or null if none fits: like an airfield in one of the four quarters between the highways, on
	 * dry ground, its gate towards the highway that runs east to west. The enemy holds every one of them.
	 */
	static Site stronghold(WorldLayout map, WorldLayout.Cell cell) {
		long siteSeed = WorldLayout.mix(map.seed(), cell.i(), cell.j(), 92);
		int offset = Site.STRONGHOLD_HALF + ROAD_STRIP + 4;
		int first = (int) (WorldLayout.mix(siteSeed, 1, 2, 3) & 3);
		for (int n = 0; n < 4; n++) {
			int quarter = (first + n) & 3;
			int sx = (quarter & 1) == 0 ? 1 : -1;
			int sz = (quarter & 2) == 0 ? -1 : 1;
			Site.Facing facing = sz < 0 ? Site.Facing.EAST : Site.Facing.WEST;
			Site site = new Site(Site.Type.STRONGHOLD, cell.nodeX() + sx * offset, cell.nodeZ() + sz * offset, facing,
				Team.RED.ordinal(), siteSeed, 0, 0, pickName(STRONGHOLDS, siteSeed, 93));
			int[] a = site.area();
			if (insideCell(cell, a) && offRoads(cell, a) && map.landShare(a[0], a[1], a[2], a[3]) > 0.999) {
				return site;
			}
		}
		return null;
	}

	private static final String[] STRONGHOLDS = {"Eisenfaust", "Schwarzfels", "Donnerfeste", "Rabenhorst", "Sturmkrone", "Stahlwall",
		"Drachenzahn", "Nachtwacht", "Blutfels", "Wolfskralle", "Eisenkrone", "Sturmauge"};
	private static final String[] GENERALS = {"Volkov", "Krause", "Moreau", "Drago", "Steiner", "Kaminski", "Vargas", "Orlow",
		"Brandt", "Sokol", "Korsak", "Falkenberg"};

	private static String pickName(String[] names, long seed, int salt) {
		return names[(int) (WorldLayout.roll(seed, 7, 7, salt) * names.length)];
	}

	/** The name of the general who commands a stronghold; the same every time. */
	static String general(Site stronghold) {
		return pickName(GENERALS, stronghold.seed(), 94);
	}

	// ------------------------------------------------------------------ coast

	/** Is there both land and water in this cell? Cheap test before the coast is searched. */
	private static boolean mixed(WorldLayout map, WorldLayout.Cell cell) {
		int cx = cell.i() * WorldLayout.CELL;
		int cz = cell.j() * WorldLayout.CELL;
		boolean land = false;
		boolean water = false;
		for (int x = -360; x <= 360; x += 60) {
			for (int z = -360; z <= 360; z += 60) {
				if (map.natural(cx + x, cz + z) < 0.0) {
					water = true;
				} else {
					land = true;
				}
				if (land && water) {
					return true;
				}
			}
		}
		return false;
	}

	private static double waterShare(WorldLayout map, int[] a) {
		int wet = 0;
		int all = 0;
		for (int x = a[0]; x <= a[2]; x += 16) {
			for (int z = a[1]; z <= a[3]; z += 16) {
				all++;
				if (map.natural(x, z) < 0.0) {
					wet++;
				}
			}
		}
		return (double) wet / all;
	}

	private static Site coast(WorldLayout map, WorldLayout.Cell cell, Site.Type type, long siteSeed) {
		if (!mixed(map, cell)) {
			return null;
		}
		int half = type == Site.Type.NAVY ? Site.NAVY_HALF : Site.HARBOR_HALF;
		int land = type == Site.Type.NAVY ? Site.NAVY_LAND : Site.HARBOR_LAND;
		int sea = type == Site.Type.NAVY ? Site.NAVY_SEA : Site.HARBOR_SEA;
		int cx = cell.i() * WorldLayout.CELL;
		int cz = cell.j() * WorldLayout.CELL;
		int team = (int) Math.floorMod(WorldLayout.mix(siteSeed, 4, 5, 6), 4L);
		String name = name(type, siteSeed);
		Site best = null;
		double bestScore = 0.0;
		for (Site.Facing seaward : Site.Facing.values()) {
			Site.Facing along = seaward.left();
			for (int t = -264; t <= 264; t += 44) {
				boolean dry = false;
				for (int s = -340; s <= 340; s += 8) {
					int px = cx + along.dx * t + seaward.dx * s;
					int pz = cz + along.dz * t + seaward.dz * s;
					boolean wet = map.natural(px, pz) < 0.0;
					if (wet && dry) {
						// the edge of the quay, at the last dry spot
						Site site = new Site(type, px - seaward.dx * 6, pz - seaward.dz * 6, along, team, siteSeed, 0, 0, name);
						double score = coastScore(map, cell, site, seaward, half, land, sea);
						if (score > bestScore) {
							bestScore = score;
							best = site;
						}
					}
					dry = !wet;
				}
			}
		}
		return best;
	}

	/** How good the coast at this spot is, or 0 if the site does not fit. */
	private static double coastScore(WorldLayout map, WorldLayout.Cell cell, Site site, Site.Facing seaward, int half, int land, int sea) {
		int[] a = site.area();
		if (!insideCell(cell, a) || !offRoads(cell, a)) {
			return 0.0;
		}
		// open sea behind the piers, not a pond
		for (int out : new int[] {sea + 40, sea + 110}) {
			for (int f : new int[] {-half / 2, 0, half / 2}) {
				if (map.natural(site.wx(f, out), site.wz(f, out)) >= 0.0) {
					return 0.0;
				}
			}
		}
		double behind = 1.0 - waterShare(map, site.box(-half, half, -land, -8));
		double front = waterShare(map, site.box(-half, half, 12, sea));
		if (behind < 0.6 || front < 0.7) {
			return 0.0;
		}
		return behind + front;
	}

	// ------------------------------------------------------------------ islands

	private static boolean openWater(WorldLayout map, int x, int z, int radius) {
		if (map.natural(x, z) >= 0.0) {
			return false;
		}
		for (int ring : new int[] {radius / 2, radius, radius + 28}) {
			int steps = ring > radius ? 24 : 12;
			for (int k = 0; k < steps; k++) {
				double angle = Math.PI * 2.0 * k / steps;
				if (map.natural(x + (int) Math.round(Math.cos(angle) * ring), z + (int) Math.round(Math.sin(angle) * ring)) >= 0.0) {
					return false;
				}
			}
		}
		return true;
	}

	private static Site island(WorldLayout map, WorldLayout.Cell cell, long siteSeed) {
		if (cell.kind() != WorldLayout.Kind.SEA && !mixed(map, cell)) {
			return null;
		}
		int cx = cell.i() * WorldLayout.CELL;
		int cz = cell.j() * WorldLayout.CELL;
		List<int[]> spots = new ArrayList<>();
		for (int gx = -4; gx <= 4; gx++) {
			for (int gz = -4; gz <= 4; gz++) {
				spots.add(new int[] {cx + gx * 64, cz + gz * 64});
			}
		}
		spots.sort((a, b) -> Long.compare(WorldLayout.mix(siteSeed, a[0], a[1], 74), WorldLayout.mix(siteSeed, b[0], b[1], 74)));
		// half of the islands try to be big enough for an airstrip or a base, the others stay small
		boolean big = WorldLayout.unit(siteSeed, 1, 1, 75) < 0.55;
		int[] radii = big ? new int[] {104, 76, 56, 40} : new int[] {56, 40};
		for (int radius : radii) {
			for (int[] spot : spots) {
				Site probe = new Site(Site.Type.ISLAND, spot[0], spot[1], Site.Facing.EAST, 0, siteSeed, 0, radius, "");
				int[] a = probe.area();
				if (!insideCell(cell, a) || !offRoads(cell, a) || !openWater(map, spot[0], spot[1], radius)) {
					continue;
				}
				double roll = WorldLayout.unit(siteSeed, 2, 2, 76);
				int variant;
				if (radius >= 100) {
					variant = roll < 0.55 ? Site.ISLAND_AIRSTRIP : roll < 0.85 ? Site.ISLAND_MILITARY : Site.ISLAND_TROPICAL;
				} else if (radius >= 70) {
					variant = roll < 0.5 ? Site.ISLAND_MILITARY : roll < 0.75 ? Site.ISLAND_TROPICAL : Site.ISLAND_LIGHTHOUSE;
				} else {
					variant = roll < 0.6 ? Site.ISLAND_TROPICAL : Site.ISLAND_LIGHTHOUSE;
				}
				Site.Facing facing = Site.Facing.values()[(int) (WorldLayout.mix(siteSeed, 3, 3, 77) & 3)];
				int team = (int) Math.floorMod(WorldLayout.mix(siteSeed, 4, 5, 6), 4L);
				return new Site(Site.Type.ISLAND, spot[0], spot[1], facing, team, siteSeed, variant, radius, name(Site.Type.ISLAND, siteSeed));
			}
		}
		return null;
	}

	// ------------------------------------------------------------------ names

	private static final String[] PLACES = {"Adler", "Falken", "Möwen", "Nord", "Süd", "West", "Ost", "Sturm", "Kap", "Sonnen", "Silber",
		"Anker", "Delfin", "Korallen", "Wolken", "Eisen", "Habicht", "Seestern", "Bernstein", "Kranich"};

	private static String name(Site.Type type, long seed) {
		String place = PLACES[(int) (WorldLayout.unit(seed, 5, 5, 78) * PLACES.length)];
		String[] second = switch (type) {
			case AIRPORT -> new String[] {"feld", "tal", "berg", "heide", "stadt"};
			case AIRBASE -> new String[] {"horst", "feld", "wacht", "schwinge"};
			case HARBOR -> new String[] {"hafen", "bucht", "kai", "mole"};
			case NAVY -> new String[] {"wacht", "bucht", "fels", "bastion"};
			case ISLAND -> new String[] {"insel", "riff", "eiland", "klippe"};
			// strongholds have names of their own, see STRONGHOLDS
			case STRONGHOLD -> new String[] {"feste"};
		};
		String b = second[(int) (WorldLayout.unit(seed, 6, 6, 79) * second.length)];
		if (b.equalsIgnoreCase(place)) {
			b = second[0];
		}
		return place + b;
	}
}
