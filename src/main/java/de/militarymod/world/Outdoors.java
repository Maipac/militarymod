package de.militarymod.world;

import static de.militarymod.world.Blox.G;
import static de.militarymod.world.Blox.concrete;
import static de.militarymod.world.Blox.of;

import java.util.SplittableRandom;
import net.minecraft.core.Direction;
import net.minecraft.world.item.DyeColor;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;

/** Everything in a city that is not a house: cars, lamps, trees, parks, squares and parking lots. */
final class Outdoors {
	private Outdoors() {}

	private static final DyeColor[] PAINT = {DyeColor.RED, DyeColor.BLUE, DyeColor.WHITE, DyeColor.BLACK, DyeColor.GRAY, DyeColor.YELLOW,
		DyeColor.LIGHT_BLUE, DyeColor.GREEN};

	/** A parked car, two blocks wide and four long, its nose towards {@code heading}; (x, z) is its north west corner. */
	static void car(Canvas canvas, int x, int z, Direction heading, SplittableRandom random) {
		boolean alongZ = heading.getAxis() == Direction.Axis.Z;
		Frame f = alongZ ? new Frame(canvas, x, z, x + 1, z + 3, heading) : new Frame(canvas, x, z, x + 3, z + 1, heading);
		DyeColor paint = PAINT[random.nextInt(PAINT.length)];
		if (!f.visible()) {
			return;
		}
		for (int lx = 0; lx < 2; lx++) {
			f.set(lx, G, 0, concrete(DyeColor.BLACK));
			f.set(lx, G, 3, concrete(DyeColor.BLACK));
			f.set(lx, G, 1, concrete(paint));
			f.set(lx, G, 2, concrete(paint));
			f.set(lx, G + 1, 0, of(Blocks.CONCRETE_SLAB.pick(paint)));
			f.set(lx, G + 1, 1, Blox.glass(DyeColor.GRAY));
			f.set(lx, G + 1, 2, concrete(paint));
			f.set(lx, G + 1, 3, of(Blocks.CONCRETE_SLAB.pick(paint)));
		}
	}

	/** A street lamp on the sidewalk. */
	static void lamp(Canvas canvas, int x, int z, boolean oldFashioned) {
		if (!canvas.inside(x, z)) {
			return;
		}
		Block post = oldFashioned ? Blocks.STONE_BRICK_WALL : Blocks.ANDESITE_WALL;
		canvas.fill(x, G, z, x, G + 2, z, of(post));
		canvas.set(x, G + 3, z, oldFashioned ? of(Blocks.LANTERN) : of(Blocks.SEA_LANTERN));
	}

	/** A small planted tree with leaves that do not decay. */
	static void tree(Canvas canvas, int x, int z, SplittableRandom random) {
		int height = 4 + random.nextInt(3);
		boolean birch = random.nextInt(4) == 0;
		Block log = birch ? Blocks.BIRCH_LOG : Blocks.OAK_LOG;
		Block leaves = birch ? Blocks.BIRCH_LEAVES : Blocks.OAK_LEAVES;
		if (!canvas.touches(x - 2, z - 2, x + 2, z + 2)) {
			return;
		}
		for (int dy = height - 2; dy <= height + 1; dy++) {
			int radius = dy >= height ? 1 : 2;
			for (int dx = -radius; dx <= radius; dx++) {
				for (int dz = -radius; dz <= radius; dz++) {
					if (Math.abs(dx) == radius && Math.abs(dz) == radius && (dy == height + 1 || radius == 2)) {
						continue;
					}
					canvas.set(x + dx, G + dy, z + dz, Blox.leaves(leaves));
				}
			}
		}
		canvas.fill(x, G, z, x, G + height - 1, z, of(log));
		canvas.set(x, G - 1, z, of(Blocks.DIRT));
	}

	private static void bench(Frame f, int lx, int lz, Direction back) {
		f.stair(lx, G, lz, Blocks.SPRUCE_STAIRS, back);
		boolean alongX = back.getAxis() == Direction.Axis.Z;
		f.stair(lx + (alongX ? 1 : 0), G, lz + (alongX ? 0 : 1), Blocks.SPRUCE_STAIRS, back);
	}

	/** A round basin with a column of water in the middle. */
	private static void fountain(Frame f, int cx, int cz, int radius) {
		for (int dx = -radius; dx <= radius; dx++) {
			for (int dz = -radius; dz <= radius; dz++) {
				int ring = Math.max(Math.abs(dx), Math.abs(dz));
				if (Math.abs(dx) == radius && Math.abs(dz) == radius) {
					continue;
				}
				f.set(cx + dx, G - 1, cz + dz, of(Blocks.STONE_BRICKS));
				if (ring == radius) {
					f.set(cx + dx, G, cz + dz, of(Blocks.STONE_BRICK_SLAB));
				} else {
					f.set(cx + dx, G, cz + dz, of(Blocks.WATER));
				}
			}
		}
		f.fill(cx, G, cz, cx, G + 2, cz, of(Blocks.STONE_BRICK_WALL));
		f.set(cx, G + 3, cz, of(Blocks.SEA_LANTERN));
	}

	static void park(Frame f, SplittableRandom random) {
		if (!f.visible()) {
			return;
		}
		int mx = f.w / 2;
		int mz = f.d / 2;
		f.fill(mx - 1, G - 1, 0, mx + 1, G - 1, f.d - 1, of(Blocks.GRAVEL));
		f.fill(0, G - 1, mz - 1, f.w - 1, G - 1, mz + 1, of(Blocks.GRAVEL));
		int radius = Math.min(4, Math.min(f.w, f.d) / 4);
		fountain(f, mx, mz, radius);
		for (int tx = 3; tx < f.w - 2; tx += 6) {
			for (int tz = 3; tz < f.d - 2; tz += 6) {
				int jx = tx + random.nextInt(3) - 1;
				int jz = tz + random.nextInt(3) - 1;
				boolean path = Math.abs(jx - mx) <= 3 || Math.abs(jz - mz) <= 3;
				int what = random.nextInt(5);
				if (!path && what < 3) {
					tree(f.canvas, f.wx(jx, jz), f.wz(jx, jz), random);
				} else if (!path) {
					f.set(jx, G, jz, of(what == 3 ? Blocks.POPPY : Blocks.DANDELION));
					f.set(jx + 1, G, jz, of(Blocks.SHORT_GRASS));
				}
			}
		}
		bench(f, mx - radius - 3, mz - 2, Direction.NORTH);
		bench(f, mx + radius + 2, mz + 2, Direction.SOUTH);
	}

	/** The modern city square: light paving, a fountain, planters with trees, benches, flag poles. */
	static void plaza(Frame f, SplittableRandom random) {
		if (!f.visible()) {
			return;
		}
		for (int lx = 0; lx < f.w; lx++) {
			for (int lz = 0; lz < f.d; lz++) {
				boolean band = lx % 6 == 0 || lz % 6 == 0;
				f.set(lx, G - 1, lz, of(band ? Blocks.POLISHED_ANDESITE : Blocks.SMOOTH_STONE));
			}
		}
		// the fountain stands at the back, so that the middle stays free for whoever arrives
		fountain(f, f.w / 2, f.d - 8, 4);
		for (int lx = 4; lx < f.w - 3; lx += 8) {
			for (int lz : new int[] {3, f.d - 3}) {
				if (Math.abs(lx - f.w / 2) < 5) {
					continue;
				}
				tree(f.canvas, f.wx(lx, lz), f.wz(lx, lz), random);
			}
		}
		bench(f, 3, f.d / 2, Direction.WEST);
		bench(f, f.w - 4, f.d / 2, Direction.EAST);
		for (int lx : new int[] {2, f.w - 3}) {
			lamp(f.canvas, f.wx(lx, 2), f.wz(lx, 2), false);
			lamp(f.canvas, f.wx(lx, f.d - 8), f.wz(lx, f.d - 8), false);
		}
	}

	/** The old market square: cobbles, a well and market stalls with striped awnings. */
	static void square(Frame f, SplittableRandom random) {
		if (!f.visible()) {
			return;
		}
		for (int lx = 0; lx < f.w; lx++) {
			for (int lz = 0; lz < f.d; lz++) {
				int mixed = Math.floorMod(lx * 31 + lz * 17 + (lx * lz), 7);
				f.set(lx, G - 1, lz, of(mixed == 0 ? Blocks.ANDESITE : mixed == 1 ? Blocks.STONE_BRICKS : Blocks.COBBLESTONE));
			}
		}
		fountain(f, f.w / 2, f.d - 8, 3);
		DyeColor[] awnings = {DyeColor.RED, DyeColor.BLUE, DyeColor.GREEN, DyeColor.YELLOW};
		for (int n = 0; n < 4; n++) {
			// stalls along the edges; the middle of the square stays open
			int sx = n % 2 == 0 ? 3 : f.w - 8;
			int sz = n < 2 ? 2 : f.d - 5;
			DyeColor color = awnings[random.nextInt(awnings.length)];
			for (int lx : new int[] {0, 4}) {
				for (int lz : new int[] {0, 2}) {
					f.fill(sx + lx, G, sz + lz, sx + lx, G + 2, sz + lz, of(Blocks.SPRUCE_FENCE));
				}
			}
			for (int lx = 0; lx <= 4; lx++) {
				f.fill(sx + lx, G + 3, sz, sx + lx, G + 3, sz + 2, Blox.wool(lx % 2 == 0 ? color : DyeColor.WHITE));
			}
			f.loot(sx + 1, G, sz + 1, of(Blocks.BARREL), Blox.SHOP, random.nextLong());
			f.set(sx + 2, G, sz + 1, of(random.nextBoolean() ? Blocks.MELON : Blocks.PUMPKIN));
			f.set(sx + 3, G, sz + 1, of(Blocks.HAY_BLOCK));
		}
		for (int lx : new int[] {2, f.w - 3}) {
			lamp(f.canvas, f.wx(lx, 2), f.wz(lx, 2), true);
			lamp(f.canvas, f.wx(lx, f.d - 3), f.wz(lx, f.d - 3), true);
		}
	}

	static void parkingLot(Frame f, SplittableRandom random) {
		if (!f.visible()) {
			return;
		}
		f.fill(0, G - 1, 0, f.w - 1, G - 1, f.d - 1, concrete(DyeColor.GRAY));
		for (int row = 1; row + 4 < f.d; row += 8) {
			for (int lx = 1; lx + 3 < f.w; lx += 4) {
				f.fill(lx - 1, G - 1, row, lx - 1, G - 1, row + 3, concrete(DyeColor.WHITE));
				int roll = random.nextInt(10);
				long carSeed = random.nextLong();
				if (roll < 5) {
					int ax = f.wx(lx, row);
					int az = f.wz(lx, row);
					int bx = f.wx(lx + 1, row + 3);
					int bz = f.wz(lx + 1, row + 3);
					Direction heading = f.world(roll % 2 == 0 ? Direction.NORTH : Direction.SOUTH);
					car(f.canvas, Math.min(ax, bx), Math.min(az, bz), heading, new SplittableRandom(carSeed));
				}
			}
		}
		lamp(f.canvas, f.wx(0, 0), f.wz(0, 0), false);
		lamp(f.canvas, f.wx(f.w - 1, f.d - 1), f.wz(f.w - 1, f.d - 1), false);
	}
}
