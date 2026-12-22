package de.militarymod.structure;

import de.militarymod.entity.ModEntities;
import de.militarymod.team.Team;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.item.DyeColor;
import net.minecraft.world.level.WorldGenLevel;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.LadderBlock;
import net.minecraft.world.level.block.LanternBlock;
import net.minecraft.world.level.block.StairBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.structure.BoundingBox;

/**
 * A civil harbour of the Militärwelt: a stone quay with cranes, a container yard, warehouses, a harbour office and fuel tanks;
 * in the water a freighter one can walk on, two wooden piers with speedboats, and a mole with a lighthouse.
 *
 * <p>The frame: the origin is the middle of the quay edge, one above the ground; f runs along the quay and +r towards the sea.
 * The map flattens the ground behind the quay and makes the basin in front of it 13 blocks deep.
 */
public final class HarborBuilder {
	private HarborBuilder() {}

	/** y of the bottom of the basin, relative to the origin. */
	static final int BED = -15;
	/** y of the top water block. */
	static final int WATER = -2;

	private static final DyeColor[] CARGO = {DyeColor.RED, DyeColor.BLUE, DyeColor.GREEN, DyeColor.ORANGE, DyeColor.WHITE, DyeColor.CYAN,
		DyeColor.BROWN, DyeColor.LIGHT_BLUE};

	/** Builds the part of the harbour that lies in {@code chunkBB}. */
	public static void build(WorldGenLevel level, BoundingBox chunkBB, BlockPos origin, Direction facing, long seed) {
		new HarborSite(level, chunkBB, origin, facing, seed).build();
	}

	private static final class HarborSite extends BaseBuilder.Site {
		private static final int HALF = 76;
		private static final int LAND = 74;
		private final long seed;

		HarborSite(WorldGenLevel level, BoundingBox box, BlockPos origin, Direction facing, long seed) {
			super(level, box, origin, facing, Team.BLUE);
			this.seed = seed;
		}

		private DyeColor cargo(int a, int b) {
			return CARGO[(int) Math.floorMod(seed + noise(a, b, 21), (long) CARGO.length)];
		}

		@Override
		void build() {
			ground();
			containerYard();
			warehouse(16, 42);
			warehouse(48, 74);
			office();
			tank(-30, -58, 5, 7);
			tank(-16, -58, 5, 7);
			truck(-52, -36, DyeColor.RED);
			truck(-2, -36, DyeColor.BLUE);
			truck(34, -36, DyeColor.GREEN);
			crane(-44);
			crane(-6);
			freighter(-24, 11);
			pier(34);
			pier(54);
			mole();
			boats();
		}

		// ------------------------------------------------------------------ ground

		@Override
		BlockState floorBlock(int f, int r) {
			if (r >= -6) {
				return r == -2 ? yellow : Blocks.STONE_BRICKS.defaultBlockState();
			}
			if (r >= -32) {
				return Blocks.SMOOTH_STONE.defaultBlockState();
			}
			if (r >= -40) {
				return r == -36 && Math.floorMod(f, 8) < 4 ? white : gray;
			}
			int n = noise(f, r, 1) % 100;
			return n < 60 ? Blocks.POLISHED_ANDESITE.defaultBlockState() : n < 85 ? Blocks.ANDESITE.defaultBlockState() : Blocks.GRAVEL.defaultBlockState();
		}

		/** Clears and paves the land side and walls in its edges, so that no raw soil shows towards the water. */
		private void ground() {
			for (int f = -HALF; f <= HALF; f++) {
				for (int r = -LAND; r <= 0; r++) {
					if (!touches(f, f, r, r)) {
						continue;
					}
					for (int y = 0; y <= 30; y++) {
						BlockPos p = at(f, y, r);
						if (box.isInside(p) && !level.getBlockState(p).isAir()) {
							level.setBlock(p, air, 2);
						}
					}
					set(f, -1, r, floorBlock(f, r));
					if (r == 0 || Math.abs(f) == HALF) {
						fill(f, f, BED, -2, r, r, Blocks.STONE_BRICKS.defaultBlockState());
					}
				}
			}
			for (int f = -HALF + 4; f <= HALF - 4; f += 8) {
				set(f, 0, -1, Blocks.COBBLESTONE_WALL.defaultBlockState()); // bollards
			}
			for (int f = -HALF + 8; f <= HALF - 8; f += 24) {
				lampPost(f, -7);
				lampPost(f, -41);
			}
		}

		private void lampPost(int f, int r) {
			fill(f, f, 0, 4, r, r, Blocks.IRON_BARS.defaultBlockState());
			set(f, 5, r, Blocks.SEA_LANTERN.defaultBlockState());
		}

		// ------------------------------------------------------------------ land side

		/** A shipping container, 6 long (along f), 3 wide, 3 high. */
		private void container(int f, int y, int r, DyeColor color) {
			BlockState side = concrete(color);
			BlockState end = Blocks.DYED_TERRACOTTA.pick(color).defaultBlockState();
			for (int df = 0; df < 6; df++) {
				for (int dr = 0; dr < 3; dr++) {
					for (int dy = 0; dy < 3; dy++) {
						set(f + df, y + dy, r + dr, df == 0 || df == 5 ? end : side);
					}
				}
			}
		}

		private void containerYard() {
			if (!touches(-68, 6, -30, -10)) {
				return;
			}
			for (int f = -68; f <= 0; f += 8) {
				for (int r = -28; r <= -13; r += 5) {
					int n = noise(f, r, 3) % 8;
					int high = n == 0 ? 0 : n < 4 ? 1 : n < 7 ? 2 : 3;
					for (int k = 0; k < high; k++) {
						container(f, k * 3, r, cargo(f + k, r));
					}
				}
			}
			// one container stands open, with something left in it
			for (int df = 0; df < 6; df++) {
				for (int dr = 0; dr < 3; dr++) {
					set(8 + df, 3, -22 + dr, concrete(DyeColor.GREEN));
					if (dr != 1) {
						fill(8 + df, 8 + df, 0, 2, -22 + dr, -22 + dr, concrete(DyeColor.GREEN));
					} else {
						fill(8 + df, 8 + df, 0, 2, -21, -21, df == 5 ? concrete(DyeColor.GREEN) : air);
					}
				}
			}
			chest(12, 0, -21, facing.getOpposite(), SiteLoot.WAREHOUSE);
		}

		/** A warehouse with a gable roof, its big door towards the quay. */
		private void warehouse(int f0, int f1) {
			int r0 = -31;
			int r1 = -10;
			if (!touches(f0, f1, r0, r1)) {
				return;
			}
			BlockState wall = Blocks.BRICKS.defaultBlockState();
			int mid = (f0 + f1) / 2;
			int half = (f1 - f0) / 2;
			floor(f0, f1, r0, r1, Blocks.SPRUCE_PLANKS.defaultBlockState());
			for (int f = f0; f <= f1; f++) {
				int rise = (half - Math.abs(f - mid)) / 2;
				for (int r = r0; r <= r1; r++) {
					boolean end = r == r0 || r == r1;
					boolean side = f == f0 || f == f1;
					for (int y = 0; y < 7 + rise; y++) {
						BlockState s = air;
						if (side && y < 7 || end) {
							s = wall;
							if (y == 4 && Math.floorMod(f + r, 5) == 0) {
								s = Blocks.GLASS.defaultBlockState();
							}
						}
						if (r == r1 && Math.abs(f - mid) <= 3 && y <= 4) {
							s = air; // the big door
						}
						set(f, y, r, s);
					}
					set(f, 7 + rise, r, Blocks.DEEPSLATE_TILES.defaultBlockState());
				}
			}
			for (int r = r0 + 4; r <= r1 - 4; r += 6) {
				set(mid, 6 + half / 2, r, Blocks.LANTERN.defaultBlockState().setValue(LanternBlock.HANGING, true));
				for (int f : new int[] {f0 + 3, f1 - 3}) {
					set(f, 0, r, Blocks.BARREL.defaultBlockState());
					set(f, 1, r, Blocks.BARREL.defaultBlockState());
					set(f, 0, r + 1, Blocks.HAY_BLOCK.defaultBlockState());
				}
			}
			chest(f0 + 2, 0, r0 + 1, right, SiteLoot.WAREHOUSE);
			chest(f1 - 2, 0, r0 + 1, right, SiteLoot.WAREHOUSE);
		}

		/** The harbour office: two floors and a glass lookout on top. */
		private void office() {
			int f0 = -72;
			int f1 = -60;
			int r0 = -60;
			int r1 = -46;
			if (!touches(f0, f1, r0, r1)) {
				return;
			}
			BlockState wall = concrete(DyeColor.WHITE);
			for (int f = f0; f <= f1; f++) {
				for (int r = r0; r <= r1; r++) {
					boolean edge = f == f0 || f == f1 || r == r0 || r == r1;
					for (int y = 0; y <= 9; y++) {
						BlockState s = edge ? wall : air;
						if (edge && (y == 2 || y == 7) && Math.floorMod(f + r, 3) != 0) {
							s = Blocks.STAINED_GLASS.pick(DyeColor.LIGHT_BLUE).defaultBlockState();
						}
						if (r == r1 && f == -66 && y <= 1) {
							s = air;
						}
						if (y == 4 && !edge) {
							s = Blocks.SPRUCE_PLANKS.defaultBlockState();
						}
						set(f, y, r, s);
					}
					set(f, 10, r, edge ? concrete(DyeColor.RED) : gray);
				}
			}
			for (int f = f0 + 3; f <= f1 - 3; f++) {
				for (int r = r0 + 3; r <= r1 - 3; r++) {
					boolean edge = f == f0 + 3 || f == f1 - 3 || r == r0 + 3 || r == r1 - 3;
					for (int y = 11; y <= 13; y++) {
						set(f, y, r, edge ? Blocks.STAINED_GLASS.pick(DyeColor.CYAN).defaultBlockState() : air);
					}
					set(f, 14, r, concrete(DyeColor.RED));
				}
			}
			BlockState ladder = Blocks.LADDER.defaultBlockState().setValue(LadderBlock.FACING, facing);
			for (int y = 0; y <= 11; y++) {
				set(f0 + 4, y, -53, ladder);
				set(f0 + 3, y, -53, wall);
			}
			set(-66, 3, -53, Blocks.LANTERN.defaultBlockState().setValue(LanternBlock.HANGING, true));
			set(-66, 8, -53, Blocks.LANTERN.defaultBlockState().setValue(LanternBlock.HANGING, true));
			set(-63, 5, r0 + 1, Blocks.CARTOGRAPHY_TABLE.defaultBlockState());
			set(-64, 5, r0 + 1, Blocks.LECTERN.defaultBlockState());
			chest(-62, 5, r0 + 1, right, SiteLoot.OFFICE);
			chest(-70, 0, r0 + 1, right, SiteLoot.OFFICE);
		}

		private void truck(int f, int r, DyeColor color) {
			if (!touches(f - 1, f + 10, r - 1, r + 1)) {
				return;
			}
			for (int dr = -1; dr <= 1; dr++) {
				for (int df = 0; df <= 9; df++) {
					set(f + df, 1, r + dr, gray);
				}
				for (int df = 7; df <= 9; df++) {
					set(f + df, 2, r + dr, concrete(color));
					set(f + df, 3, r + dr, df == 9 ? Blocks.STAINED_GLASS.pick(DyeColor.BLACK).defaultBlockState() : concrete(color));
				}
				for (int df = 0; df <= 5; df++) {
					fill(f + df, f + df, 2, 3, r + dr, r + dr, concrete(cargo(f, r)));
				}
				if (dr != 0) {
					for (int df : new int[] {1, 4, 8}) {
						set(f + df, 0, r + dr, black);
					}
				}
			}
		}

		/** A portal crane on the quay whose boom reaches out over the water, a container hanging from it. */
		private void crane(int cf) {
			if (!touches(cf - 4, cf + 4, -12, 20)) {
				return;
			}
			BlockState steel = concrete(DyeColor.YELLOW);
			for (int df : new int[] {-4, 4}) {
				for (int r : new int[] {-9, -1}) {
					fill(cf + df, cf + df, 0, 18, r, r, steel);
					floor(cf + df, cf + df, r, r, black);
				}
				fill(cf + df, cf + df, 18, 18, -9, -1, steel);
			}
			fill(cf - 4, cf + 4, 18, 18, -9, -9, steel);
			fill(cf - 4, cf + 4, 18, 18, -1, -1, steel);
			for (int r = -12; r <= 18; r++) {
				set(cf - 1, 19, r, steel);
				set(cf + 1, 19, r, steel);
				set(cf - 1, 20, r, Blocks.IRON_BARS.defaultBlockState());
				set(cf + 1, 20, r, Blocks.IRON_BARS.defaultBlockState());
				if (Math.floorMod(r, 4) == 0) {
					set(cf, 19, r, steel);
				}
			}
			fill(cf - 1, cf + 1, 19, 21, -12, -10, gray); // counterweight
			// driver's cab
			for (int f = cf - 1; f <= cf + 1; f++) {
				for (int r = -3; r <= -1; r++) {
					set(f, 15, r, steel);
					set(f, 16, r, Blocks.STAINED_GLASS.pick(DyeColor.LIGHT_BLUE).defaultBlockState());
					set(f, 17, r, steel);
				}
			}
			// trolley, cable and load
			fill(cf - 1, cf + 1, 18, 18, 8, 10, black);
			fill(cf, cf, 13, 17, 9, 9, Blocks.IRON_CHAIN.defaultBlockState());
			container(cf - 3, 10, 8, cargo(cf, 9));
			set(cf, 22, -10, Blocks.REDSTONE_BLOCK.defaultBlockState());
		}

		// ------------------------------------------------------------------ freighter

		private static int freighterHalf(int df) {
			if (df > 22) {
				return Math.max(0, 7 - (df - 22) * 7 / 15);
			}
			return df < -34 ? 5 : 7;
		}

		/** A freighter 74 long and 15 wide, moored along the quay, bow towards +f: hold, deck cargo and a bridge at the stern. */
		private void freighter(int cf, int cr) {
			if (!touches(cf - 38, cf + 38, cr - 8, cr + 8)) {
				return;
			}
			int keel = -5;
			int deck = 1;
			BlockState red = Blocks.DYED_TERRACOTTA.pick(DyeColor.RED).defaultBlockState();
			BlockState dark = concrete(DyeColor.BLACK);
			BlockState planks = Blocks.SPRUCE_PLANKS.defaultBlockState();
			for (int df = -37; df <= 37; df++) {
				int half = freighterHalf(df);
				for (int dr = -half; dr <= half; dr++) {
					boolean edge = Math.abs(dr) == half || df == -37 || Math.abs(dr) > freighterHalf(df + 1) || Math.abs(dr) > freighterHalf(df - 1);
					for (int y = keel; y <= deck; y++) {
						// the hull narrows towards the keel
						if (y == keel && Math.abs(dr) >= half - 1 && half > 1) {
							continue;
						}
						BlockState s = air;
						if (y == deck) {
							s = edge ? dark : planks;
						} else if (edge || y <= keel + 1) {
							s = y <= WATER ? red : dark;
						}
						set(cf + df, y, cr + dr, s);
					}
					if (edge) {
						set(cf + df, deck + 1, cr + dr, Blocks.IRON_BARS.defaultBlockState());
					}
				}
			}
			// deck cargo
			for (int df = -20; df <= 14; df += 7) {
				for (int dr = -5; dr <= 2; dr += 4) {
					int high = 1 + noise(df, dr, 5) % 2;
					for (int k = 0; k < high; k++) {
						container(cf + df, deck + 1 + k * 3, cr + dr, cargo(df + k, dr));
					}
				}
			}
			// the superstructure at the stern: two floors and the bridge
			BlockState white = concrete(DyeColor.WHITE);
			for (int df = -35; df <= -25; df++) {
				for (int dr = -5; dr <= 5; dr++) {
					boolean wall = df == -35 || df == -25 || Math.abs(dr) == 5;
					for (int y = deck + 1; y <= deck + 12; y++) {
						BlockState s = wall ? white : air;
						if (y == deck + 4 || y == deck + 8) {
							s = white;
						}
						if (wall && (y == deck + 2 || y == deck + 6) && Math.floorMod(df + dr, 3) == 0) {
							s = Blocks.STAINED_GLASS.pick(DyeColor.LIGHT_BLUE).defaultBlockState();
						}
						if (wall && (y == deck + 10 || y == deck + 11)) {
							s = Blocks.STAINED_GLASS.pick(DyeColor.BLACK).defaultBlockState();
						}
						if (df == -25 && dr == 0 && y <= deck + 2) {
							s = air; // the door
						}
						set(cf + df, y, cr + dr, s);
					}
					set(cf + df, deck + 13, cr + dr, white);
				}
			}
			BlockState ladder = Blocks.LADDER.defaultBlockState().setValue(LadderBlock.FACING, facing);
			for (int y = deck + 1; y <= deck + 9; y++) {
				set(cf - 34, y, cr + 3, ladder);
			}
			for (int y : new int[] {deck + 3, deck + 7, deck + 12}) {
				set(cf - 30, y, cr, Blocks.LANTERN.defaultBlockState().setValue(LanternBlock.HANGING, true));
			}
			set(cf - 27, deck + 9, cr, Blocks.LECTERN.defaultBlockState());
			set(cf - 27, deck + 9, cr - 2, Blocks.CARTOGRAPHY_TABLE.defaultBlockState());
			chest(cf - 27, deck + 9, cr + 2, facing.getOpposite(), SiteLoot.COMMAND);
			// funnel and mast
			fill(cf - 33, cf - 31, deck + 14, deck + 17, cr - 1, cr + 1, concrete(DyeColor.RED));
			fill(cf - 33, cf - 31, deck + 18, deck + 18, cr - 1, cr + 1, dark);
			fill(cf + 26, cf + 26, deck + 1, deck + 10, cr, cr, Blocks.IRON_BARS.defaultBlockState());
			set(cf + 26, deck + 11, cr, Blocks.LANTERN.defaultBlockState());
			// the hold, reached by a hatch with a ladder
			set(cf + 20, deck, cr, air);
			for (int y = keel + 2; y <= deck; y++) {
				set(cf + 20, y, cr, ladder);
				set(cf + 19, y, cr, Blocks.SPRUCE_LOG.defaultBlockState());
			}
			for (int df = -16; df <= 12; df += 4) {
				set(cf + df, keel + 2, cr - 4, Blocks.BARREL.defaultBlockState());
				set(cf + df, keel + 2, cr + 4, Blocks.BARREL.defaultBlockState());
				set(cf + df, deck - 1, cr, Blocks.LANTERN.defaultBlockState().setValue(LanternBlock.HANGING, true));
			}
			chest(cf - 20, keel + 2, cr, facing, SiteLoot.WAREHOUSE);
			// the gangway from the quay
			for (int step = 0; step <= 1; step++) {
				for (int df = 4; df <= 5; df++) {
					set(cf + df, step, 1 + step, Blocks.SPRUCE_STAIRS.defaultBlockState().setValue(StairBlock.FACING, right));
					fill(cf + df, cf + df, step + 1, step + 3, 1 + step, 1 + step, air);
				}
			}
			for (int df = 4; df <= 5; df++) {
				set(cf + df, deck + 1, cr - 7, air);
			}
		}

		// ------------------------------------------------------------------ water

		/** A wooden pier from the quay out into the basin. */
		private void pier(int f0) {
			if (!touches(f0, f0 + 2, 1, 40)) {
				return;
			}
			fill(f0, f0 + 2, -1, -1, 1, 40, Blocks.SPRUCE_PLANKS.defaultBlockState());
			for (int r = 4; r <= 40; r += 6) {
				for (int f : new int[] {f0, f0 + 2}) {
					fill(f, f, BED, -2, r, r, Blocks.SPRUCE_LOG.defaultBlockState());
				}
			}
			for (int r = 10; r <= 40; r += 15) {
				set(f0, 0, r, Blocks.SPRUCE_FENCE.defaultBlockState());
				set(f0, 1, r, Blocks.LANTERN.defaultBlockState());
			}
		}

		/** The mole that shelters the basin, and the lighthouse at its end. */
		private void mole() {
			BlockState stone = Blocks.STONE.defaultBlockState();
			for (int f = 40; f <= HALF; f++) {
				for (int r = 1; r <= 92; r++) {
					boolean arm = f >= HALF - 4 || r >= 88;
					if (!arm || !touches(f, f, r, r)) {
						continue;
					}
					int n = noise(f, r, 9) % 10;
					fill(f, f, BED, -2, r, r, stone);
					set(f, -1, r, n < 4 ? Blocks.COBBLESTONE.defaultBlockState() : n < 7 ? Blocks.ANDESITE.defaultBlockState() : Blocks.STONE_BRICKS.defaultBlockState());
					if ((f == HALF || r == 92) && n < 5) {
						set(f, 0, r, Blocks.COBBLESTONE_WALL.defaultBlockState());
					}
				}
			}
			lighthouse(40, 89);
		}

		private void lighthouse(int cf, int cr) {
			if (!touches(cf - 6, cf + 6, cr - 6, cr + 6)) {
				return;
			}
			for (int df = -5; df <= 5; df++) {
				for (int dr = -5; dr <= 5; dr++) {
					if (df * df + dr * dr <= 30) {
						fill(cf + df, cf + df, BED, -1, cr + dr, cr + dr, Blocks.STONE_BRICKS.defaultBlockState());
					}
				}
			}
			for (int df = -3; df <= 3; df++) {
				for (int dr = -3; dr <= 3; dr++) {
					int d2 = df * df + dr * dr;
					if (d2 > 11) {
						continue;
					}
					boolean shell = d2 > 4;
					for (int y = 0; y <= 17; y++) {
						BlockState s = air;
						if (shell) {
							s = concrete((y / 3) % 2 == 0 ? DyeColor.RED : DyeColor.WHITE);
						}
						if (df == 0 && dr <= -2 && y <= 1) {
							s = air; // the door looks back along the mole
						}
						set(cf + df, y, cr + dr, s);
					}
				}
			}
			for (int y = 0; y <= 18; y++) {
				set(cf, y, cr + 1, Blocks.LADDER.defaultBlockState().setValue(LadderBlock.FACING, left));
				set(cf, y, cr + 2, concrete(DyeColor.GRAY));
			}
			for (int df = -4; df <= 4; df++) {
				for (int dr = -4; dr <= 4; dr++) {
					int d2 = df * df + dr * dr;
					if (d2 <= 18) {
						if (!(df == 0 && dr == 1)) {
							set(cf + df, 18, cr + dr, gray);
						}
						if (d2 > 10) {
							set(cf + df, 19, cr + dr, Blocks.IRON_BARS.defaultBlockState());
						} else if (d2 > 4) {
							fill(cf + df, cf + df, 19, 21, cr + dr, cr + dr, Blocks.GLASS.defaultBlockState());
						}
						if (d2 <= 11) {
							set(cf + df, 22, cr + dr, concrete(DyeColor.RED));
						}
					}
				}
			}
			set(cf, 19, cr, Blocks.SEA_LANTERN.defaultBlockState());
			set(cf, 20, cr, Blocks.SEA_LANTERN.defaultBlockState());
			set(cf, 23, cr, Blocks.END_ROD.defaultBlockState());
		}

		/** Speedboats tied up at the piers, and buoys at the harbour mouth. */
		private void boats() {
			float out = right.toYRot();
			for (int[] spot : new int[][] {{32, 12}, {32, 28}, {39, 20}, {52, 16}, {59, 30}}) {
				BlockPos p = at(spot[0], WATER, spot[1]);
				if (box.isInside(p)) {
					Entity boat = ModEntities.SPEEDBOAT.create(level.getLevel(), EntitySpawnReason.STRUCTURE);
					if (boat != null) {
						boat.snapTo(p.getX() + 0.5, p.getY() + 0.9, p.getZ() + 0.5, out, 0.0F);
						level.addFreshEntity(boat);
					}
				}
			}
			for (int f = -60; f <= 20; f += 20) {
				int r = 96;
				set(f, WATER + 1, r, Blocks.WOOL.pick(Math.floorMod(f, 40) == 0 ? DyeColor.RED : DyeColor.GREEN).defaultBlockState());
				set(f, WATER + 2, r, Blocks.LANTERN.defaultBlockState());
			}
		}
	}
}
