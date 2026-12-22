package de.militarymod.structure;

import de.militarymod.entity.ModEntities;
import de.militarymod.team.Team;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.item.DyeColor;
import net.minecraft.world.level.WorldGenLevel;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.LeavesBlock;
import net.minecraft.world.level.block.StairBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.structure.BoundingBox;

/**
 * A civil airport of the Militärwelt: a 225 block runway, an apron with three airliners one can walk into, a terminal with
 * check-in, seats and baggage belt, a control tower, a freight hangar with a C-130, fuel trucks and on the land side the access
 * road, parking lots and gardens. Laid out on the same ground as the military base: f along the runway, r to the right, the
 * runway at negative r, the highway beyond positive r.
 */
public final class AirportBuilder {
	private AirportBuilder() {}

	private static final int TERMINAL_F = 52;
	private static final int TERMINAL_R0 = -4;
	private static final int TERMINAL_R1 = 22;
	private static final int TERMINAL_HEIGHT = 11;
	private static final int CARGO_F0 = 68;
	private static final int CARGO_F1 = 110;
	private static final int TOWER_F = -76;
	private static final DyeColor[] LIVERIES = {DyeColor.BLUE, DyeColor.RED, DyeColor.ORANGE, DyeColor.GREEN, DyeColor.PURPLE};

	/** Builds the part of the airport that lies in {@code chunkBB}. */
	public static void build(WorldGenLevel level, BoundingBox chunkBB, BlockPos origin, Direction facing, long seed) {
		new AirportSite(level, chunkBB, origin, facing, seed).build();
	}

	private static final class AirportSite extends BaseBuilder.Site {
		private final long seed;

		AirportSite(WorldGenLevel level, BoundingBox box, BlockPos origin, Direction facing, long seed) {
			super(level, box, origin, facing, Team.BLUE);
			this.seed = seed;
		}

		@Override
		void build() {
			groundwork();
			fence();
			terminal();
			for (int k = 0; k < 3; k++) {
				airliner(-34 + k * 34, -22, LIVERIES[(int) Math.floorMod((seed >>> (8 * k)) + k, (long) LIVERIES.length)], k);
			}
			airportControlTower();
			cargo();
			fuelTruck(-58, -18);
			fuelTruck(52, -20);
			landSide();
		}

		// ------------------------------------------------------------------ ground

		@Override
		BlockState floorBlock(int f, int r) {
			int af = Math.abs(f);
			if (r <= BaseLayout.LANE_R0) {
				return r < BaseLayout.RUNWAY_R0 - 3 ? Blocks.GRASS_BLOCK.defaultBlockState() : super.floorBlock(f, r);
			}
			if (r <= TERMINAL_R1 + 3 && af <= BaseLayout.WALL_F) {
				if (r == BaseLayout.LANE_MID && Math.floorMod(f, 4) < 3) {
					return yellow; // taxiway
				}
				if (r > BaseLayout.LANE_MID && r < TERMINAL_R0 && (f == -34 || f == 0 || f == 34)) {
					return yellow; // lead-in lines of the gates
				}
				if (r == BaseLayout.LANE_R1 + 6 && Math.floorMod(f, 24) == 12) {
					return Blocks.SEA_LANTERN.defaultBlockState();
				}
				return r > TERMINAL_R1 ? Blocks.SMOOTH_STONE.defaultBlockState() : light;
			}
			if (r >= 29 && r <= 36 && af <= 112) {
				if (r == 29 || r == 36) {
					return light;
				}
				return r == 32 && Math.floorMod(f, 6) < 3 ? white : gray;
			}
			if (af <= 3 && r > 36 && r <= BaseLayout.WALL_R + 8) {
				return f == 0 && Math.floorMod(r, 4) < 2 ? yellow : gray;
			}
			if (r >= 40 && r <= 56 && af >= 10 && af <= 90) {
				// parking lots: two rows of bays with a lane between them
				return Math.floorMod(f, 4) == 0 && (r <= 45 || r >= 50) ? white : gray;
			}
			return Blocks.GRASS_BLOCK.defaultBlockState();
		}

		/** An iron fence with concrete posts around the air side. */
		private void fence() {
			BlockState alongF = bars(facing, facing.getOpposite());
			BlockState alongR = bars(right, left);
			for (int f = -BaseLayout.WALL_F; f <= BaseLayout.WALL_F; f++) {
				int r = -BaseLayout.WALL_RS;
				boolean post = Math.floorMod(f, 8) == 0;
				fill(f, f, 0, post ? 2 : 1, r, r, post ? light : alongF);
				if (Math.abs(f) > TERMINAL_F) {
					fill(f, f, 0, post ? 2 : 1, TERMINAL_R1, TERMINAL_R1, post ? light : alongF);
				}
			}
			for (int r = -BaseLayout.WALL_RS + 1; r < TERMINAL_R1; r++) {
				if (r >= BaseLayout.RUNWAY_R0 - 1 && r <= BaseLayout.LANE_R0) {
					continue;
				}
				boolean post = Math.floorMod(r, 8) == 0;
				for (int f : new int[] {-BaseLayout.WALL_F, BaseLayout.WALL_F}) {
					fill(f, f, 0, post ? 2 : 1, r, r, post ? light : alongR);
				}
			}
		}

		// ------------------------------------------------------------------ terminal

		private void terminal() {
			if (!touches(-TERMINAL_F - 2, TERMINAL_F + 2, TERMINAL_R0 - 2, TERMINAL_R1 + 6)) {
				return;
			}
			BlockState glass = Blocks.STAINED_GLASS.pick(DyeColor.LIGHT_BLUE).defaultBlockState();
			int h = TERMINAL_HEIGHT;
			floor(-TERMINAL_F, TERMINAL_F, TERMINAL_R0, TERMINAL_R1, Blocks.POLISHED_DIORITE.defaultBlockState());
			for (int f = -TERMINAL_F; f <= TERMINAL_F; f++) {
				for (int r = TERMINAL_R0; r <= TERMINAL_R1; r++) {
					boolean end = Math.abs(f) == TERMINAL_F;
					boolean wall = end || r == TERMINAL_R0 || r == TERMINAL_R1;
					for (int y = 0; y < h; y++) {
						BlockState s = air;
						if (wall) {
							boolean frame = Math.floorMod(f, 8) == 0 && !end || end && Math.floorMod(r - TERMINAL_R0, 8) == 0 || y == 0 || y >= h - 2;
							s = frame ? white : glass;
						}
						// gate doors to the apron and the entrances on the land side
						if (r == TERMINAL_R0 && y <= 2 && (Math.abs(f + 34) <= 1 || Math.abs(f) <= 1 || Math.abs(f - 34) <= 1)) {
							s = air;
						}
						if (r == TERMINAL_R1 && y <= 2 && (Math.abs(f + 24) <= 2 || Math.abs(f - 24) <= 2 || Math.abs(f) <= 2)) {
							s = air;
						}
						set(f, y, r, s);
					}
					// a roof that rises towards the middle
					int roof = h + Math.max(0, 2 - Math.abs(r - (TERMINAL_R0 + TERMINAL_R1) / 2) / 5);
					for (int y = h; y <= roof; y++) {
						set(f, y, r, y == roof ? (Math.floorMod(f, 8) == 0 ? white : light) : (wall ? white : air));
					}
					if (!wall && Math.floorMod(f, 8) == 4 && Math.floorMod(r, 6) == 2) {
						set(f, roof - 1, r, Blocks.SEA_LANTERN.defaultBlockState());
					}
				}
			}
			// canopy over the entrances, on the land side
			for (int f = -TERMINAL_F + 4; f <= TERMINAL_F - 4; f++) {
				for (int r = TERMINAL_R1 + 1; r <= TERMINAL_R1 + 5; r++) {
					set(f, 4, r, r == TERMINAL_R1 + 5 ? flag : Blocks.QUARTZ_SLAB.defaultBlockState());
				}
				if (Math.floorMod(f, 12) == 6) { // no pillar in the middle of the doorway
					fill(f, f, 0, 3, TERMINAL_R1 + 5, TERMINAL_R1 + 5, Blocks.IRON_BARS.defaultBlockState());
				}
			}
			interior();
		}

		private void interior() {
			// waiting seats by the gates, backs to the hall
			for (int f = -30; f <= 30; f++) {
				if (Math.abs(f + 34) <= 3 || Math.abs(f) <= 3 || Math.abs(f - 34) <= 3) {
					continue;
				}
				for (int r : new int[] {1, 4}) {
					set(f, 0, r, Blocks.QUARTZ_STAIRS.defaultBlockState().setValue(StairBlock.FACING, right));
				}
			}
			// check-in counters near the entrances
			for (int f = -36; f <= -12; f++) {
				if (Math.floorMod(f, 6) == 0) {
					continue;
				}
				set(f, 0, 14, Blocks.SMOOTH_QUARTZ.defaultBlockState());
				if (Math.floorMod(f, 6) == 3) {
					set(f, 1, 14, Blocks.LANTERN.defaultBlockState());
					set(f, 0, 12, Blocks.OAK_STAIRS.defaultBlockState().setValue(StairBlock.FACING, left));
				}
			}
			// the departure board
			for (int f = 10; f <= 22; f++) {
				for (int y = 4; y <= 7; y++) {
					boolean dot = y % 2 == 1 && Math.floorMod(f * 7 + y, 5) < 3;
					set(f, y, 8, dot ? Blocks.PEARLESCENT_FROGLIGHT.defaultBlockState() : black);
				}
			}
			for (int f : new int[] {10, 22}) {
				fill(f, f, 0, 3, 8, 8, Blocks.IRON_BARS.defaultBlockState());
			}
			// baggage belt with a few suitcases
			for (int f = 30; f <= 46; f++) {
				for (int r = 8; r <= 17; r++) {
					boolean ring = f == 30 || f == 46 || r == 8 || r == 17;
					if (ring) {
						floor(f, f, r, r, black);
						if (Math.floorMod(f * 3 + r * 5, 11) == 0) {
							set(f, 0, r, Blocks.CARPET.pick(LIVERIES[Math.floorMod(f + r, LIVERIES.length)]).defaultBlockState());
						}
					}
				}
			}
			fill(33, 43, 0, 0, 12, 13, Blocks.POLISHED_ANDESITE.defaultBlockState());
			// a café in the west wing
			for (int f = -48; f <= -40; f += 4) {
				for (int r = 3; r <= 11; r += 4) {
					set(f, 0, r, Blocks.OAK_FENCE.defaultBlockState());
					set(f, 1, r, Blocks.OAK_PRESSURE_PLATE.defaultBlockState());
					set(f - 1, 0, r, Blocks.OAK_STAIRS.defaultBlockState().setValue(StairBlock.FACING, facing.getOpposite()));
					set(f + 1, 0, r, Blocks.OAK_STAIRS.defaultBlockState().setValue(StairBlock.FACING, facing));
				}
			}
			for (int f = -49; f <= -39; f++) {
				set(f, 0, TERMINAL_R1 - 2, f % 3 == 0 ? Blocks.SMOKER.defaultBlockState() : Blocks.BARREL.defaultBlockState());
				set(f, 1, TERMINAL_R1 - 2, f % 4 == 0 ? Blocks.CAKE.defaultBlockState() : air);
			}
			chest(-50, 0, TERMINAL_R1 - 2, left, SiteLoot.SHOP);
			// shops and offices in the east wing
			for (int f = 40; f <= 50; f++) {
				set(f, 0, TERMINAL_R1 - 2, Blocks.BOOKSHELF.defaultBlockState());
				set(f, 1, TERMINAL_R1 - 2, Math.floorMod(f, 3) == 0 ? Blocks.BOOKSHELF.defaultBlockState() : air);
			}
			chest(50, 0, 2, facing.getOpposite(), SiteLoot.SHOP);
			chest(50, 0, 4, facing.getOpposite(), SiteLoot.OFFICE);
			// plants
			for (int f : new int[] {-20, -4, 4, 20}) {
				set(f, 0, 18, Blocks.FLOWER_POT.defaultBlockState());
				set(f, 0, TERMINAL_R0 + 2, Blocks.AZALEA_LEAVES.defaultBlockState().setValue(LeavesBlock.PERSISTENT, true));
			}
		}

		// ------------------------------------------------------------------ airliners

		/**
		 * A passenger plane 30 long with a 27 block wingspan, its nose towards the terminal (+r). Stairs lead up to its front door;
		 * inside are two rows of seats and a chest at the back. (cf, cr) is the middle of the fuselage.
		 */
		private void airliner(int cf, int cr, DyeColor livery, int number) {
			if (!touches(cf - 15, cf + 15, cr - 16, cr + 16)) {
				return;
			}
			BlockState hull = Blocks.CONCRETE.pick(DyeColor.WHITE).defaultBlockState();
			BlockState stripe = concrete(livery);
			// white like the hull: grey wings vanish against the grey apron
			BlockState wing = hull;
			BlockState window = Blocks.STAINED_GLASS.pick(DyeColor.BLUE).defaultBlockState();
			// fuselage: a tube from the tail (dr -14) to the nose (dr 14), floor at y 2
			for (int dr = -14; dr <= 14; dr++) {
				int half = dr >= 14 ? 0 : dr >= 12 ? 1 : 2;
				int bottom = dr <= -11 ? 2 + (-10 - dr) / 2 + 1 : 2;
				int top = dr >= 13 ? 5 : 6;
				for (int df = -half; df <= half; df++) {
					for (int y = bottom; y <= top; y++) {
						boolean corner = Math.abs(df) == 2 && (y == 2 || y == 6);
						if (corner) {
							continue;
						}
						boolean shell = y == bottom || y == top || Math.abs(df) == half || Math.abs(df) == 2 || dr <= -12 || dr >= 11;
						BlockState s = air;
						if (shell) {
							s = hull;
							if (y == 3 && Math.abs(df) == half) {
								s = stripe;
							}
							if (y == 4 && Math.abs(df) == 2 && Math.floorMod(dr, 2) == 0 && dr > -10 && dr < 10) {
								s = window;
							}
							if (dr >= 11 && dr <= 12 && y == 5) {
								s = Blocks.STAINED_GLASS.pick(DyeColor.BLACK).defaultBlockState(); // cockpit
							}
						}
						set(cf + df, y, cr + dr, s);
					}
				}
			}
			// wings, swept back, with two engines
			for (int a = 3; a <= 13; a++) {
				int front = 3 - (a - 3) / 2;
				int chord = Math.max(2, 7 - a / 2);
				for (int side : new int[] {-1, 1}) {
					for (int dr = front - chord; dr <= front; dr++) {
						set(cf + side * a, 3, cr + dr, a == 13 ? stripe : wing);
					}
					if (a == 6 || a == 7) {
						for (int dr = front - 1; dr <= front + 2; dr++) {
							set(cf + side * a, 2, cr + dr, dr == front + 2 ? black : Blocks.CONCRETE.pick(DyeColor.GRAY).defaultBlockState());
						}
					}
				}
			}
			// tail fin and tail planes
			for (int y = 7; y <= 11; y++) {
				for (int dr = -14; dr <= -10 - (y - 7) / 2; dr++) {
					if (dr >= -14 + (y - 7) / 2) {
						set(cf, y, cr + dr, y >= 8 ? stripe : hull);
					}
				}
			}
			for (int a = 2; a <= 6; a++) {
				for (int dr = -13; dr <= -11 - (a - 2) / 2; dr++) {
					set(cf - a, 5, cr + dr, wing);
					set(cf + a, 5, cr + dr, wing);
				}
			}
			// landing gear
			fill(cf, cf, 0, 1, cr + 9, cr + 9, Blocks.IRON_BARS.defaultBlockState());
			set(cf, 0, cr + 9, black);
			for (int side : new int[] {-2, 2}) {
				fill(cf + side, cf + side, 0, 1, cr - 1, cr - 1, Blocks.IRON_BARS.defaultBlockState());
				set(cf + side, 0, cr - 1, black);
			}
			// cabin: seats left and right of the aisle, lamps in the ceiling
			for (int dr = -9; dr <= 7; dr += 2) {
				for (int df : new int[] {-1, 1}) {
					set(cf + df, 3, cr + dr, Blocks.BIRCH_STAIRS.defaultBlockState().setValue(StairBlock.FACING, left));
				}
			}
			for (int dr = -8; dr <= 8; dr += 4) {
				set(cf, 6, cr + dr, Blocks.SEA_LANTERN.defaultBlockState());
			}
			chest(cf, 3, cr - 11, right, SiteLoot.HOME);
			// the front door on the left side of the picture, with stairs down to the apron
			for (int y = 3; y <= 4; y++) {
				set(cf - 2, y, cr + 9, air);
			}
			for (int step = 0; step <= 2; step++) {
				int df = -3 - step;
				set(cf + df, 2 - step, cr + 9, Blocks.STONE_BRICK_STAIRS.defaultBlockState().setValue(StairBlock.FACING, facing));
				fill(cf + df, cf + df, 0, 1 - step, cr + 9, cr + 9, light);
			}
			// wheel chocks and the number of the gate on the ground
			for (int k = 0; k <= number; k++) {
				floor(cf - 4 - 2 * k, cf - 4 - 2 * k, TERMINAL_R0 - 3, TERMINAL_R0 - 2, yellow);
			}
		}

		// ------------------------------------------------------------------ control tower, cargo, trucks

		private void airportControlTower() {
			int cr = 4;
			if (!touches(TOWER_F - 6, TOWER_F + 6, cr - 6, cr + 6)) {
				return;
			}
			for (int df = -2; df <= 2; df++) {
				for (int dr = -2; dr <= 2; dr++) {
					if (Math.abs(df) != 2 && Math.abs(dr) != 2) {
						continue;
					}
					boolean corner = Math.abs(df) == 2 && Math.abs(dr) == 2;
					for (int y = 0; y <= 22; y++) {
						BlockState s = corner ? light : white;
						if (dr == 2 && df == 0 && y <= 1) {
							s = air;
						}
						set(TOWER_F + df, y, cr + dr, s);
					}
				}
			}
			for (int y = 0; y <= 23; y++) {
				set(TOWER_F - 1, y, cr, Blocks.LADDER.defaultBlockState().setValue(net.minecraft.world.level.block.LadderBlock.FACING, facing));
			}
			for (int df = -4; df <= 4; df++) {
				for (int dr = -4; dr <= 4; dr++) {
					if (!(df == -1 && dr == 0)) {
						set(TOWER_F + df, 23, cr + dr, light);
					}
					if (Math.abs(df) == 4 || Math.abs(dr) == 4) {
						boolean corner = Math.abs(df) == 4 && Math.abs(dr) == 4;
						for (int y = 24; y <= 26; y++) {
							set(TOWER_F + df, y, cr + dr, corner ? light : Blocks.STAINED_GLASS.pick(DyeColor.CYAN).defaultBlockState());
						}
					}
				}
			}
			for (int df = -5; df <= 5; df++) {
				for (int dr = -5; dr <= 5; dr++) {
					set(TOWER_F + df, 27, cr + dr, Math.abs(df) == 5 || Math.abs(dr) == 5 ? flag : light);
				}
			}
			set(TOWER_F, 26, cr, Blocks.SEA_LANTERN.defaultBlockState());
			for (int y = 28; y <= 32; y++) {
				set(TOWER_F, y, cr, y == 32 ? Blocks.REDSTONE_TORCH.defaultBlockState() : Blocks.IRON_BARS.defaultBlockState());
			}
			set(TOWER_F - 2, 24, cr + 2, Blocks.LECTERN.defaultBlockState());
			chest(TOWER_F + 2, 24, cr + 2, left, SiteLoot.OFFICE);
		}

		/** The freight hangar, open towards the apron, with containers and a C-130 in front. */
		private void cargo() {
			int back = 16;
			int front = -12;
			if (!touches(CARGO_F0, CARGO_F1, -50, back)) {
				return;
			}
			for (int f = CARGO_F0; f <= CARGO_F1; f++) {
				for (int r = front; r <= back; r++) {
					boolean end = f == CARGO_F0 || f == CARGO_F1;
					for (int y = 0; y <= 8; y++) {
						if (end || r == back || r == front && y >= 7) {
							set(f, y, r, y == 4 ? flag : light);
						}
					}
					set(f, 9, r, gray);
					if (!end && Math.floorMod(f - CARGO_F0, 8) == 4 && (r == -6 || r == 4)) {
						set(f, 9, r, Blocks.SEA_LANTERN.defaultBlockState());
					}
					floor(f, f, r, r, gray);
				}
			}
			for (int f = CARGO_F0 + 3; f <= CARGO_F1 - 5; f += 7) {
				container(f, 9, LIVERIES[Math.floorMod(f, LIVERIES.length)]);
				if (Math.floorMod(f, 2) == 0) {
					container(f, 3, LIVERIES[Math.floorMod(f / 7, LIVERIES.length)]);
				}
			}
			chest(CARGO_F0 + 2, 0, back - 1, facing, SiteLoot.WAREHOUSE);
			chest(CARGO_F1 - 2, 0, back - 1, facing.getOpposite(), SiteLoot.WAREHOUSE);
			park(ModEntities.TRANSPORT_PLANE, 90, -32, facing.getOpposite().toYRot());
		}

		/** A shipping container: 5 long, 3 wide, 3 high. */
		private void container(int f, int r, DyeColor color) {
			BlockState side = concrete(color);
			for (int df = 0; df < 5; df++) {
				for (int dr = 0; dr < 3; dr++) {
					for (int y = 0; y < 3; y++) {
						set(f + df, y, r + dr, df == 0 || df == 4 ? Blocks.CONCRETE.pick(DyeColor.GRAY).defaultBlockState() : side);
					}
				}
			}
		}

		private void fuelTruck(int f, int r) {
			if (!touches(f - 5, f + 5, r - 2, r + 2)) {
				return;
			}
			for (int df = -4; df <= 4; df++) {
				for (int dr = -1; dr <= 1; dr++) {
					set(f + df, 1, r + dr, df >= 2 ? Blocks.CONCRETE.pick(DyeColor.ORANGE).defaultBlockState() : black);
					if (df <= 0) {
						set(f + df, 2, r + dr, white);
						if (dr == 0) {
							set(f + df, 3, r, white);
						}
					}
					if (df >= 3) {
						set(f + df, 2, r + dr, Blocks.STAINED_GLASS.pick(DyeColor.BLACK).defaultBlockState());
					}
				}
			}
			for (int df : new int[] {-3, 3}) {
				for (int dr : new int[] {-1, 1}) {
					set(f + df, 0, r + dr, Blocks.CONCRETE.pick(DyeColor.BLACK).defaultBlockState());
				}
			}
		}

		// ------------------------------------------------------------------ land side

		private void landSide() {
			// parked cars in the lots
			for (int f = -88; f <= 88; f += 4) {
				if (Math.abs(f) < 12) {
					continue;
				}
				for (int r : new int[] {41, 51}) {
					long hash = seed + f * 341873128712L + r * 132897987541L;
					if (Math.floorMod(hash >>> 7, 3L) != 0) {
						car(f + 1, r, LIVERIES[(int) Math.floorMod(hash >>> 11, (long) LIVERIES.length)]);
					}
				}
			}
			// lamps along the road, trees at both ends
			for (int f = -108; f <= 108; f += 18) {
				if (Math.abs(f) > 4) {
					fill(f, f, 0, 3, 38, 38, Blocks.IRON_BARS.defaultBlockState());
					set(f, 4, 38, Blocks.LANTERN.defaultBlockState());
				}
			}
			for (int f = -110; f <= -96; f += 7) {
				for (int r = 42; r <= 60; r += 9) {
					tree(f, r);
					tree(-f, r);
				}
			}
			// flags in front of the main entrance
			for (int f : new int[] {-8, -5, 5, 8}) {
				fill(f, f, 0, 7, 40, 40, Blocks.IRON_BARS.defaultBlockState());
				set(f, 8, 40, Blocks.BANNER.pick(LIVERIES[Math.floorMod(f, LIVERIES.length)]).defaultBlockState());
			}
		}

		private void car(int f, int r, DyeColor color) {
			if (!touches(f - 1, f + 1, r, r + 4)) {
				return;
			}
			BlockState body = concrete(color);
			for (int dr = 0; dr <= 3; dr++) {
				for (int df = 0; df <= 1; df++) {
					set(f + df, 0, r + dr, dr == 1 || dr == 2 ? body : Blocks.CONCRETE.pick(DyeColor.BLACK).defaultBlockState());
					if (dr == 1 || dr == 2) {
						set(f + df, 1, r + dr, Blocks.STAINED_GLASS.pick(DyeColor.LIGHT_GRAY).defaultBlockState());
					}
				}
			}
		}

		private void tree(int f, int r) {
			if (!touches(f - 2, f + 2, r - 2, r + 2)) {
				return;
			}
			BlockState leaves = Blocks.OAK_LEAVES.defaultBlockState().setValue(LeavesBlock.PERSISTENT, true);
			for (int df = -2; df <= 2; df++) {
				for (int dr = -2; dr <= 2; dr++) {
					for (int y = 3; y <= 5; y++) {
						if (Math.abs(df) + Math.abs(dr) + Math.abs(y - 4) <= 3) {
							set(f + df, y, r + dr, leaves);
						}
					}
				}
			}
			fill(f, f, 0, 3, r, r, Blocks.OAK_LOG.defaultBlockState());
		}
	}
}
