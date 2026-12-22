package de.militarymod.world;

import static de.militarymod.world.Blox.G;
import static de.militarymod.world.Blox.concrete;
import static de.militarymod.world.Blox.of;

import java.util.SplittableRandom;
import net.minecraft.core.Direction;
import net.minecraft.world.item.DyeColor;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.CropBlock;
import net.minecraft.world.level.block.FarmlandBlock;
import net.minecraft.world.level.block.state.BlockState;

/** The land between the cities: a patchwork of fields, farmsteads and rest stops by the highway. */
final class CountryBuilder {
	private CountryBuilder() {}

	private static final int PARCEL_X = 40;
	private static final int PARCEL_Z = 32;

	static void build(Canvas canvas, WorldLayout layout) {
		fields(canvas, layout);
		restStops(canvas, layout);
	}

	private static void fields(Canvas canvas, WorldLayout layout) {
		for (int a = Math.floorDiv(canvas.minX, PARCEL_X); a <= Math.floorDiv(canvas.maxX, PARCEL_X); a++) {
			for (int b = Math.floorDiv(canvas.minZ, PARCEL_Z); b <= Math.floorDiv(canvas.maxZ, PARCEL_Z); b++) {
				long hash = WorldLayout.mix(layout.seed(), a, b, 61);
				int roll = (int) Math.floorMod(hash, 100L);
				int x0 = a * PARCEL_X + 1;
				int z0 = b * PARCEL_Z + 1;
				int x1 = x0 + PARCEL_X - 3;
				int z1 = z0 + PARCEL_Z - 3;
				WorldLayout.Land land = layout.countryside((x0 + x1) / 2, (z0 + z1) / 2);
				int share = land == WorldLayout.Land.PLAINS ? 42 : land == WorldLayout.Land.MEADOW ? 16 : 0;
				if (roll >= share) {
					continue;
				}
				if (layout.water(x0, z0) || layout.water(x1, z0) || layout.water(x0, z1) || layout.water(x1, z1)
					|| layout.beach(x0, z0) || layout.beach(x1, z1) || !layout.free(x0, z0, x1, z1, 6)) {
					continue;
				}
				if (roll < 4) {
					farmstead(canvas, x0, z0, hash);
				} else {
					field(canvas, x0, z0, x1, z1, (int) Math.floorMod(hash >>> 16, 5L), hash);
				}
			}
		}
	}

	private static void field(Canvas canvas, int x0, int z0, int x1, int z1, int crop, long hash) {
		Block plant = crop == 0 || crop == 1 ? Blocks.WHEAT : crop == 2 ? Blocks.CARROTS : crop == 3 ? Blocks.POTATOES : Blocks.BEETROOTS;
		BlockState soil = of(Blocks.FARMLAND).setValue(FarmlandBlock.MOISTURE, 7);
		for (int x = Math.max(x0, canvas.minX); x <= Math.min(x1, canvas.maxX); x++) {
			for (int z = Math.max(z0, canvas.minZ); z <= Math.min(z1, canvas.maxZ); z++) {
				canvas.fill(x, G, z, x, G + 6, z, Blox.AIR);
				boolean path = x == x0 || x == x1 || z == z0 || z == z1;
				if (path) {
					canvas.set(x, G - 1, z, of(Blocks.DIRT_PATH));
				} else if (Math.floorMod(z - z0, 9) == 5) {
					canvas.set(x, G - 1, z, of(Blocks.WATER));
				} else {
					canvas.set(x, G - 1, z, soil);
					CropBlock block = (CropBlock) plant;
					int ripe = block.getMaxAge();
					long mixed = WorldLayout.mix(hash, x, z, 62);
					int age = Math.floorMod(mixed, 4L) == 0 ? (int) Math.floorMod(mixed >>> 8, (long) ripe + 1) : ripe;
					canvas.set(x, G, z, block.getStateForAge(age));
				}
			}
		}
		if ((hash & 4096) != 0) {
			// bales by the corner
			canvas.fill(x1 - 2, G, z1 - 1, x1 - 1, G, z1, of(Blocks.HAY_BLOCK));
			canvas.set(x1 - 2, G + 1, z1 - 1, of(Blocks.HAY_BLOCK));
		}
	}

	private static void farmstead(Canvas canvas, int x0, int z0, long hash) {
		for (int x = Math.max(x0, canvas.minX); x <= Math.min(x0 + PARCEL_X - 3, canvas.maxX); x++) {
			for (int z = Math.max(z0, canvas.minZ); z <= Math.min(z0 + PARCEL_Z - 3, canvas.maxZ); z++) {
				canvas.fill(x, G, z, x, G + 12, z, Blox.AIR);
				canvas.set(x, G - 1, z, of(Math.floorMod(x * 7 + z * 11 + x * z, 9) == 0 ? Blocks.COARSE_DIRT : Blocks.GRASS_BLOCK));
			}
		}
		SplittableRandom random = new SplittableRandom(hash);
		Frame home = new Frame(canvas, x0 + 2, z0 + 3, x0 + 17, z0 + 18, Direction.NORTH);
		Buildings.house(home, random, (hash & 8192) != 0, true);
		barn(new Frame(canvas, x0 + 22, z0 + 5, x0 + 34, z0 + 20, Direction.NORTH), random.nextLong());
	}

	private static void barn(Frame f, long loot) {
		if (!f.visible()) {
			return;
		}
		BlockState wall = Blox.terracotta(DyeColor.RED);
		int x1 = f.w - 1;
		int z1 = f.d - 1;
		f.fill(0, G - 1, 0, x1, G - 1, z1, of(Blocks.COARSE_DIRT));
		f.walls(0, G, 0, x1, G + 4, z1, wall);
		for (int lx : new int[] {0, x1}) {
			for (int lz : new int[] {0, z1}) {
				f.fill(lx, G, lz, lx, G + 4, lz, concrete(DyeColor.WHITE));
			}
		}
		for (int k = 0; k <= x1 / 2; k++) {
			for (int lz = -1; lz <= z1 + 1; lz++) {
				if (k == x1 - k) {
					f.set(k, G + 5 + k, lz, of(Blocks.DARK_OAK_SLAB));
				} else {
					f.stair(k, G + 5 + k, lz, Blocks.DARK_OAK_STAIRS, Direction.EAST);
					f.stair(x1 - k, G + 5 + k, lz, Blocks.DARK_OAK_STAIRS, Direction.WEST);
				}
			}
			for (int lx = k + 1; lx < x1 - k; lx++) {
				f.set(lx, G + 5 + k, 0, wall);
				f.set(lx, G + 5 + k, z1, wall);
			}
		}
		f.fill(x1 / 2 - 1, G, 0, x1 / 2 + 1, G + 3, 0, Blox.AIR);
		f.fill(1, G, z1 - 3, 3, G + 2, z1 - 1, of(Blocks.HAY_BLOCK));
		f.fill(x1 - 3, G, z1 - 2, x1 - 1, G, z1 - 1, of(Blocks.HAY_BLOCK));
		f.chest(x1 - 1, G, 2, Direction.WEST, Blox.WAREHOUSE, loot);
		f.set(x1 / 2, G + 5, z1 / 2, of(Blocks.LANTERN));
		f.set(x1 / 2, G + 4, z1 / 2, of(Blocks.SPRUCE_FENCE));
	}

	/** Where highways meet far from any town there is a petrol station. */
	private static void restStops(Canvas canvas, WorldLayout layout) {
		int ci = WorldLayout.cellOf(canvas.minX);
		int cj = WorldLayout.cellOf(canvas.minZ);
		WorldLayout.Cell cell = layout.cell(ci, cj);
		if (cell.kind() != WorldLayout.Kind.COUNTRY) {
			return;
		}
		int x0 = cell.nodeX() + 9;
		int z0 = cell.nodeZ() + 9;
		if (!canvas.touches(x0 - 4, z0 - 4, x0 + 26, z0 + 26) || layout.water(x0, z0) || layout.water(x0 + 22, z0 + 22)) {
			return;
		}
		canvas.fill(x0, G, z0, x0 + 22, G + 8, z0 + 22, Blox.AIR);
		Landmarks.gasStation(new Frame(canvas, x0, z0, x0 + 22, z0 + 22, Direction.NORTH), new SplittableRandom(WorldLayout.mix(layout.seed(), ci, cj, 63)));
	}
}
