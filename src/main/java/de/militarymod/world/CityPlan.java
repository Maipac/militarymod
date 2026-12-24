package de.militarymod.world;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.SplittableRandom;
import java.util.concurrent.ConcurrentHashMap;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;

/**
 * What stands where in a city: the lots of all its blocks and, if the enemy holds it, the posts of its garrison. Computed once
 * per city from its seed; the chunks then build whatever of it falls into them.
 */
final class CityPlan {
	enum Use {
		PLAZA, SQUARE, TOWER, MIDRISE, TOWNHOUSE, HOUSE, PARK, PARKING, MARKET, GAS, POLICE, HOSPITAL, WAREHOUSE, CHURCH, TOWNHALL,
		WATERTOWER, TVTOWER, COURTYARD
	}

	/** A building or open space: its ground rectangle, the side its front faces, storeys, and whether one can go in. */
	record Lot(Use use, int x0, int z0, int x1, int z1, Direction front, int floors, boolean enterable, long seed) {}

	/** A soldier of the garrison: where it stands, its role (0 rifle, 1 gunner, 2 sniper, 3 medic) and how far it may walk. */
	record Guard(BlockPos pos, int role, int radius) {}

	/** The sentry guns of a checkpoint and the direction their sandbags face. */
	record Gun(BlockPos pos, Direction outwards) {}

	record Garrison(BlockPos post, List<Guard> guards, List<Gun> guns, List<BlockPos> tanks, List<BlockPos> sams) {}

	private static final Map<String, CityPlan> CACHE = new ConcurrentHashMap<>();

	final WorldLayout.City city;
	final List<Lot> lots = new ArrayList<>();
	final Garrison garrison;

	private CityPlan(WorldLayout.City city) {
		this.city = city;
		int reach = city.half / city.period + 1;
		for (int bi = -reach; bi < reach; bi++) {
			for (int bj = -reach; bj < reach; bj++) {
				if (city.block(bi, bj)) {
					planBlock(bi, bj, new SplittableRandom(WorldLayout.mix(city.seed, bi, bj, 51)));
				}
			}
		}
		this.garrison = city.occupied ? planGarrison() : null;
	}

	static CityPlan of(WorldLayout.City city) {
		return CACHE.computeIfAbsent(city.seed + "/" + city.x + "/" + city.z, k -> new CityPlan(city));
	}

	static void clear() {
		CACHE.clear();
	}

	/** x0, z0, x1, z1 of the ground inside the sidewalks of a block. */
	static int[] inner(WorldLayout.City city, int bi, int bj) {
		int p = city.period;
		return new int[] {
			city.x + bi * p + city.streetHalf(bi) + 1, city.z + bj * p + city.streetHalf(bj) + 1,
			city.x + (bi + 1) * p - city.streetHalf(bi + 1) - 1, city.z + (bj + 1) * p - city.streetHalf(bj + 1) - 1};
	}

	/** The side of a block that looks towards the city centre. */
	private static Direction inwards(int bi, int bj) {
		double u = bi + 0.5;
		double v = bj + 0.5;
		if (Math.abs(u) > Math.abs(v)) {
			return u > 0 ? Direction.WEST : Direction.EAST;
		}
		return v > 0 ? Direction.NORTH : Direction.SOUTH;
	}

	private void add(Use use, int[] r, int inset, Direction front, int floors, boolean enterable, SplittableRandom random) {
		lots.add(new Lot(use, r[0] + inset, r[1] + inset, r[2] - inset, r[3] - inset, front, floors, enterable, random.nextLong()));
	}

	private static boolean enter(SplittableRandom random) {
		return random.nextInt(100) < 28;
	}

	private void planBlock(int bi, int bj, SplittableRandom random) {
		int[] r = inner(city, bi, bj);
		boolean american = city.style == WorldLayout.Style.AMERICAN;
		Direction front = inwards(bi, bj);
		WorldLayout.Kind kind = city.kind;
		boolean town = kind == WorldLayout.Kind.TOWN;
		boolean metro = kind == WorldLayout.Kind.METROPOLIS;
		double zone = city.zone(bi, bj);

		// the fixed places every city has
		if (bi == 0 && bj == 0) {
			add(american ? Use.PLAZA : Use.SQUARE, r, 0, front, 0, false, random);
			return;
		}
		if (bi == -1 && bj == -1 && american) {
			add(Use.TOWNHALL, r, 0, Direction.SOUTH, 3, true, random);
			return;
		}
		if (!american && bi == -1 && bj == 0) {
			add(Use.CHURCH, r, 0, Direction.EAST, 1, true, random);
			return;
		}
		if (!american && bi == 0 && bj == -1) {
			add(Use.TOWNHALL, r, 0, Direction.SOUTH, 3, true, random);
			return;
		}
		if (american && town && bi == -1 && bj == 0) {
			add(Use.CHURCH, r, 0, Direction.EAST, 1, true, random);
			return;
		}
		if (american && town && bi == 1 && bj == 0) {
			add(Use.GAS, r, 0, Direction.SOUTH, 1, true, random);
			return;
		}
		if (american && town && bi == -2 && bj == -1) {
			add(Use.WATERTOWER, r, 0, front, 0, false, random);
			return;
		}
		if (bi == 1 && bj == -1) {
			add(Use.POLICE, r, 1, front, 2, true, random);
			return;
		}
		if (!town && bi == -2 && bj == 1) {
			add(Use.HOSPITAL, r, 1, front, 4, true, random);
			return;
		}
		if (metro && !american && bi == 2 && bj == -2) {
			add(Use.TVTOWER, r, 0, Direction.NORTH, 0, true, random);
			return;
		}

		int roll = random.nextInt(100);
		if (american) {
			americanBlock(r, front, zone, roll, random);
		} else {
			europeanBlock(bi, bj, r, front, zone, roll, random);
		}
	}

	private void americanBlock(int[] r, Direction front, double zone, int roll, SplittableRandom random) {
		switch (city.kind) {
			case METROPOLIS -> {
				if (zone < 0.45) {
					int floors = 14 + random.nextInt(8) + (int) ((0.45 - zone) * 16);
					if (roll < 66) {
						add(Use.TOWER, r, 3, front, floors, enter(random), random);
					} else if (roll < 76) {
						for (int[] half : halves(r, random.nextBoolean())) {
							add(Use.TOWER, half, 1, front, floors - 4, false, random);
						}
					} else if (roll < 90) {
						add(Use.MIDRISE, r, 2, front, 8 + random.nextInt(3), enter(random), random);
					} else {
						add(Use.PARK, r, 0, front, 0, false, random);
					}
				} else if (zone < 0.72) {
					if (roll < 42) {
						for (int[] half : halves(r, random.nextBoolean())) {
							add(Use.MIDRISE, half, 1, front, 4 + random.nextInt(5), enter(random), random);
						}
					} else if (roll < 56) {
						add(Use.TOWER, r, 4, front, 8 + random.nextInt(6), enter(random), random);
					} else if (roll < 64) {
						add(Use.PARK, r, 0, front, 0, false, random);
					} else if (roll < 72) {
						add(Use.MARKET, r, 1, front, 1, true, random);
					} else if (roll < 80) {
						add(Use.PARKING, r, 1, front, 0, false, random);
					} else {
						houses(r, random);
					}
				} else {
					outskirts(r, front, roll, random);
				}
			}
			case CITY -> {
				if (zone < 0.4) {
					if (roll < 50) {
						add(Use.TOWER, r, 3, front, 8 + random.nextInt(8), enter(random), random);
					} else {
						add(Use.MIDRISE, r, 2, front, 5 + random.nextInt(3), enter(random), random);
					}
				} else if (zone < 0.68) {
					if (roll < 45) {
						for (int[] half : halves(r, random.nextBoolean())) {
							add(Use.MIDRISE, half, 1, front, 3 + random.nextInt(3), enter(random), random);
						}
					} else if (roll < 55) {
						add(Use.MARKET, r, 1, front, 1, true, random);
					} else if (roll < 65) {
						add(Use.PARK, r, 0, front, 0, false, random);
					} else if (roll < 72) {
						add(Use.PARKING, r, 1, front, 0, false, random);
					} else {
						houses(r, random);
					}
				} else {
					outskirts(r, front, roll, random);
				}
			}
			default -> {
				if (zone < 0.55 && roll < 55) {
					for (int[] half : halves(r, random.nextBoolean())) {
						add(Use.MIDRISE, half, 1, front, 2, enter(random), random);
					}
				} else if (zone < 0.55 && roll < 68) {
					add(Use.MARKET, r, 1, front, 1, true, random);
				} else if (roll < 88) {
					houses(r, random);
				} else if (roll < 94) {
					add(Use.PARK, r, 0, front, 0, false, random);
				} else {
					add(Use.WAREHOUSE, r, 1, front, 1, true, random);
				}
			}
		}
	}

	private void outskirts(int[] r, Direction front, int roll, SplittableRandom random) {
		if (roll < 78) {
			houses(r, random);
		} else if (roll < 84) {
			add(Use.GAS, r, 0, front, 1, true, random);
		} else if (roll < 93) {
			add(Use.WAREHOUSE, r, 1, front, 1, true, random);
		} else {
			add(Use.PARK, r, 0, front, 0, false, random);
		}
	}

	private void europeanBlock(int bi, int bj, int[] r, Direction front, double zone, int roll, SplittableRandom random) {
		boolean metro = city.kind == WorldLayout.Kind.METROPOLIS;
		if (metro && bi >= 1 && bj >= 1 && zone < 0.65 && roll < 60) {
			// the business quarter
			add(Use.TOWER, r, 3, front, 10 + random.nextInt(9), enter(random), random);
			return;
		}
		if (zone < (metro ? 0.45 : 0.55)) {
			if (roll < 88) {
				ring(r, metro ? 4 : city.kind == WorldLayout.Kind.CITY ? 3 : 2, random);
			} else {
				add(Use.PARK, r, 0, front, 0, false, random);
			}
		} else if (zone < 0.72) {
			if (roll < 55) {
				ring(r, metro ? 3 : 2, random);
			} else if (roll < 68 && city.kind != WorldLayout.Kind.TOWN) {
				add(Use.MIDRISE, r, 2, front, 4 + random.nextInt(3), enter(random), random);
			} else if (roll < 76) {
				add(Use.PARK, r, 0, front, 0, false, random);
			} else if (roll < 82) {
				add(Use.MARKET, r, 1, front, 1, true, random);
			} else {
				houses(r, random);
			}
		} else {
			if (roll < 70) {
				houses(r, random);
			} else if (roll < 80 && metro) {
				for (int[] half : halves(r, random.nextBoolean())) {
					add(Use.MIDRISE, half, 2, front, 6 + random.nextInt(4), false, random);
				}
			} else if (roll < 90) {
				add(Use.WAREHOUSE, r, 1, front, 1, true, random);
			} else {
				add(Use.PARK, r, 0, front, 0, false, random);
			}
		}
	}

	private static List<int[]> halves(int[] r, boolean sideBySide) {
		if (sideBySide) {
			int mid = (r[0] + r[2]) / 2;
			return List.of(new int[] {r[0], r[1], mid - 1, r[3]}, new int[] {mid + 1, r[1], r[2], r[3]});
		}
		int mid = (r[1] + r[3]) / 2;
		return List.of(new int[] {r[0], r[1], r[2], mid - 1}, new int[] {r[0], mid + 1, r[2], r[3]});
	}

	/** Four homes, two facing north and two facing south. */
	private void houses(int[] r, SplittableRandom random) {
		int mx = (r[0] + r[2]) / 2;
		int mz = (r[1] + r[3]) / 2;
		int[][] quarters = {{r[0], r[1], mx, mz}, {mx + 1, r[1], r[2], mz}, {r[0], mz + 1, mx, r[3]}, {mx + 1, mz + 1, r[2], r[3]}};
		for (int n = 0; n < 4; n++) {
			add(Use.HOUSE, quarters[n], 0, n < 2 ? Direction.NORTH : Direction.SOUTH, 1, enter(random), random);
		}
	}

	/** Town houses all around a block, with a yard in the middle. */
	private void ring(int[] r, int floors, SplittableRandom random) {
		int depth = r[2] - r[0] >= 24 ? 9 : 8;
		row(r[0], r[2], true, r[1], r[1] + depth - 1, Direction.NORTH, floors, random);
		row(r[0], r[2], true, r[3] - depth + 1, r[3], Direction.SOUTH, floors, random);
		row(r[1] + depth, r[3] - depth, false, r[0], r[0] + depth - 1, Direction.WEST, floors, random);
		row(r[1] + depth, r[3] - depth, false, r[2] - depth + 1, r[2], Direction.EAST, floors, random);
		lots.add(new Lot(Use.COURTYARD, r[0] + depth, r[1] + depth, r[2] - depth, r[3] - depth, Direction.NORTH, 0, false, random.nextLong()));
	}

	/** A row of narrow houses from {@code from} to {@code to} (along x or z), occupying a0..a1 across. */
	private void row(int from, int to, boolean alongX, int a0, int a1, Direction front, int floors, SplittableRandom random) {
		int at = from;
		while (to - at + 1 >= 5) {
			int width = 5 + random.nextInt(3);
			if (to - at + 1 - width < 5) {
				width = to - at + 1;
			}
			int[] r = alongX ? new int[] {at, a0, at + width - 1, a1} : new int[] {a0, at, a1, at + width - 1};
			add(Use.TOWNHOUSE, r, 0, front, floors + random.nextInt(2), enter(random), random);
			at += width;
		}
	}

	// ------------------------------------------------------------------ the enemy

	/** Where the command post of an occupied city stands, without planning the whole city. */
	static BlockPos garrisonPost(WorldLayout.City city) {
		return new BlockPos(city.x + city.period / 2, WorldLayout.SURFACE_Y + 1, city.z + city.period / 2);
	}

	private Garrison planGarrison() {
		SplittableRandom random = new SplittableRandom(city.seed ^ 0x5EEDL);
		int p = city.period;
		int g = WorldLayout.SURFACE_Y + 1;
		BlockPos post = garrisonPost(city);
		int cx = post.getX();
		int cz = post.getZ();
		List<Guard> guards = new ArrayList<>();
		List<Gun> guns = new ArrayList<>();
		List<BlockPos> tanks = new ArrayList<>();
		List<BlockPos> sams = new ArrayList<>();
		boolean metro = city.kind == WorldLayout.Kind.METROPOLIS;
		boolean town = city.kind == WorldLayout.Kind.TOWN;

		guards.add(new Guard(post.offset(3, 0, 3), 0, 8));
		guards.add(new Guard(post.offset(-3, 0, 3), 0, 8));
		guards.add(new Guard(post.offset(0, 0, -5), 1, 8));
		guards.add(new Guard(post.offset(2, 0, -3), 3, 8));
		tanks.add(post.offset(-9, 0, 0));
		if (metro) {
			tanks.add(post.offset(9, 0, 0));
		}
		if (!town) {
			sams.add(post.offset(-9, 0, -9));
		}
		if (metro) {
			sams.add(post.offset(9, 0, -9));
		}
		// a checkpoint where each avenue enters the city
		for (Direction direction : Direction.Plane.HORIZONTAL) {
			Direction side = direction.getClockWise();
			int distance = 0;
			for (int k = city.half / p + 1; k >= 1; k--) {
				int bi = direction.getStepX() > 0 ? k - 1 : direction.getStepX() < 0 ? -k : 0;
				int bj = direction.getStepZ() > 0 ? k - 1 : direction.getStepZ() < 0 ? -k : 0;
				if (city.block(bi, bj)) {
					distance = k * p - 8;
					break;
				}
			}
			if (distance == 0) {
				continue;
			}
			BlockPos gate = new BlockPos(city.x, g, city.z).relative(direction, distance);
			guns.add(new Gun(gate.relative(side, 4), direction));
			guards.add(new Guard(gate.relative(side, -4).relative(direction, -2), 1, 10));
			guards.add(new Guard(gate.relative(side, 6).relative(direction, -3), 0, 10));
			guards.add(new Guard(gate.relative(side, -6).relative(direction, -4), 0, 10));
		}
		// patrols at the crossings
		int patrols = metro ? 14 : town ? 3 : 8;
		int reach = Math.max(1, city.half / p - 1);
		for (int tries = 0; tries < 60 && patrols > 0; tries++) {
			int k = random.nextInt(reach * 2 + 1) - reach;
			int l = random.nextInt(reach * 2 + 1) - reach;
			if (k == 0 && l == 0 || !city.block(k, l)) {
				continue;
			}
			guards.add(new Guard(new BlockPos(city.x + k * p + 2, g, city.z + l * p + 2), patrols % 5 == 0 ? 1 : 0, 14));
			patrols--;
		}
		// snipers on flat roofs
		int snipers = metro ? 5 : town ? 1 : 3;
		for (Lot lot : lots) {
			if (snipers > 0 && lot.use() == Use.MIDRISE && lot.floors() <= 6 && random.nextInt(2) == 0) {
				guards.add(new Guard(new BlockPos(lot.x0() + 2, g + lot.floors() * Buildings.STOREY, lot.z0() + 2), 2, 4));
				snipers--;
			}
		}
		return new Garrison(post, guards, guns, tanks, sams);
	}
}
