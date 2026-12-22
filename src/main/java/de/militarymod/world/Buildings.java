package de.militarymod.world;

import static de.militarymod.world.Blox.G;
import static de.militarymod.world.Blox.concrete;
import static de.militarymod.world.Blox.of;
import static de.militarymod.world.Blox.terracotta;

import java.util.SplittableRandom;
import net.minecraft.core.Direction;
import net.minecraft.world.item.DyeColor;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;

/**
 * Towers, office and apartment blocks, narrow town houses and detached homes. Every building draws its choices from its own
 * random numbers before it looks at the chunk, so that the chunks it spans agree on it. Only some buildings can be entered:
 * they have stairs or ladders, furniture and chests; the others are facades with floors behind the windows.
 */
final class Buildings {
	private Buildings() {}

	/** Height of one storey, ceiling included. */
	static final int STOREY = 4;

	// ------------------------------------------------------------------ helpers

	/** One wall of a storey, position by position; {@code alongX} says whether it runs along local x. */
	private interface Facade {
		BlockState at(int p, int length, int y, boolean alongX);
	}

	private static void storey(Frame f, int x0, int z0, int x1, int z1, int base, int rows, Facade facade) {
		for (int y = 0; y < rows; y++) {
			for (int x = x0; x <= x1; x++) {
				f.set(x, base + y, z0, facade.at(x - x0, x1 - x0 + 1, y, true));
				f.set(x, base + y, z1, facade.at(x - x0, x1 - x0 + 1, y, true));
			}
			for (int z = z0 + 1; z < z1; z++) {
				f.set(x0, base + y, z, facade.at(z - z0, z1 - z0 + 1, y, false));
				f.set(x1, base + y, z, facade.at(z - z0, z1 - z0 + 1, y, false));
			}
		}
	}

	/**
	 * A switchback stair from the ground floor to the top: two lanes beside each other, four steps per storey, with a
	 * landing at each end. Needs local x from {@code x} to {@code x + 5} and local z from {@code z} to {@code z + 1}.
	 */
	private static void stairwell(Frame f, int x, int z, int storeys, Block stair) {
		for (int n = 0; n < storeys - 1; n++) {
			int base = G + n * STOREY;
			boolean even = n % 2 == 0;
			int lane = even ? z + 1 : z;
			for (int step = 0; step < 4; step++) {
				int lx = even ? x + 1 + step : x + 4 - step;
				f.stair(lx, base + step, lane, stair, even ? Direction.EAST : Direction.WEST);
				if (step < 3) {
					// headroom: no ceiling above the lower steps
					f.set(lx, base + STOREY - 1, lane, Blox.AIR);
				}
			}
		}
	}

	private static void table(Frame f, int lx, int y, int lz, DyeColor cloth) {
		f.set(lx, y, lz, of(Blocks.OAK_FENCE));
		f.set(lx, y + 1, lz, Blox.carpet(cloth));
	}

	/** Entrance: a double door (or a shut iron one, for buildings nobody gets into) with a canopy. */
	private static void entrance(Frame f, int lx, boolean enterable, BlockState canopy) {
		Block door = enterable ? Blocks.DARK_OAK_DOOR : Blocks.IRON_DOOR;
		for (int x = lx; x <= lx + 1; x++) {
			f.set(x, G, 0, Blox.AIR);
			f.set(x, G + 1, 0, Blox.AIR);
			f.door(x, G, 0, Direction.NORTH, door);
		}
		f.fill(lx - 1, G + 3, -1, lx + 2, G + 3, -1, canopy);
	}

	// ------------------------------------------------------------------ towers

	private static final DyeColor[] GLASS_TINTS = {DyeColor.LIGHT_BLUE, DyeColor.CYAN, DyeColor.BLUE, DyeColor.LIGHT_GRAY};

	/** A skyscraper of {@code floors} storeys filling the frame. */
	static void tower(Frame f, SplittableRandom random, int floors, boolean enterable) {
		int style = random.nextInt(3);
		int tint = random.nextInt(GLASS_TINTS.length);
		boolean setback = floors >= 15 && Math.min(f.w, f.d) >= 17 && random.nextInt(3) != 0;
		boolean helipad = random.nextInt(4) == 0;
		int antenna = random.nextInt(3) == 0 ? 0 : 4 + random.nextInt(9);
		long lights = random.nextLong();
		long loot = random.nextLong();
		if (!f.visible()) {
			return;
		}
		BlockState frame;
		BlockState glass;
		BlockState floorBlock = of(Blocks.SMOOTH_STONE);
		Facade facade;
		switch (style) {
			case 0 -> {
				frame = concrete(tint % 2 == 0 ? DyeColor.WHITE : DyeColor.LIGHT_GRAY);
				glass = Blox.glass(GLASS_TINTS[tint]);
				BlockState edge = frame;
				BlockState pane = glass;
				facade = (p, len, y, ax) -> p == 0 || p == len - 1 || p % 4 == 0 || y == 3 ? edge : pane;
			}
			case 1 -> {
				frame = of(tint % 3 == 0 ? Blocks.SMOOTH_SANDSTONE : tint % 3 == 1 ? Blocks.SMOOTH_QUARTZ : Blocks.STONE_BRICKS);
				glass = Blox.glass(DyeColor.GRAY);
				BlockState edge = frame;
				BlockState pane = glass;
				facade = (p, len, y, ax) -> p == 0 || p == len - 1 || p % 3 == 0 || y == 3 ? edge : pane;
			}
			default -> {
				frame = concrete(tint % 2 == 0 ? DyeColor.BLACK : DyeColor.GRAY);
				glass = Blox.glass(tint % 2 == 0 ? DyeColor.GRAY : DyeColor.BLACK);
				BlockState edge = frame;
				BlockState pane = glass;
				facade = (p, len, y, ax) -> p == 0 || p == len - 1 || y == 0 || y == 3 ? edge : pane;
			}
		}
		int shrinkFrom = setback ? floors * 2 / 3 : floors;
		f.fill(0, G - 1, 0, f.w - 1, G - 1, f.d - 1, of(Blocks.POLISHED_ANDESITE));
		for (int n = 0; n < floors; n++) {
			int inset = n >= shrinkFrom ? 2 : 0;
			int base = G + n * STOREY;
			storey(f, inset, inset, f.w - 1 - inset, f.d - 1 - inset, base, STOREY, facade);
			f.fill(inset + 1, base + 3, inset + 1, f.w - 2 - inset, base + 3, f.d - 2 - inset, floorBlock);
			if (enterable) {
				f.ceilingLights(inset + 1, inset + 1, f.w - 2 - inset, f.d - 2 - inset, base + 3);
			}
			// a few lit rooms: the tower glows at night
			SplittableRandom lamp = new SplittableRandom(lights ^ n * 0x9E3779B97F4A7C15L);
			for (int i = 0; i < 3; i++) {
				int lx = inset + 2 + lamp.nextInt(f.w - 4 - 2 * inset);
				int lz = inset + 2 + lamp.nextInt(f.d - 4 - 2 * inset);
				f.set(lx, base + 3, lz, of(Blocks.OCHRE_FROGLIGHT));
			}
			if (n == shrinkFrom) {
				// the terrace the narrower part stands on
				f.walls(0, base, 0, f.w - 1, base, f.d - 1, of(Blocks.SMOOTH_STONE_SLAB));
			}
		}
		int inset = setback ? 2 : 0;
		int roof = G + floors * STOREY;
		f.walls(inset, roof, inset, f.w - 1 - inset, roof, f.d - 1 - inset, frame);
		if (helipad && Math.min(f.w, f.d) - 2 * inset >= 13) {
			int cx = f.w / 2;
			int cz = f.d / 2;
			f.fill(cx - 4, roof - 1, cz - 4, cx + 4, roof - 1, cz + 4, concrete(DyeColor.GRAY));
			for (int i = -2; i <= 2; i++) {
				f.set(cx - 2, roof - 1, cz + i, concrete(DyeColor.YELLOW));
				f.set(cx + 2, roof - 1, cz + i, concrete(DyeColor.YELLOW));
			}
			f.fill(cx - 1, roof - 1, cz, cx + 1, roof - 1, cz, concrete(DyeColor.YELLOW));
		} else {
			// air conditioning and, sometimes, a mast
			f.fill(inset + 2, roof, inset + 2, inset + 4, roof, inset + 3, of(Blocks.IRON_BLOCK));
			f.fill(f.w - 5 - inset, roof, f.d - 4 - inset, f.w - 3 - inset, roof + 1, f.d - 3 - inset, concrete(DyeColor.LIGHT_GRAY));
			if (antenna > 0) {
				f.fill(f.w / 2, roof, f.d / 2, f.w / 2, roof + 1, f.d / 2, frame);
				f.fill(f.w / 2, roof + 2, f.d / 2, f.w / 2, roof + 1 + antenna, f.d / 2, of(Blocks.IRON_BARS));
				f.set(f.w / 2, roof + 2 + antenna, f.d / 2, of(Blocks.SHROOMLIGHT));
			}
		}
		entrance(f, f.w / 2 - 1, enterable, of(Blocks.SMOOTH_STONE_SLAB));
		if (enterable) {
			towerInside(f, floors, loot);
		}
	}

	private static void towerInside(Frame f, int floors, long seed) {
		// the stairwell sits inside the narrowest storey
		int sx = 3;
		int sz = f.d - 5;
		SplittableRandom random = new SplittableRandom(seed);
		for (int n = 0; n < floors; n++) {
			int base = G + n * STOREY;
			boolean chest = n == floors - 1 || random.nextInt(5) == 0;
			long chestSeed = random.nextLong();
			if (n == 0) {
				// reception
				f.fill(f.w / 2 - 2, base, 5, f.w / 2 + 2, base, 5, of(Blocks.SMOOTH_QUARTZ));
				f.stair(f.w / 2, base, 6, Blocks.SPRUCE_STAIRS, Direction.SOUTH);
				f.set(3, base, 3, of(Blocks.POTTED_AZALEA));
				f.set(f.w - 4, base, 3, of(Blocks.POTTED_AZALEA));
				// waiting benches and plants along the sides
				for (int lz = 7; lz + 4 < sz; lz += 6) {
					for (int k = 0; k < 3; k++) {
						f.stair(3, base, lz + k, Blocks.SPRUCE_STAIRS, Direction.WEST);
						f.stair(f.w - 4, base, lz + k, Blocks.SPRUCE_STAIRS, Direction.EAST);
					}
					f.set(3, base, lz + 4, of(Blocks.POTTED_FERN));
					f.set(f.w - 4, base, lz + 4, of(Blocks.POTTED_FERN));
				}
			} else {
				for (int lx = 4; lx + 3 < f.w - 3; lx += 4) {
					for (int lz = 4; lz < sz - 3; lz += 4) {
						table(f, lx, base, lz, DyeColor.BLACK);
						table(f, lx + 1, base, lz, DyeColor.BLACK);
						f.stair(lx, base, lz + 1, Blocks.OAK_STAIRS, Direction.SOUTH);
					}
				}
			}
			if (chest) {
				f.chest(f.w - 4, base, f.d - 4, Direction.NORTH, Blox.OFFICE, chestSeed);
			}
			f.set(f.w / 2, base + 2, f.d / 2, of(Blocks.LANTERN).setValue(net.minecraft.world.level.block.LanternBlock.HANGING, true));
		}
		stairwell(f, sx, sz, floors, Blocks.STONE_BRICK_STAIRS);
	}

	// ------------------------------------------------------------------ office and apartment blocks

	private static final DyeColor[] PLASTER = {DyeColor.ORANGE, DyeColor.BROWN, DyeColor.WHITE, DyeColor.LIGHT_GRAY, DyeColor.RED,
		DyeColor.YELLOW, DyeColor.CYAN};

	/** A block of flats or offices with a flat roof. */
	static void midrise(Frame f, SplittableRandom random, int floors, boolean enterable) {
		int material = random.nextInt(4);
		DyeColor color = PLASTER[random.nextInt(PLASTER.length)];
		boolean shops = random.nextInt(3) == 0;
		boolean tank = random.nextInt(4) == 0;
		long inside = random.nextLong();
		if (!f.visible()) {
			return;
		}
		BlockState wall = material == 0 ? of(Blocks.BRICKS) : material == 1 ? of(Blocks.STONE_BRICKS) : terracotta(color);
		BlockState trim = of(Blocks.SMOOTH_STONE);
		f.fill(0, G - 1, 0, f.w - 1, G - 1, f.d - 1, of(Blocks.SPRUCE_PLANKS));
		for (int n = 0; n < floors; n++) {
			int base = G + n * STOREY;
			boolean shopFront = n == 0 && shops;
			storey(f, 0, 0, f.w - 1, f.d - 1, base, STOREY, (p, len, y, alongX) -> {
				if (y == 3) {
					return trim;
				}
				if (p == 0 || p == len - 1) {
					return wall;
				}
				if (shopFront) {
					return p % 5 == 0 ? wall : Frame.pane(of(Blocks.GLASS_PANE), alongX);
				}
				boolean window = y >= 1 && (p % 4 == 2 || p % 4 == 3) && p < len - 2;
				return window ? Frame.pane(of(Blocks.GLASS_PANE), alongX) : wall;
			});
			f.fill(1, base + 3, 1, f.w - 2, base + 3, f.d - 2, of(Blocks.SPRUCE_PLANKS));
			if (enterable) {
				f.ceilingLights(1, 1, f.w - 2, f.d - 2, base + 3);
			}
		}
		int roof = G + floors * STOREY;
		f.fill(1, roof - 1, 1, f.w - 2, roof - 1, f.d - 2, concrete(DyeColor.GRAY));
		f.walls(0, roof, 0, f.w - 1, roof, f.d - 1, trim);
		f.fill(3, roof, 3, 5, roof, 4, of(Blocks.IRON_BLOCK));
		if (tank && f.w >= 14 && f.d >= 14) {
			// a water tank on stilts
			for (int lx : new int[] {f.w - 7, f.w - 4}) {
				for (int lz : new int[] {f.d - 7, f.d - 4}) {
					f.fill(lx, roof, lz, lx, roof + 1, lz, of(Blocks.SPRUCE_FENCE));
				}
			}
			f.fill(f.w - 7, roof + 2, f.d - 7, f.w - 4, roof + 4, f.d - 4, of(Blocks.SPRUCE_PLANKS));
			f.fill(f.w - 7, roof + 5, f.d - 7, f.w - 4, roof + 5, f.d - 4, of(Blocks.DARK_OAK_SLAB));
		}
		int door = f.w / 2 - 1;
		entrance(f, door, enterable, of(Blocks.STONE_BRICK_SLAB));
		if (enterable) {
			flats(f, floors, inside);
		}
	}

	private static void flats(Frame f, int floors, long seed) {
		SplittableRandom random = new SplittableRandom(seed);
		int sx = f.w / 2 - 3;
		int sz = f.d - 3;
		for (int n = 0; n < floors; n++) {
			int base = G + n * STOREY;
			DyeColor bed = DyeColor.values()[random.nextInt(16)];
			DyeColor rug = DyeColor.values()[random.nextInt(16)];
			long left = random.nextLong();
			long right = random.nextLong();
			// a flat on each side of the stairs: bed, table with chairs, kitchen, chest
			f.bed(1, base, 3, Direction.NORTH, bed);
			f.bed(f.w - 2, base, 3, Direction.NORTH, bed);
			f.chest(1, base, 5, Direction.EAST, Blox.HOME, left);
			f.chest(f.w - 2, base, 5, Direction.WEST, Blox.HOME, right);
			f.set(1, base, f.d - 2, of(Blocks.CRAFTING_TABLE));
			f.set(1, base, f.d - 3, of(Blocks.SMOKER).setValue(net.minecraft.world.level.block.SmokerBlock.FACING, f.world(Direction.EAST)));
			f.set(f.w - 2, base, f.d - 2, of(Blocks.FURNACE).setValue(net.minecraft.world.level.block.FurnaceBlock.FACING, f.world(Direction.WEST)));
			f.set(f.w - 2, base, f.d - 3, of(Blocks.CAULDRON));
			for (int lx : new int[] {4, f.w - 5}) {
				table(f, lx, base, f.d / 2, rug);
				f.stair(lx, base, f.d / 2 - 1, Blocks.OAK_STAIRS, Direction.NORTH);
				f.stair(lx, base, f.d / 2 + 1, Blocks.OAK_STAIRS, Direction.SOUTH);
				f.set(lx - 1, base, 2, Blox.carpet(rug));
				f.set(lx, base, 2, Blox.carpet(rug));
				f.lantern(lx, base + 2, f.d / 2, true);
			}
			// long blocks get a wall between bedrooms and living room, and a sofa corner behind the table
			if (f.d >= 20) {
				f.fill(1, base, 7, f.w - 2, base + 2, 7, of(Blocks.STRIPPED_PALE_OAK_WOOD));
				f.fill(f.w / 2 - 1, base, 7, f.w / 2, base + 1, 7, Blox.AIR);
				for (int lx : new int[] {1, f.w - 2}) {
					f.fill(lx, base, f.d / 2 - 4, lx, base + 1, f.d / 2 - 3, of(Blocks.BOOKSHELF));
				}
				int sofa = f.d / 2 + 4;
				if (sofa < f.d - 5) {
					for (int lx : new int[] {2, 3, 4, f.w - 5, f.w - 4, f.w - 3}) {
						f.stair(lx, base, sofa, Blocks.SPRUCE_STAIRS, Direction.SOUTH);
						f.set(lx, base, sofa - 2, Blox.carpet(bed));
					}
				}
			}
		}
		stairwell(f, sx, sz - 1, floors, Blocks.SPRUCE_STAIRS);
	}

	// ------------------------------------------------------------------ old town houses

	private static final DyeColor[] OLD_TOWN = {DyeColor.WHITE, DyeColor.YELLOW, DyeColor.ORANGE, DyeColor.LIGHT_BLUE, DyeColor.PINK,
		DyeColor.LIME, DyeColor.RED, DyeColor.LIGHT_GRAY};
	private static final Block[] ROOFS = {Blocks.BRICK_STAIRS, Blocks.BRICK_STAIRS, Blocks.MANGROVE_STAIRS, Blocks.DEEPSLATE_TILE_STAIRS,
		Blocks.DARK_OAK_STAIRS, Blocks.GRANITE_STAIRS};

	/** A narrow house with its gable to the street, as in a European old town. */
	static void townhouse(Frame f, SplittableRandom random, int floors, boolean enterable) {
		DyeColor color = OLD_TOWN[random.nextInt(OLD_TOWN.length)];
		Block roof = ROOFS[random.nextInt(ROOFS.length)];
		boolean plaster = random.nextBoolean();
		boolean shop = random.nextInt(3) == 0;
		DyeColor awning = random.nextBoolean() ? DyeColor.RED : DyeColor.GREEN;
		long inside = random.nextLong();
		if (!f.visible()) {
			return;
		}
		BlockState wall = plaster ? concrete(color) : terracotta(color);
		BlockState trim = of(Blocks.SMOOTH_QUARTZ);
		f.fill(0, G - 1, 0, f.w - 1, G - 1, f.d - 1, of(Blocks.OAK_PLANKS));
		for (int n = 0; n < floors; n++) {
			int base = G + n * STOREY;
			boolean front = n == 0 && shop;
			storey(f, 0, 0, f.w - 1, f.d - 1, base, STOREY, (p, len, y, alongX) -> {
				if (y == 3) {
					return trim;
				}
				if (p == 0 || p == len - 1) {
					return wall;
				}
				if (front && alongX) {
					return Frame.pane(of(Blocks.GLASS_PANE), true);
				}
				boolean window = y >= 1 && alongX && p % 2 == 1 && p < len - 1;
				return window ? Frame.pane(of(Blocks.GLASS_PANE), true) : wall;
			});
			f.fill(1, base + 3, 1, f.w - 2, base + 3, f.d - 2, of(Blocks.OAK_PLANKS));
		}
		if (shop) {
			for (int lx = 0; lx < f.w; lx++) {
				f.topSlab(lx, G + 2, -1, awning == DyeColor.RED ? Blocks.MANGROVE_SLAB : Blocks.WARPED_SLAB);
			}
		}
		// the steep gable roof, ridge from front to back
		int top = G + floors * STOREY;
		int half = (f.w - 1) / 2;
		for (int k = 0; k <= half; k++) {
			int left = k;
			int right = f.w - 1 - k;
			for (int lz = 0; lz < f.d; lz++) {
				if (left == right) {
					f.set(left, top + k, lz, of(Blocks.SMOOTH_STONE_SLAB));
				} else {
					f.stair(left, top + k, lz, roof, Direction.EAST);
					f.stair(right, top + k, lz, roof, Direction.WEST);
				}
			}
			for (int lx = left + 1; lx < right; lx++) {
				boolean window = k == 1 && Math.abs(lx - half) <= 0;
				f.set(lx, top + k, 0, window ? Frame.pane(of(Blocks.GLASS_PANE), true) : wall);
				f.set(lx, top + k, f.d - 1, wall);
			}
		}
		Block door = enterable ? Blocks.SPRUCE_DOOR : Blocks.IRON_DOOR;
		f.set(1, G, 0, Blox.AIR);
		f.set(1, G + 1, 0, Blox.AIR);
		f.door(1, G, 0, Direction.NORTH, door);
		if (enterable) {
			SplittableRandom r = new SplittableRandom(inside);
			// a ladder in the back corner leads to every floor
			int lz = f.d - 2;
			for (int y = G; y < G + floors * STOREY - 1; y++) {
				f.ladder(1, y, lz, Direction.NORTH);
			}
			for (int n = 0; n < floors; n++) {
				int base = G + n * STOREY;
				long chestSeed = r.nextLong();
				DyeColor bed = DyeColor.values()[r.nextInt(16)];
				if (n == 0) {
					table(f, f.w - 2, base, 3, DyeColor.RED);
					f.stair(f.w - 2, base, 2, Blocks.OAK_STAIRS, Direction.NORTH);
					f.set(f.w - 2, base, f.d - 2, of(Blocks.CRAFTING_TABLE));
					f.set(f.w - 3, base, f.d - 2, of(Blocks.FURNACE));
					if (shop) {
						f.loot(f.w - 2, base, 5, of(Blocks.BARREL), Blox.SHOP, chestSeed);
					}
				} else {
					f.bed(f.w - 2, base, 3, Direction.NORTH, bed);
					f.chest(f.w - 2, base, 5, Direction.WEST, Blox.HOME, chestSeed);
					f.set(f.w - 2, base, f.d - 2, of(Blocks.BOOKSHELF));
				}
				f.lantern(f.w / 2, base + 2, f.d / 2, true);
			}
		}
	}

	// ------------------------------------------------------------------ detached houses

	private static final Block[] SIDING = {Blocks.BIRCH_PLANKS, Blocks.OAK_PLANKS, Blocks.SPRUCE_PLANKS, Blocks.STRIPPED_PALE_OAK_WOOD,
		Blocks.BRICKS};

	/** A family home with a garden; American ones have a porch and a car in the drive, European ones timber framing. */
	static void house(Frame f, SplittableRandom random, boolean american, boolean enterable) {
		int siding = random.nextInt(SIDING.length + 3);
		int roofPick = random.nextInt(ROOFS.length);
		boolean car = random.nextInt(3) != 0;
		boolean tree = random.nextInt(3) != 0;
		long carSeed = random.nextLong();
		long treeSeed = random.nextLong();
		long loot = random.nextLong();
		DyeColor bed = DyeColor.values()[random.nextInt(16)];
		if (!f.visible()) {
			return;
		}
		BlockState wall = american
			? siding < SIDING.length ? of(SIDING[siding]) : concrete(siding == SIDING.length ? DyeColor.WHITE : siding == SIDING.length + 1 ? DyeColor.LIGHT_BLUE : DyeColor.YELLOW)
			: terracotta(DyeColor.WHITE);
		BlockState post = of(american ? Blocks.SMOOTH_QUARTZ : Blocks.DARK_OAK_LOG);
		Block roof = american ? ROOFS[roofPick] : roofPick % 2 == 0 ? Blocks.DEEPSLATE_TILE_STAIRS : Blocks.BRICK_STAIRS;
		// the house itself: x0..x1 across, z0..z1 deep; the drive is to the right of it
		int x0 = 1;
		int x1 = Math.min(f.w - 6, 10);
		int z0 = 4;
		int z1 = Math.min(f.d - 3, z0 + 8);
		f.fill(x0, G - 1, z0, x1, G - 1, z1, of(Blocks.OAK_PLANKS));
		f.walls(x0, G, z0, x1, G + 3, z1, wall);
		for (int lx : new int[] {x0, x1}) {
			for (int lz : new int[] {z0, z1}) {
				f.fill(lx, G, lz, lx, G + 3, lz, post);
			}
		}
		if (!american) {
			f.walls(x0, G + 3, z0, x1, G + 3, z1, post);
		}
		// windows
		for (int lx = x0 + 2; lx <= x1 - 2; lx += 3) {
			f.set(lx, G + 1, z0, Frame.pane(of(Blocks.GLASS_PANE), true));
			f.set(lx, G + 1, z1, Frame.pane(of(Blocks.GLASS_PANE), true));
		}
		for (int lz = z0 + 2; lz <= z1 - 2; lz += 3) {
			f.set(x0, G + 1, lz, Frame.pane(of(Blocks.GLASS_PANE), false));
			f.set(x1, G + 1, lz, Frame.pane(of(Blocks.GLASS_PANE), false));
		}
		int door = (x0 + x1) / 2 + 1;
		f.set(door, G, z0, Blox.AIR);
		f.set(door, G + 1, z0, Blox.AIR);
		f.door(door, G, z0, Direction.NORTH, enterable ? Blocks.OAK_DOOR : Blocks.IRON_DOOR);
		f.fill(door, G - 1, 0, door, G - 1, z0 - 1, of(Blocks.STONE_BRICKS));
		// ceiling, gable roof with the ridge along the street, chimney
		f.fill(x0 + 1, G + 3, z0 + 1, x1 - 1, G + 3, z1 - 1, of(Blocks.OAK_PLANKS));
		for (int k = 0; ; k++) {
			int front = z0 - 1 + k;
			int back = z1 + 1 - k;
			if (front > back) {
				break;
			}
			int y = G + 3 + k;
			for (int lx = x0 - 1; lx <= x1 + 1; lx++) {
				if (front == back) {
					f.set(lx, y, front, of(Blocks.SMOOTH_STONE_SLAB));
				} else {
					f.stair(lx, y, front, roof, Direction.SOUTH);
					f.stair(lx, y, back, roof, Direction.NORTH);
				}
			}
			for (int lz = front + 1; lz < back; lz++) {
				f.set(x0, y, lz, wall);
				f.set(x1, y, lz, wall);
			}
		}
		f.fill(x1 - 1, G, z1 - 1, x1 - 1, G + 9, z1 - 1, of(Blocks.BRICKS));
		if (american) {
			// porch
			f.fill(x0, G + 2, z0 - 1, x1, G + 2, z0 - 1, of(Blocks.SPRUCE_SLAB).setValue(net.minecraft.world.level.block.SlabBlock.TYPE, net.minecraft.world.level.block.state.properties.SlabType.TOP));
			f.fill(x0, G, z0 - 2, x0, G + 2, z0 - 2, of(Blocks.OAK_FENCE));
			f.fill(x1, G, z0 - 2, x1, G + 2, z0 - 2, of(Blocks.OAK_FENCE));
			f.fill(x0, G + 2, z0 - 2, x1, G + 2, z0 - 2, of(Blocks.SPRUCE_SLAB).setValue(net.minecraft.world.level.block.SlabBlock.TYPE, net.minecraft.world.level.block.state.properties.SlabType.TOP));
		}
		// drive and car
		int drive = f.w - 4;
		f.fill(drive - 1, G - 1, 0, drive + 1, G - 1, z0 + 3, concrete(DyeColor.GRAY));
		if (car && american) {
			int ax = f.wx(drive - 1, 2);
			int az = f.wz(drive - 1, 2);
			int bx = f.wx(drive, 5);
			int bz = f.wz(drive, 5);
			Outdoors.car(f.canvas, Math.min(ax, bx), Math.min(az, bz), f.world(Direction.NORTH), new SplittableRandom(carSeed));
		}
		// garden fence behind and beside the house
		BlockState fence = of(american ? Blocks.OAK_FENCE : Blocks.SPRUCE_FENCE);
		f.fill(0, G, f.d - 1, f.w - 1, G, f.d - 1, fence);
		if (tree) {
			Outdoors.tree(f.canvas, f.wx(f.w - 3, f.d - 3), f.wz(f.w - 3, f.d - 3), new SplittableRandom(treeSeed));
		}
		for (int lx = x0 + 1; lx < door - 1; lx++) {
			f.set(lx, G, z0 - 3, of(lx % 2 == 0 ? Blocks.POPPY : Blocks.DANDELION));
		}
		if (enterable) {
			f.bed(x0 + 1, G, z0 + 2, Direction.NORTH, bed);
			f.chest(x0 + 1, G, z1 - 1, Direction.EAST, Blox.HOME, loot);
			f.set(x0 + 2, G, z1 - 1, of(Blocks.CRAFTING_TABLE));
			f.set(x0 + 3, G, z1 - 1, of(Blocks.FURNACE));
			table(f, x1 - 2, G, z0 + 2, DyeColor.WHITE);
			f.stair(x1 - 2, G, z0 + 3, Blocks.OAK_STAIRS, Direction.SOUTH);
			f.lantern((x0 + x1) / 2, G + 2, (z0 + z1) / 2, true);
		}
	}
}
