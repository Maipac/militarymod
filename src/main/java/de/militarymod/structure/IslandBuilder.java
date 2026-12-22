package de.militarymod.structure;

import de.militarymod.block.CramBlockEntity;
import de.militarymod.block.LongRadarBlock;
import de.militarymod.block.LongRadarBlockEntity;
import de.militarymod.block.ModBlocks;
import de.militarymod.block.SamSiteBlockEntity;
import de.militarymod.entity.ModEntities;
import de.militarymod.entity.SoldierEntity;
import de.militarymod.team.Team;
import de.militarymod.world.Site;
import de.militarymod.world.WorldLayout;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.WorldGenLevel;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.LadderBlock;
import net.minecraft.world.level.block.LanternBlock;
import net.minecraft.world.level.block.LeavesBlock;
import net.minecraft.world.level.block.StairBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.DoubleBlockHalf;
import net.minecraft.world.level.levelgen.structure.BoundingBox;

/**
 * What stands on an island of the Militärwelt. The land itself (sand, grass, hills) comes from the terrain; this adds palms
 * and, depending on the island, huts with a wreck and a buried chest, a lighthouse, a small fortress or an airstrip. Every
 * island has a jetty with a speedboat.
 *
 * <p>The frame: the origin is the middle of the island, one above sea level ground, f along the island's axis (the runway).
 */
public final class IslandBuilder {
	private IslandBuilder() {}

	/** Builds the part of the island that lies in {@code chunkBB}. */
	public static void build(WorldGenLevel level, BoundingBox chunkBB, WorldLayout layout, Site site, Direction facing) {
		BlockPos origin = new BlockPos(site.x(), WorldLayout.SURFACE_Y + 1, site.z());
		new IslandSite(level, chunkBB, origin, facing, layout, site).build();
	}

	private static final class IslandSite extends BaseBuilder.Site {
		private final WorldLayout layout;
		private final Site site;

		IslandSite(WorldGenLevel level, BoundingBox box, BlockPos origin, Direction facing, WorldLayout layout, Site site) {
			super(level, box, origin, facing, Team.values()[site.team()]);
			this.layout = layout;
			this.site = site;
		}

		/** The first free block above the ground at (f, r), relative to the origin. */
		private int top(int f, int r) {
			BlockPos p = at(f, 0, r);
			return layout.height(p.getX(), p.getZ()) - WorldLayout.SURFACE_Y;
		}

		/** How far inland (f, r) is; negative in the water. */
		private double inland(int f, int r) {
			BlockPos p = at(f, 0, r);
			return layout.inland(site, p.getX(), p.getZ());
		}

		private int hash(int a, int b, int salt) {
			return noise(a, b, salt);
		}

		@Override
		void build() {
			switch (site.variant()) {
				case Site.ISLAND_LIGHTHOUSE -> lighthouseIsland();
				case Site.ISLAND_MILITARY -> fortress();
				case Site.ISLAND_AIRSTRIP -> airstrip();
				default -> tropical();
			}
			jetty();
		}

		// ------------------------------------------------------------------ plants

		/** Palms and undergrowth on all free land, except in the rectangle |f| <= keepF, |r| <= keepR. */
		private void vegetation(int keepF, int keepR, int density) {
			int reach = site.radius() + 8;
			for (int f = -reach; f <= reach; f++) {
				for (int r = -reach; r <= reach; r++) {
					if (!touches(f, f, r, r) || Math.abs(f) <= keepF && Math.abs(r) <= keepR) {
						continue;
					}
					double inland = inland(f, r);
					if (inland < 5.5) {
						continue;
					}
					int n = hash(f, r, 31) % 100;
					int y = top(f, r);
					if (n < 18) {
						set(f, y, r, n < 14 ? Blocks.SHORT_GRASS.defaultBlockState() : n < 16 ? Blocks.FERN.defaultBlockState() : Blocks.POPPY.defaultBlockState());
					} else if (n < 19) {
						set(f, y, r, Blocks.JUNGLE_LEAVES.defaultBlockState().setValue(LeavesBlock.PERSISTENT, true));
					}
				}
			}
			// palms on a loose grid; their crowns reach across chunks, so every chunk draws all that touch it
			for (int gf = -reach; gf <= reach; gf += 9) {
				for (int gr = -reach; gr <= reach; gr += 9) {
					int n = hash(gf, gr, 32);
					int f = gf + n % 5 - 2;
					int r = gr + (n >> 4) % 5 - 2;
					if ((n >> 8) % 100 >= density || Math.abs(f) <= keepF + 4 && Math.abs(r) <= keepR + 4 || !touches(f - 6, f + 6, r - 6, r + 6)
						|| inland(f, r) < 2.0) {
						continue;
					}
					palm(f, r, n >> 12);
				}
			}
		}

		private void palm(int f, int r, int variant) {
			int y = top(f, r);
			int height = 5 + variant % 4;
			int leanF = (variant >> 3) % 3 - 1;
			int leanR = (variant >> 5) % 3 - 1;
			int cf = f;
			int cr = r;
			BlockState log = Blocks.JUNGLE_LOG.defaultBlockState();
			for (int k = 0; k < height; k++) {
				if (k == height / 2) {
					cf += leanF;
					cr += leanR;
					set(cf, y + k - 1, cr, log);
				}
				set(cf, y + k, cr, log);
			}
			BlockState leaves = Blocks.JUNGLE_LEAVES.defaultBlockState().setValue(LeavesBlock.PERSISTENT, true);
			int crown = y + height;
			set(cf, crown, cr, leaves);
			set(cf, crown + 1, cr, leaves);
			for (int[] dir : new int[][] {{1, 0}, {-1, 0}, {0, 1}, {0, -1}}) {
				for (int k = 1; k <= 4; k++) {
					int drop = k <= 2 ? 0 : k == 3 ? -1 : -2;
					set(cf + dir[0] * k, crown + drop, cr + dir[1] * k, leaves);
					if (k <= 2) {
						set(cf + dir[0] * k + dir[1], crown, cr + dir[1] * k + dir[0], leaves);
					}
				}
			}
			for (int[] dir : new int[][] {{1, 1}, {-1, -1}, {1, -1}, {-1, 1}}) {
				set(cf + dir[0], crown, cr + dir[1], leaves);
				set(cf + dir[0] * 2, crown - 1, cr + dir[1] * 2, leaves);
			}
		}

		/** Clears plants and levels a building plot to the height {@code y} (first free block). */
		private void plot(int f0, int f1, int r0, int r1, int y, BlockState floor) {
			fill(f0, f1, y, y + 8, r0, r1, air);
			fill(f0, f1, y - 3, y - 2, r0, r1, Blocks.DIRT.defaultBlockState());
			fill(f0, f1, y - 1, y - 1, r0, r1, floor);
		}

		// ------------------------------------------------------------------ the different islands

		private void tropical() {
			vegetation(0, 0, 62);
			int reach = site.radius() / 3;
			hut(-reach, reach / 2, 0);
			hut(reach / 2, -reach, 1);
			wreck(site.radius() / 2, -(site.radius() / 4));
			// buried treasure: a cross of red sand marks the spot
			int f = -(site.radius() / 4);
			int r = -(site.radius() / 3);
			if (touches(f - 2, f + 2, r - 2, r + 2)) {
				int y = top(f, r);
				for (int k = -2; k <= 2; k++) {
					set(f + k, y, r + k, air);
					set(f + k, y - 1, r + k, Blocks.RED_SAND.defaultBlockState());
					set(f + k, y - 1, r - k, Blocks.RED_SAND.defaultBlockState());
				}
				chest(f, y - 3, r, facing, SiteLoot.MILITARY);
			}
		}

		private void hut(int cf, int cr, int number) {
			if (!touches(cf - 5, cf + 5, cr - 5, cr + 5)) {
				return;
			}
			int y = top(cf, cr);
			plot(cf - 4, cf + 4, cr - 4, cr + 4, y, Blocks.SAND.defaultBlockState());
			BlockState wall = Blocks.BAMBOO_PLANKS.defaultBlockState();
			BlockState post = Blocks.STRIPPED_JUNGLE_LOG.defaultBlockState();
			for (int df = -3; df <= 3; df++) {
				for (int dr = -3; dr <= 3; dr++) {
					boolean edge = Math.abs(df) == 3 || Math.abs(dr) == 3;
					set(cf + df, y - 1, cr + dr, Blocks.JUNGLE_PLANKS.defaultBlockState());
					for (int dy = 0; dy <= 2; dy++) {
						BlockState s = air;
						if (edge) {
							s = Math.abs(df) == 3 && Math.abs(dr) == 3 ? post : wall;
							if (dy == 1 && (df == 0 || dr == 0)) {
								s = air; // windows
							}
							if (dr == -3 && df == 0 && dy <= 1) {
								s = air; // the door
							}
						}
						set(cf + df, y + dy, cr + dr, s);
					}
				}
			}
			for (int k = 0; k <= 4; k++) {
				for (int df = -4 + k; df <= 4 - k; df++) {
					for (int dr = -4 + k; dr <= 4 - k; dr++) {
						if (Math.max(Math.abs(df), Math.abs(dr)) == 4 - k) {
							set(cf + df, y + 3 + k, cr + dr, Blocks.HAY_BLOCK.defaultBlockState());
						}
					}
				}
			}
			set(cf, y + 6, cr, Blocks.LANTERN.defaultBlockState().setValue(LanternBlock.HANGING, true));
			set(cf - 2, y, cr + 2, number == 0 ? Blocks.CRAFTING_TABLE.defaultBlockState() : Blocks.BARREL.defaultBlockState());
			chest(cf + 2, y, cr + 2, left, number == 0 ? SiteLoot.HOME : SiteLoot.SHOP);
		}

		/** An old wooden ship run aground, broken in two. */
		private void wreck(int cf, int cr) {
			if (!touches(cf - 10, cf + 10, cr - 5, cr + 5)) {
				return;
			}
			int y = top(cf, cr);
			BlockState planks = Blocks.DARK_OAK_PLANKS.defaultBlockState();
			fill(cf - 10, cf + 10, y, y + 7, cr - 4, cr + 4, air);
			for (int df = -9; df <= 9; df++) {
				if (df == 1 || df == 2) {
					continue;
				}
				int half = Math.abs(df) > 6 ? 2 : 3;
				for (int dr = -half; dr <= half; dr++) {
					set(cf + df, y - 1, cr + dr, planks);
					boolean side = Math.abs(dr) == half || Math.abs(df) == 9;
					if (side) {
						for (int dy = 0; dy <= (hash(df, dr, 41) % 3); dy++) {
							set(cf + df, y + dy, cr + dr, planks);
						}
					}
				}
			}
			fill(cf - 3, cf - 3, y, y + 6, cr, cr, Blocks.DARK_OAK_LOG.defaultBlockState());
			fill(cf - 3, cf - 3, y + 5, y + 5, cr - 2, cr + 2, Blocks.DARK_OAK_FENCE.defaultBlockState());
			chest(cf - 7, y, cr, facing, SiteLoot.WAREHOUSE);
		}

		private void lighthouseIsland() {
			vegetation(12, 12, 40);
			int y = top(0, 0);
			if (touches(-7, 7, -7, 7)) {
				plot(-6, 6, -6, 6, y, Blocks.STONE_BRICKS.defaultBlockState());
				for (int df = -4; df <= 4; df++) {
					for (int dr = -4; dr <= 4; dr++) {
						int d2 = df * df + dr * dr;
						if (d2 > 18) {
							continue;
						}
						boolean shell = d2 > 8;
						for (int dy = 0; dy <= 21; dy++) {
							BlockState s = shell ? concrete((dy / 4) % 2 == 0 ? net.minecraft.world.item.DyeColor.RED : net.minecraft.world.item.DyeColor.WHITE) : air;
							if (df == 0 && dr <= -3 && dy <= 1) {
								s = air;
							}
							set(df, y + dy, dr, s);
						}
					}
				}
				for (int dy = 0; dy <= 22; dy++) {
					set(0, y + dy, 2, Blocks.LADDER.defaultBlockState().setValue(LadderBlock.FACING, left));
					set(0, y + dy, 3, gray);
				}
				for (int df = -5; df <= 5; df++) {
					for (int dr = -5; dr <= 5; dr++) {
						int d2 = df * df + dr * dr;
						if (d2 > 27) {
							continue;
						}
						if (!(df == 0 && dr == 2)) {
							set(df, y + 22, dr, gray);
						}
						if (d2 > 17) {
							set(df, y + 23, dr, Blocks.IRON_BARS.defaultBlockState());
						} else if (d2 > 8) {
							fill(df, df, y + 23, y + 25, dr, dr, Blocks.GLASS.defaultBlockState());
						}
						if (d2 <= 18) {
							set(df, y + 26, dr, concrete(net.minecraft.world.item.DyeColor.RED));
						}
					}
				}
				for (int dy = 23; dy <= 25; dy++) {
					set(0, y + dy, 0, Blocks.SEA_LANTERN.defaultBlockState());
				}
				set(0, y + 27, 0, Blocks.END_ROD.defaultBlockState());
				chest(2, y, 0, facing.getOpposite(), SiteLoot.HOME);
			}
			// the keeper's hut
			hut(10, 4, 0);
		}

		private void fortress() {
			vegetation(34, 30, 45);
			// a low bunker half buried in the middle
			if (touches(-9, 9, -7, 7)) {
				plot(-9, 9, -7, 7, 0, Blocks.STONE_BRICKS.defaultBlockState());
				for (int f = -8; f <= 8; f++) {
					for (int r = -6; r <= 6; r++) {
						boolean wall = Math.abs(f) == 8 || Math.abs(r) == 6;
						for (int y = 0; y <= 3; y++) {
							BlockState s = wall ? Blocks.CONCRETE.pick(net.minecraft.world.item.DyeColor.GRAY).defaultBlockState() : air;
							if (wall && y == 2 && Math.floorMod(f + r, 4) == 0) {
								s = Blocks.IRON_BARS.defaultBlockState();
							}
							if (r == -6 && Math.abs(f) <= 1 && y <= 1) {
								s = air;
							}
							set(f, y, r, s);
						}
						set(f, 4, r, wall ? flag : Blocks.CONCRETE.pick(net.minecraft.world.item.DyeColor.GRAY).defaultBlockState());
						set(f, 5, r, Blocks.MOSS_BLOCK.defaultBlockState());
					}
				}
				for (int f : new int[] {-4, 4}) {
					set(f, 3, 0, Blocks.LANTERN.defaultBlockState().setValue(LanternBlock.HANGING, true));
				}
				for (int f = -6; f <= -2; f += 2) {
					set(f, 0, 4, Blocks.BARREL.defaultBlockState());
					set(f, 0, 5, Blocks.BARREL.defaultBlockState());
				}
				set(4, 0, 4, Blocks.LECTERN.defaultBlockState());
				set(5, 0, 4, Blocks.CRAFTING_TABLE.defaultBlockState());
				chest(7, 0, 4, left, SiteLoot.COMMAND);
				chest(-7, 0, 4, left, SiteLoot.MILITARY);
			}
			// long range radar
			if (touches(17, 23, 13, 19)) {
				plot(18, 22, 14, 18, 0, Blocks.STONE_BRICKS.defaultBlockState());
				fill(18, 22, 0, 2, 14, 18, light);
				BlockState radar = ModBlocks.LONG_RADAR.defaultBlockState();
				BlockPos base = at(20, 3, 16);
				if (box.isInside(base)) {
					level.setBlock(base, radar, 2);
					level.setBlock(base.above(), radar.setValue(LongRadarBlock.HALF, DoubleBlockHalf.UPPER), 2);
					if (level.getBlockEntity(base) instanceof LongRadarBlockEntity be) {
						be.setTeam(team);
					}
				}
			}
			for (int[] spot : new int[][] {{-24, 18}, {24, -18}}) {
				if (touches(spot[0] - 2, spot[0] + 2, spot[1] - 2, spot[1] + 2)) {
					plot(spot[0] - 2, spot[0] + 2, spot[1] - 2, spot[1] + 2, 0, Blocks.STONE_BRICKS.defaultBlockState());
					BlockPos pos = at(spot[0], 0, spot[1]);
					if (box.isInside(pos)) {
						level.setBlock(pos, ModBlocks.SAM_SITE.defaultBlockState(), 2);
						if (level.getBlockEntity(pos) instanceof SamSiteBlockEntity be) {
							be.setupBase(team, SamSiteBlockEntity.CAPACITY);
						}
					}
				}
			}
			if (touches(-22, -18, -20, -16)) {
				plot(-22, -18, -20, -16, 0, Blocks.STONE_BRICKS.defaultBlockState());
				BlockPos pos = at(-20, 0, -18);
				if (box.isInside(pos)) {
					level.setBlock(pos, ModBlocks.CRAM.defaultBlockState(), 2);
					if (level.getBlockEntity(pos) instanceof CramBlockEntity be) {
						be.load(CramBlockEntity.CAPACITY / CramBlockEntity.ROUNDS_PER_ITEM);
						be.setTeam(team);
					}
				}
			}
			// sentry guns towards the four coasts
			for (int[] spot : new int[][] {{32, 0, 1, 0}, {-32, 0, -1, 0}, {0, 26, 0, 1}, {0, -26, 0, -1}}) {
				if (touches(spot[0] - 2, spot[0] + 2, spot[1] - 2, spot[1] + 2)) {
					plot(spot[0] - 2, spot[0] + 2, spot[1] - 2, spot[1] + 2, 0, Blocks.COARSE_DIRT.defaultBlockState());
					nest(spot[0], spot[1], spot[2], spot[3]);
				}
			}
			// helipad
			if (touches(-28, -16, 2, 14)) {
				plot(-27, -17, 3, 13, 0, gray);
				floor(-24, -24, 5, 11, white);
				floor(-20, -20, 5, 11, white);
				floor(-24, -20, 8, 8, white);
				park(ModEntities.ATTACK_HELICOPTER, -22, 8, facing.toYRot());
			}
			for (int[] post : new int[][] {{0, -10}, {4, -9}, {-12, 0}, {12, 2}, {0, 12}, {-20, -8}, {20, -6}, {10, 20}}) {
				soldier(post[0] == 0 ? SoldierEntity.Role.GUNNER : SoldierEntity.Role.RIFLEMAN, post[0], 0, post[1], 10);
			}
			soldier(SoldierEntity.Role.SNIPER, 0, 6, 0, 24);
			soldier(SoldierEntity.Role.MEDIC, 0, 0, 0, 6);
		}

		private void airstrip() {
			vegetation(76, 22, 45);
			// the strip, 140 long, with lamps along its edges
			for (int f = -74; f <= 74; f++) {
				for (int r = -8; r <= 8; r++) {
					if (!touches(f, f, r, r)) {
						continue;
					}
					set(f, -2, r, Blocks.DIRT.defaultBlockState());
					fill(f, f, 0, 6, r, r, air);
					BlockState s = black;
					if (Math.abs(r) > 6 || Math.abs(f) > 70) {
						s = Blocks.GRAVEL.defaultBlockState();
					} else if (Math.abs(r) == 6) {
						s = Math.floorMod(f, 10) == 0 ? Blocks.SEA_LANTERN.defaultBlockState() : white;
					} else if (r == 0 && Math.floorMod(f, 8) < 4) {
						s = white;
					} else if (Math.abs(f) >= 62 && Math.abs(f) <= 67 && Math.floorMod(r, 2) == 1) {
						s = white;
					}
					set(f, -1, r, s);
				}
			}
			// apron with a shed, two aircraft and a small tower beside the strip
			if (touches(-34, 34, 9, 22)) {
				for (int f = -34; f <= 34; f++) {
					for (int r = 9; r <= 21; r++) {
						if (touches(f, f, r, r)) {
							fill(f, f, 0, 9, r, r, air);
							set(f, -1, r, Blocks.SMOOTH_STONE.defaultBlockState());
						}
					}
				}
			}
			if (touches(8, 30, 14, 24)) {
				for (int f = 10; f <= 28; f++) {
					for (int r = 14; r <= 23; r++) {
						boolean end = f == 10 || f == 28;
						for (int y = 0; y <= 6; y++) {
							if (end || r == 23) {
								set(f, y, r, light);
							}
						}
						set(f, 7, r, gray);
						set(f, -1, r, gray);
					}
				}
				set(19, 6, 18, Blocks.LANTERN.defaultBlockState().setValue(LanternBlock.HANGING, true));
				set(12, 0, 22, Blocks.BARREL.defaultBlockState());
				set(13, 0, 22, Blocks.ANVIL.defaultBlockState());
				chest(26, 0, 22, left, SiteLoot.MILITARY);
				chest(27, 0, 22, left, SiteLoot.WAREHOUSE);
			}
			if (touches(-34, -26, 14, 22)) {
				for (int f = -32; f <= -28; f++) {
					for (int r = 16; r <= 20; r++) {
						boolean edge = f == -32 || f == -28 || r == 16 || r == 20;
						for (int y = 0; y <= 9; y++) {
							BlockState s = edge ? light : air;
							if (r == 16 && f == -30 && y <= 1) {
								s = air;
							}
							set(f, y, r, s);
						}
						set(f, 10, r, gray);
						for (int y = 11; y <= 13; y++) {
							set(f, y, r, edge ? Blocks.STAINED_GLASS.pick(net.minecraft.world.item.DyeColor.CYAN).defaultBlockState() : air);
						}
						set(f, 14, r, flag);
					}
				}
				BlockState ladder = Blocks.LADDER.defaultBlockState().setValue(LadderBlock.FACING, facing);
				for (int y = 0; y <= 10; y++) {
					set(-31, y, 18, ladder);
				}
				set(-30, 15, 18, ModBlocks.RADAR_STATION.defaultBlockState());
				chest(-29, 11, 19, left, SiteLoot.COMMAND);
			}
			park(ModEntities.FIGHTER_JET, -6, 15, left.toYRot());
			park(ModEntities.ATTACK_HELICOPTER, -18, 15, left.toYRot());
			park(ModEntities.RECON_JEEP, 4, 18, facing.toYRot());
			// guards and two SAM sites at the ends
			for (int[] spot : new int[][] {{-60, 16}, {60, -16}}) {
				if (touches(spot[0] - 2, spot[0] + 2, spot[1] - 2, spot[1] + 2)) {
					plot(spot[0] - 2, spot[0] + 2, spot[1] - 2, spot[1] + 2, 0, Blocks.STONE_BRICKS.defaultBlockState());
					BlockPos pos = at(spot[0], 0, spot[1]);
					if (box.isInside(pos)) {
						level.setBlock(pos, ModBlocks.SAM_SITE.defaultBlockState(), 2);
						if (level.getBlockEntity(pos) instanceof SamSiteBlockEntity be) {
							be.setupBase(team, SamSiteBlockEntity.CAPACITY);
						}
					}
				}
			}
			for (int[] post : new int[][] {{-40, 12}, {-12, 20}, {6, 12}, {32, 14}, {48, -12}, {-48, -12}}) {
				soldier(SoldierEntity.Role.RIFLEMAN, post[0], 0, post[1], 10);
			}
		}

		// ------------------------------------------------------------------ jetty

		/** A jetty on the -r coast with a speedboat. */
		private void jetty() {
			int shore = -1;
			for (int r = 0; r <= site.radius() + 16; r++) {
				if (inland(0, -r) < 0.0) {
					shore = r;
					break;
				}
			}
			if (shore < 0) {
				return;
			}
			int end = shore + 14;
			if (!touches(-4, 5, -end - 2, -shore + 4)) {
				return;
			}
			for (int r = shore - 4; r <= end; r++) {
				for (int f = -1; f <= 1; f++) {
					set(f, -1, -r, Blocks.SPRUCE_PLANKS.defaultBlockState());
					fill(f, f, 0, 3, -r, -r, air);
				}
				if (r > shore && (r - shore) % 4 == 2) {
					for (int f : new int[] {-1, 1}) {
						fill(f, f, -12, -2, -r, -r, Blocks.SPRUCE_LOG.defaultBlockState());
					}
				}
			}
			set(-1, 0, -end, Blocks.SPRUCE_FENCE.defaultBlockState());
			set(-1, 1, -end, Blocks.LANTERN.defaultBlockState());
			BlockPos p = at(3, -2, -(end - 3));
			if (box.isInside(p)) {
				Entity boat = ModEntities.SPEEDBOAT.create(level.getLevel(), EntitySpawnReason.STRUCTURE);
				if (boat != null) {
					boat.snapTo(p.getX() + 0.5, p.getY() + 0.9, p.getZ() + 0.5, left.toYRot(), 0.0F);
					level.addFreshEntity(boat);
				}
			}
		}
	}
}
