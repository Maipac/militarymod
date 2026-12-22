package de.militarymod.world;

import static de.militarymod.world.Blox.G;
import static de.militarymod.world.Blox.concrete;
import static de.militarymod.world.Blox.of;

import java.util.SplittableRandom;
import net.minecraft.core.Direction;
import net.minecraft.world.item.DyeColor;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.LanternBlock;
import net.minecraft.world.level.block.state.BlockState;

/** The special buildings: church, town hall, shops, petrol station, police, hospital, warehouse, water and TV towers. */
final class Landmarks {
	private Landmarks() {}

	private static BlockState hanging() {
		return of(Blocks.LANTERN).setValue(LanternBlock.HANGING, true);
	}

	private static void doubleDoor(Frame f, int lx, int lz, Block door) {
		for (int x = lx; x <= lx + 1; x++) {
			f.set(x, G, lz, Blox.AIR);
			f.set(x, G + 1, lz, Blox.AIR);
			f.door(x, G, lz, Direction.NORTH, door);
		}
	}

	private static void floorAndRoof(Frame f, int x0, int z0, int x1, int z1, int height, BlockState floor, BlockState roof) {
		f.fill(x0, G - 1, z0, x1, G - 1, z1, floor);
		f.fill(x0, G + height, z0, x1, G + height, z1, roof);
	}

	static void church(Frame f, SplittableRandom random) {
		long loot = random.nextLong();
		boolean copper = random.nextBoolean();
		if (!f.visible()) {
			return;
		}
		BlockState wall = of(Blocks.STONE_BRICKS);
		Block roof = copper ? Blocks.DEEPSLATE_TILE_STAIRS : Blocks.BRICK_STAIRS;
		int mid = f.w / 2;
		int nx0 = mid - 6;
		int nx1 = mid + 6;
		int nz0 = 8;
		int nz1 = f.d - 2;
		// the nave
		f.fill(nx0, G - 1, nz0, nx1, G - 1, nz1, of(Blocks.POLISHED_ANDESITE));
		f.walls(nx0, G, nz0, nx1, G + 9, nz1, wall);
		DyeColor[] stained = {DyeColor.RED, DyeColor.BLUE, DyeColor.YELLOW, DyeColor.PURPLE};
		for (int lz = nz0 + 3; lz <= nz1 - 3; lz += 4) {
			BlockState glass = Frame.pane(Blox.glassPane(stained[(lz / 4) % stained.length]), false);
			for (int y = G + 2; y <= G + 6; y++) {
				f.set(nx0, y, lz, glass);
				f.set(nx1, y, lz, glass);
			}
			// buttresses
			f.fill(nx0 - 1, G, lz + 2, nx0 - 1, G + 6, lz + 2, wall);
			f.fill(nx1 + 1, G, lz + 2, nx1 + 1, G + 6, lz + 2, wall);
		}
		for (int k = 0; k <= 7; k++) {
			int left = nx0 - 1 + k;
			int right = nx1 + 1 - k;
			for (int lz = nz0; lz <= nz1; lz++) {
				if (left == right) {
					f.set(left, G + 9 + k, lz, of(Blocks.STONE_BRICK_SLAB));
				} else {
					f.stair(left, G + 9 + k, lz, roof, Direction.EAST);
					f.stair(right, G + 9 + k, lz, roof, Direction.WEST);
				}
			}
			for (int lx = left + 1; lx < right; lx++) {
				f.set(lx, G + 9 + k, nz0, wall);
				f.set(lx, G + 9 + k, nz1, wall);
			}
		}
		// the altar and pews
		f.fill(mid - 2, G, nz1 - 3, mid + 2, G, nz1 - 1, of(Blocks.SMOOTH_QUARTZ_SLAB));
		f.set(mid, G, nz1 - 2, of(Blocks.CHISELED_STONE_BRICKS));
		f.set(mid, G + 1, nz1 - 2, of(Blocks.LANTERN));
		f.fill(mid, G + 3, nz1, mid, G + 8, nz1, of(Blocks.GOLD_BLOCK));
		f.fill(mid - 2, G + 6, nz1, mid + 2, G + 6, nz1, of(Blocks.GOLD_BLOCK));
		f.chest(nx0 + 1, G, nz1 - 1, Direction.EAST, Blox.HOME, loot);
		for (int lz = nz0 + 4; lz <= nz1 - 7; lz += 2) {
			for (int lx = nx0 + 1; lx <= nx1 - 1; lx++) {
				if (Math.abs(lx - mid) > 1) {
					f.stair(lx, G, lz, Blocks.OAK_STAIRS, Direction.NORTH);
				}
			}
			f.set(mid - 2, G + 8, lz, hanging());
			f.set(mid + 2, G + 8, lz, hanging());
			f.fill(mid - 2, G + 9, lz, mid - 2, G + 12, lz, of(Blocks.IRON_CHAIN));
			f.fill(mid + 2, G + 9, lz, mid + 2, G + 12, lz, of(Blocks.IRON_CHAIN));
		}
		// the tower with clock, bell and spire
		int tx0 = mid - 4;
		int tx1 = mid + 4;
		f.fill(tx0, G - 1, 1, tx1, G - 1, nz0, of(Blocks.POLISHED_ANDESITE));
		f.walls(tx0, G, 1, tx1, G + 26, nz0 + 1, wall);
		f.fill(mid - 1, G, nz0, mid + 1, G + 3, nz0 + 1, Blox.AIR);
		for (int y = G + 6; y <= G + 14; y += 8) {
			f.fill(mid, y, 1, mid, y + 2, 1, Frame.pane(Blox.glassPane(DyeColor.RED), true));
		}
		// clock faces
		for (int dx = -2; dx <= 2; dx++) {
			for (int dy = -2; dy <= 2; dy++) {
				BlockState face = Math.abs(dx) == 2 && Math.abs(dy) == 2 ? wall
					: dx == 0 && dy >= 0 || dy == 0 && dx == -1 ? concrete(DyeColor.BLACK) : concrete(DyeColor.WHITE);
				f.set(mid + dx, G + 19 + dy, 1, face);
			}
		}
		// belfry openings and the bell
		for (int y = G + 23; y <= G + 25; y++) {
			for (int i = -1; i <= 1; i++) {
				f.set(mid + i, y, 1, Blox.AIR);
				f.set(mid + i, y, nz0 + 1, Blox.AIR);
				f.set(tx0, y, 5 + i, Blox.AIR);
				f.set(tx1, y, 5 + i, Blox.AIR);
			}
		}
		f.fill(tx0 + 1, G + 22, 2, tx1 - 1, G + 22, nz0, of(Blocks.SPRUCE_PLANKS));
		f.set(mid, G + 25, 5, of(Blocks.BELL));
		f.fill(mid - 1, G + 26, 5, mid + 1, G + 26, 5, of(Blocks.STONE_BRICKS));
		// pyramid spire
		for (int k = 0; k <= 4; k++) {
			int ax0 = tx0 - 1 + k;
			int ax1 = tx1 + 1 - k;
			int az0 = k;
			int az1 = nz0 + 2 - k;
			int y = G + 27 + k * 2;
			f.walls(ax0, y, az0, ax1, y + 1, az1, of(copper ? Blocks.DEEPSLATE_TILES : Blocks.BRICKS));
		}
		f.fill(mid, G + 35, 5, mid, G + 40, 5, of(Blocks.STONE_BRICKS));
		f.fill(mid, G + 41, 5, mid, G + 44, 5, of(Blocks.IRON_BARS));
		f.set(mid, G + 45, 5, of(Blocks.GOLD_BLOCK));
		doubleDoor(f, mid - 1, 1, Blocks.DARK_OAK_DOOR);
		f.set(mid - 1, G + 2, 1, of(Blocks.STONE_BRICK_STAIRS));
		f.set(mid, G + 2, 1, of(Blocks.STONE_BRICK_STAIRS));
	}

	static void townHall(Frame f, SplittableRandom random, boolean american) {
		long loot = random.nextLong();
		if (!f.visible()) {
			return;
		}
		BlockState wall = of(american ? Blocks.SMOOTH_QUARTZ : Blocks.SMOOTH_SANDSTONE);
		int x0 = 2;
		int x1 = f.w - 3;
		int z0 = 6;
		int z1 = f.d - 3;
		f.fill(x0, G - 1, z0, x1, G - 1, z1, of(Blocks.POLISHED_ANDESITE));
		for (int n = 0; n < 3; n++) {
			int base = G + n * 5;
			f.walls(x0, base, z0, x1, base + 4, z1, wall);
			for (int lx = x0 + 2; lx <= x1 - 2; lx += 3) {
				for (int y = base + 1; y <= base + 3; y++) {
					f.set(lx, y, z0, Frame.pane(of(Blocks.GLASS_PANE), true));
					f.set(lx, y, z1, Frame.pane(of(Blocks.GLASS_PANE), true));
				}
			}
			for (int lz = z0 + 2; lz <= z1 - 2; lz += 3) {
				for (int y = base + 1; y <= base + 3; y++) {
					f.set(x0, y, lz, Frame.pane(of(Blocks.GLASS_PANE), false));
					f.set(x1, y, lz, Frame.pane(of(Blocks.GLASS_PANE), false));
				}
			}
			f.fill(x0 + 1, base + 4, z0 + 1, x1 - 1, base + 4, z1 - 1, of(Blocks.SPRUCE_PLANKS));
			f.ceilingLights(x0 + 1, z0 + 1, x1 - 1, z1 - 1, base + 4);
		}
		f.walls(x0, G + 15, z0, x1, G + 15, z1, wall);
		// portico with columns and steps
		f.fill(x0 + 2, G - 1, z0 - 3, x1 - 2, G - 1, z0 - 1, wall);
		for (int lx = x0 + 3; lx <= x1 - 3; lx += 3) {
			f.fill(lx, G, z0 - 3, lx, G + 8, z0 - 3, of(Blocks.QUARTZ_PILLAR));
		}
		f.fill(x0 + 2, G + 9, z0 - 3, x1 - 2, G + 9, z0 - 1, wall);
		// clock tower
		int mid = f.w / 2;
		f.walls(mid - 2, G + 15, z0, mid + 2, G + 22, z0 + 4, wall);
		f.fill(mid - 1, G + 19, z0, mid + 1, G + 21, z0, concrete(DyeColor.WHITE));
		f.set(mid, G + 20, z0, concrete(DyeColor.BLACK));
		f.set(mid, G + 21, z0, concrete(DyeColor.BLACK));
		f.fill(mid - 2, G + 23, z0, mid + 2, G + 23, z0 + 4, of(Blocks.DARK_PRISMARINE));
		f.fill(mid - 1, G + 24, z0 + 1, mid + 1, G + 24, z0 + 3, of(Blocks.DARK_PRISMARINE));
		f.fill(mid, G + 25, z0 + 2, mid, G + 27, z0 + 2, of(Blocks.IRON_BARS));
		doubleDoor(f, mid - 1, z0, Blocks.SPRUCE_DOOR);
		// council hall: carpet, desk, seats, files
		f.fill(mid - 1, G, z0 + 1, mid, G, z1 - 4, Blox.carpet(DyeColor.RED));
		f.fill(mid - 3, G, z1 - 3, mid + 2, G, z1 - 3, of(Blocks.SPRUCE_PLANKS));
		f.stair(mid, G, z1 - 2, Blocks.DARK_OAK_STAIRS, Direction.SOUTH);
		for (int lx = x0 + 1; lx <= x1 - 1; lx++) {
			if (lx % 3 == 0) {
				f.fill(lx, G, z1 - 1, lx, G + 1, z1 - 1, of(Blocks.BOOKSHELF));
			}
		}
		f.chest(x0 + 1, G, z0 + 1, Direction.EAST, Blox.OFFICE, loot);
		for (int lx = x0 + 4; lx <= x1 - 4; lx += 4) {
			f.set(lx, G + 3, (z0 + z1) / 2, hanging());
		}
		// a ladder to the upper floors, on a stretch of wall between two windows
		for (int y = G; y <= G + 9; y++) {
			f.ladder(x1 - 1, y, z0 + 4, Direction.WEST);
		}
	}

	/** A supermarket: one big hall with shelves. */
	static void market(Frame f, SplittableRandom random) {
		DyeColor sign = new DyeColor[] {DyeColor.RED, DyeColor.GREEN, DyeColor.BLUE, DyeColor.ORANGE}[random.nextInt(4)];
		long loot = random.nextLong();
		if (!f.visible()) {
			return;
		}
		BlockState wall = concrete(DyeColor.WHITE);
		int x1 = f.w - 1;
		int z0 = 5;
		int z1 = f.d - 1;
		floorAndRoof(f, 0, z0, x1, z1, 5, concrete(DyeColor.LIGHT_GRAY), of(Blocks.SMOOTH_STONE));
		f.walls(0, G, z0, x1, G + 4, z1, wall);
		f.walls(0, G + 5, z0, x1, G + 5, z1, concrete(sign));
		f.fill(1, G, z0, x1 - 1, G + 2, z0, Frame.pane(of(Blocks.GLASS_PANE), true));
		f.fill(0, G + 3, z0 - 1, x1, G + 3, z0 - 1, of(Blocks.SMOOTH_STONE_SLAB));
		f.fill(0, G - 1, 0, x1, G - 1, z0 - 1, concrete(DyeColor.GRAY));
		doubleDoor(f, f.w / 2 - 1, z0, Blocks.DARK_OAK_DOOR);
		SplittableRandom r = new SplittableRandom(loot);
		for (int lx = 3; lx <= x1 - 3; lx += 4) {
			for (int lz = z0 + 4; lz <= z1 - 3; lz++) {
				int kind = r.nextInt(6);
				long seed = r.nextLong();
				if (kind == 0) {
					f.loot(lx, G, lz, of(Blocks.BARREL), Blox.SHOP, seed);
				} else {
					f.set(lx, G, lz, of(kind == 1 ? Blocks.MELON : kind == 2 ? Blocks.PUMPKIN : kind == 3 ? Blocks.HAY_BLOCK : Blocks.BOOKSHELF));
				}
				f.set(lx, G + 1, lz, of(Blocks.OAK_SLAB));
			}
		}
		for (int lx = 3; lx <= x1 - 3; lx += 6) {
			for (int lz = z0 + 3; lz <= z1 - 3; lz += 6) {
				f.set(lx + 1, G + 5, lz, of(Blocks.SEA_LANTERN));
			}
		}
		f.chest(1, G, z1 - 1, Direction.EAST, Blox.SHOP, r.nextLong());
		Outdoors.car(f.canvas, Math.min(f.wx(1, 0), f.wx(4, 1)), Math.min(f.wz(1, 0), f.wz(4, 1)), f.world(Direction.EAST), new SplittableRandom(loot + 1));
	}

	static void gasStation(Frame f, SplittableRandom random) {
		DyeColor brand = random.nextBoolean() ? DyeColor.RED : DyeColor.BLUE;
		long loot = random.nextLong();
		if (!f.visible()) {
			return;
		}
		f.fill(0, G - 1, 0, f.w - 1, G - 1, f.d - 1, concrete(DyeColor.GRAY));
		int mid = f.w / 2;
		// canopy over the pumps
		for (int lx : new int[] {mid - 5, mid + 5}) {
			for (int lz : new int[] {3, 9}) {
				f.fill(lx, G, lz, lx, G + 3, lz, concrete(DyeColor.WHITE));
			}
		}
		f.fill(mid - 6, G + 4, 2, mid + 6, G + 4, 10, concrete(DyeColor.WHITE));
		f.walls(mid - 6, G + 4, 2, mid + 6, G + 4, 10, concrete(brand));
		for (int lx : new int[] {mid - 3, mid + 3}) {
			f.fill(lx, G, 5, lx, G + 1, 7, concrete(brand));
			f.set(lx, G + 1, 6, of(Blocks.IRON_BLOCK));
			f.set(lx, G + 3, 6, of(Blocks.SEA_LANTERN));
		}
		// the shop at the back
		int z0 = Math.max(13, f.d - 9);
		int z1 = f.d - 2;
		f.walls(mid - 6, G, z0, mid + 6, G + 3, z1, concrete(DyeColor.WHITE));
		f.fill(mid - 6, G + 4, z0, mid + 6, G + 4, z1, concrete(brand));
		f.fill(mid - 4, G, z0, mid + 4, G + 2, z0, Frame.pane(of(Blocks.GLASS_PANE), true));
		doubleDoor(f, mid - 1, z0, Blocks.DARK_OAK_DOOR);
		f.fill(mid + 2, G, z0 + 2, mid + 4, G, z0 + 2, of(Blocks.SMOOTH_QUARTZ));
		f.chest(mid - 5, G, z1 - 1, Direction.EAST, Blox.SHOP, loot);
		f.loot(mid - 5, G, z1 - 2, of(Blocks.BARREL), Blox.SHOP, loot + 1);
		f.set(mid, G + 3, (z0 + z1) / 2, hanging());
		Outdoors.lamp(f.canvas, f.wx(0, 0), f.wz(0, 0), false);
	}

	static void police(Frame f, SplittableRandom random) {
		long loot = random.nextLong();
		if (!f.visible()) {
			return;
		}
		BlockState wall = concrete(DyeColor.WHITE);
		int x1 = f.w - 1;
		int z0 = 3;
		int z1 = f.d - 1;
		f.fill(0, G - 1, z0, x1, G - 1, z1, of(Blocks.POLISHED_ANDESITE));
		f.fill(0, G - 1, 0, x1, G - 1, z0 - 1, concrete(DyeColor.GRAY));
		for (int n = 0; n < 2; n++) {
			int base = G + n * 4;
			f.walls(0, base, z0, x1, base + 3, z1, wall);
			f.walls(0, base + 3, z0, x1, base + 3, z1, concrete(DyeColor.BLUE));
			for (int lx = 2; lx <= x1 - 2; lx += 3) {
				f.set(lx, base + 1, z0, Frame.pane(of(Blocks.GLASS_PANE), true));
				f.set(lx, base + 1, z1, of(Blocks.IRON_BARS));
			}
			f.fill(1, base + 3, z0 + 1, x1 - 1, base + 3, z1 - 1, of(Blocks.SMOOTH_STONE));
			f.ceilingLights(1, z0 + 1, x1 - 1, z1 - 1, base + 3);
			// desks with chairs on both sides
			for (int lz = z0 + 8; lz < z1 - 6; lz += 4) {
				for (int lx : new int[] {4, 5, x1 - 5, x1 - 4}) {
					f.set(lx, base, lz, of(Blocks.OAK_FENCE));
					f.set(lx, base + 1, lz, Blox.carpet(DyeColor.BLACK));
				}
				f.stair(4, base, lz + 1, Blocks.OAK_STAIRS, Direction.SOUTH);
				f.stair(x1 - 4, base, lz + 1, Blocks.OAK_STAIRS, Direction.SOUTH);
			}
		}
		f.walls(0, G + 8, z0, x1, G + 8, z1, concrete(DyeColor.BLUE));
		// blue lights on the roof
		f.set(2, G + 9, z0, of(Blocks.SEA_LANTERN));
		f.set(3, G + 8, z0 - 1, Blox.glass(DyeColor.BLUE));
		f.set(x1 - 3, G + 8, z0 - 1, Blox.glass(DyeColor.RED));
		doubleDoor(f, f.w / 2 - 1, z0, Blocks.DARK_OAK_DOOR);
		// desk
		f.fill(f.w / 2 - 2, G, z0 + 3, f.w / 2 + 1, G, z0 + 3, of(Blocks.SPRUCE_PLANKS));
		f.stair(f.w / 2, G, z0 + 4, Blocks.SPRUCE_STAIRS, Direction.SOUTH);
		// cells behind bars
		for (int lx = 1; lx < x1; lx++) {
			if (lx % 4 != 2) {
				f.fill(lx, G, z1 - 3, lx, G + 2, z1 - 3, of(Blocks.IRON_BARS));
			}
		}
		for (int lx = 4; lx < x1 - 1; lx += 4) {
			f.fill(lx, G, z1 - 2, lx, G + 2, z1 - 1, of(Blocks.IRON_BARS));
		}
		// armoury upstairs
		for (int y = G; y <= G + 3; y++) {
			f.ladder(1, y, z0 + 1, Direction.EAST);
		}
		SplittableRandom r = new SplittableRandom(loot);
		for (int lx = x1 - 2; lx >= x1 - 5; lx--) {
			f.fill(lx, G + 4, z1 - 3, lx, G + 4, z1 - 3, of(Blocks.IRON_BARS));
		}
		f.chest(x1 - 1, G + 4, z1 - 1, Direction.WEST, Blox.POLICE, r.nextLong());
		f.chest(x1 - 1, G + 4, z1 - 3, Direction.WEST, Blox.POLICE, r.nextLong());
		f.chest(x1 - 1, G, z0 + 1, Direction.WEST, Blox.POLICE, r.nextLong());
	}

	static void hospital(Frame f, SplittableRandom random) {
		long loot = random.nextLong();
		if (!f.visible()) {
			return;
		}
		BlockState wall = concrete(DyeColor.WHITE);
		int x1 = f.w - 1;
		int z0 = 3;
		int z1 = f.d - 1;
		int floors = 4;
		f.fill(0, G - 1, z0, x1, G - 1, z1, of(Blocks.SMOOTH_QUARTZ));
		f.fill(0, G - 1, 0, x1, G - 1, z0 - 1, concrete(DyeColor.GRAY));
		SplittableRandom r = new SplittableRandom(loot);
		for (int n = 0; n < floors; n++) {
			int base = G + n * 4;
			f.walls(0, base, z0, x1, base + 3, z1, wall);
			for (int lx = 2; lx <= x1 - 2; lx++) {
				if (lx % 3 != 0) {
					f.set(lx, base + 1, z0, Frame.pane(Blox.glassPane(DyeColor.LIGHT_BLUE), true));
					f.set(lx, base + 1, z1, Frame.pane(Blox.glassPane(DyeColor.LIGHT_BLUE), true));
				}
			}
			f.fill(1, base + 3, z0 + 1, x1 - 1, base + 3, z1 - 1, of(Blocks.SMOOTH_QUARTZ));
			f.ceilingLights(1, z0 + 1, x1 - 1, z1 - 1, base + 3);
			for (int lx = 2; lx <= x1 - 2; lx += 3) {
				f.bed(lx, base, z0 + 3, Direction.NORTH, DyeColor.WHITE);
				f.set(lx + 1, base, z0 + 2, of(lx % 2 == 0 ? Blocks.BREWING_STAND : Blocks.CAULDRON));
				f.bed(lx, base, z1 - 7, Direction.NORTH, DyeColor.WHITE);
			}
			f.set(f.w / 2, base + 2, (z0 + z1) / 2, hanging());
			long seed = r.nextLong();
			if (n % 2 == 0) {
				f.chest(x1 - 1, base, (z0 + z1) / 2, Direction.WEST, Blox.HOSPITAL, seed);
			}
		}
		f.walls(0, G + floors * 4, z0, x1, G + floors * 4, z1, concrete(DyeColor.LIGHT_GRAY));
		// the red cross above the entrance
		int mid = f.w / 2;
		for (int i = -2; i <= 2; i++) {
			f.set(mid + i, G + 10, z0, concrete(DyeColor.RED));
			f.set(mid, G + 10 + i, z0, concrete(DyeColor.RED));
		}
		doubleDoor(f, mid - 1, z0, Blocks.BIRCH_DOOR);
		f.fill(mid - 3, G + 3, z0 - 2, mid + 2, G + 3, z0 - 1, of(Blocks.SMOOTH_STONE_SLAB));
		// stairs at the back
		int sx = mid - 3;
		int sz = z1 - 3;
		for (int n = 0; n < floors - 1; n++) {
			int base = G + n * 4;
			boolean even = n % 2 == 0;
			int lane = even ? sz + 1 : sz;
			for (int step = 0; step < 4; step++) {
				int lx = even ? sx + 1 + step : sx + 4 - step;
				f.stair(lx, base + step, lane, Blocks.QUARTZ_STAIRS, even ? Direction.EAST : Direction.WEST);
				if (step < 3) {
					f.set(lx, base + 3, lane, Blox.AIR);
				}
			}
		}
		// helipad on the roof
		int top = G + floors * 4 - 1;
		int cz = (z0 + z1) / 2;
		for (int i = -2; i <= 2; i++) {
			f.set(mid - 2, top, cz + i, concrete(DyeColor.RED));
			f.set(mid + 2, top, cz + i, concrete(DyeColor.RED));
		}
		f.fill(mid - 1, top, cz, mid + 1, top, cz, concrete(DyeColor.RED));
	}

	static void warehouse(Frame f, SplittableRandom random) {
		long loot = random.nextLong();
		DyeColor color = random.nextBoolean() ? DyeColor.LIGHT_GRAY : DyeColor.CYAN;
		if (!f.visible()) {
			return;
		}
		int x1 = f.w - 1;
		int z0 = 4;
		int z1 = f.d - 1;
		f.fill(0, G - 1, 0, x1, G - 1, z1, concrete(DyeColor.GRAY));
		f.walls(0, G, z0, x1, G + 6, z1, concrete(color));
		for (int lx = 0; lx <= x1; lx += 4) {
			f.fill(lx, G, z0, lx, G + 6, z0, of(Blocks.IRON_BLOCK));
			f.fill(lx, G, z1, lx, G + 6, z1, of(Blocks.IRON_BLOCK));
		}
		f.fill(1, G + 7, z0, x1 - 1, G + 7, z1, of(Blocks.SMOOTH_STONE_SLAB));
		for (int lz = z0 + 3; lz < z1 - 2; lz += 5) {
			f.fill(3, G + 7, lz, x1 - 3, G + 7, lz, of(Blocks.GLASS));
		}
		f.fill(f.w / 2 - 3, G, z0, f.w / 2 + 2, G + 4, z0, Blox.AIR);
		SplittableRandom r = new SplittableRandom(loot);
		for (int lx = 2; lx < x1 - 2; lx += 4) {
			for (int lz = z0 + 4; lz < z1 - 2; lz += 4) {
				int height = 1 + r.nextInt(3);
				long seed = r.nextLong();
				if (Math.abs(lx + 1 - f.w / 2) <= 3 && lz < z0 + 8) {
					continue;
				}
				f.fill(lx, G, lz, lx + 1, G + height - 1, lz + 1, of(r.nextInt(3) == 0 ? Blocks.HAY_BLOCK : Blocks.SPRUCE_PLANKS));
				f.loot(lx, G, lz, of(Blocks.BARREL), Blox.WAREHOUSE, seed);
			}
		}
		f.ceilingLights(1, z0 + 1, x1 - 1, z1 - 1, G + 7);
	}

	/** The American town's landmark: a tank on tall legs. */
	static void waterTower(Frame f) {
		if (!f.visible()) {
			return;
		}
		int mx = f.w / 2;
		int mz = f.d / 2;
		for (int dx : new int[] {-3, 3}) {
			for (int dz : new int[] {-3, 3}) {
				f.fill(mx + dx, G, mz + dz, mx + dx, G + 13, mz + dz, of(Blocks.STONE_BRICK_WALL));
			}
		}
		for (int y = G + 4; y <= G + 10; y += 6) {
			f.walls(mx - 3, y, mz - 3, mx + 3, y, mz + 3, of(Blocks.IRON_BARS));
		}
		f.fill(mx - 4, G + 14, mz - 4, mx + 4, G + 14, mz + 4, of(Blocks.SMOOTH_STONE));
		f.walls(mx - 4, G + 15, mz - 4, mx + 4, G + 19, mz + 4, concrete(DyeColor.WHITE));
		f.walls(mx - 4, G + 17, mz - 4, mx + 4, G + 17, mz + 4, concrete(DyeColor.RED));
		for (int k = 0; k < 4; k++) {
			f.fill(mx - 4 + k, G + 20 + k, mz - 4 + k, mx + 4 - k, G + 20 + k, mz + 4 - k, concrete(DyeColor.LIGHT_GRAY));
		}
		f.set(mx, G + 24, mz, of(Blocks.SHROOMLIGHT));
	}

	/** The European metropolis has its TV tower: a slim shaft, a round pod with windows and a red and white mast. */
	static void tvTower(Frame f) {
		if (!f.visible()) {
			return;
		}
		int mx = f.w / 2;
		int mz = f.d / 2;
		int pod = G + 64;
		for (int dx = -6; dx <= 6; dx++) {
			for (int dz = -6; dz <= 6; dz++) {
				if (dx * dx + dz * dz <= 40) {
					f.set(mx + dx, G - 1, mz + dz, of(Blocks.POLISHED_ANDESITE));
				}
			}
		}
		f.walls(mx - 1, G, mz - 1, mx + 1, pod, mz + 1, concrete(DyeColor.LIGHT_GRAY));
		f.walls(mx - 2, G, mz - 2, mx + 2, G + 8, mz + 2, concrete(DyeColor.WHITE));
		f.fill(mx - 1, G, mz - 1, mx + 1, G + 8, mz + 1, Blox.AIR);
		// the pod: a ball with a band of windows; inside is a viewing floor
		for (int dy = -6; dy <= 6; dy++) {
			for (int dx = -7; dx <= 7; dx++) {
				for (int dz = -7; dz <= 7; dz++) {
					int dist = dx * dx + dz * dz + dy * dy * 3 / 2;
					if (dist > 50) {
						continue;
					}
					boolean shell = (Math.abs(dx) + 1) * (Math.abs(dx) + 1) + dz * dz + dy * dy * 3 / 2 > 50
						|| dx * dx + (Math.abs(dz) + 1) * (Math.abs(dz) + 1) + dy * dy * 3 / 2 > 50
						|| dx * dx + dz * dz + (Math.abs(dy) + 1) * (Math.abs(dy) + 1) * 3 / 2 > 50;
					BlockState state;
					if (dy == -1) {
						state = of(Blocks.SMOOTH_STONE);
					} else if (!shell) {
						state = Blox.AIR;
					} else if (dy >= 0 && dy <= 2) {
						state = Blox.glass(DyeColor.LIGHT_BLUE);
					} else {
						state = concrete(dy == -2 ? DyeColor.RED : DyeColor.LIGHT_GRAY);
					}
					f.set(mx + dx, pod + 7 + dy, mz + dz, state);
				}
			}
		}
		f.walls(mx - 1, pod, mz - 1, mx + 1, pod + 5, mz + 1, concrete(DyeColor.LIGHT_GRAY));
		f.set(mx, pod + 9, mz, of(Blocks.SEA_LANTERN));
		for (int y = pod + 14; y <= pod + 40; y++) {
			f.set(mx, y, mz, concrete((y / 4) % 2 == 0 ? DyeColor.RED : DyeColor.WHITE));
		}
		f.fill(mx, pod + 41, mz, mx, pod + 46, mz, of(Blocks.IRON_BARS));
		f.set(mx, pod + 47, mz, of(Blocks.SHROOMLIGHT));
		// the ladder inside the shaft, up to the viewing floor
		for (int y = G; y <= pod + 6; y++) {
			f.set(mx, y, mz, Blox.AIR);
			f.set(mx, y, mz + 1, concrete(DyeColor.LIGHT_GRAY));
			f.ladder(mx, y, mz, Direction.NORTH);
		}
		f.set(mx, G, mz - 2, Blox.AIR);
		f.set(mx, G + 1, mz - 2, Blox.AIR);
		f.set(mx, G, mz - 1, Blox.AIR);
		f.set(mx, G + 1, mz - 1, Blox.AIR);
		f.door(mx, G, mz - 2, Direction.NORTH, Blocks.DARK_OAK_DOOR);
	}
}
