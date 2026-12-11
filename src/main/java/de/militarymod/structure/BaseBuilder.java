package de.militarymod.structure;

import de.militarymod.block.AirDefenseBlockEntity;
import de.militarymod.block.LandmineBlock;
import de.militarymod.block.ModBlocks;
import de.militarymod.block.SamSiteBlockEntity;
import de.militarymod.block.SentryTurretBlockEntity;
import de.militarymod.entity.FighterJetEntity;
import de.militarymod.entity.ModEntities;
import de.militarymod.entity.SoldierEntity;
import de.militarymod.entity.TankEntity;
import de.militarymod.team.Team;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.tags.BlockTags;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.item.DyeColor;
import net.minecraft.world.level.WorldGenLevel;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.CrossCollisionBlock;
import net.minecraft.world.level.block.LadderBlock;
import net.minecraft.world.level.block.LanternBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.levelgen.structure.BoundingBox;
import net.minecraft.world.phys.Vec3;

/**
 * Procedural military base, the big sibling of the outpost. Local frame like the carrier's: f runs along the runway
 * (forward), r to the right, y is relative to the first block above the base floor. The base is a walled compound of
 * 113 x 65 blocks: runway along the south wall (r about -20), apron, a hangar with jets, a control tower, barracks,
 * headquarters, a motor pool with tanks, SAM batteries, sentry guns and watchtowers. A minefield rings the walls;
 * the lanes at the gate and in front of the two runway ends stay clear.
 */
public final class BaseBuilder {
	/** The structure's area reaches this far from the centre along the runway and across it (minefield included). */
	public static final int REACH_F = 66;
	public static final int REACH_R = 42;
	/** Blocks below and above the floor that belong to the structure's area. */
	public static final int DEPTH = 14;
	public static final int HEIGHT = 30;
	/** Perimeter walls and the flat platform (with an apron of one block) under the compound. */
	private static final int WALL_F = 56;
	private static final int WALL_R = 32;
	private static final int PLATFORM_F = WALL_F + 1;
	private static final int PLATFORM_R = WALL_R + 1;

	private static final int HANGAR_F0 = -52;
	private static final int HANGAR_F1 = -16;
	private static final int HANGAR_R0 = -2;
	private static final int HANGAR_R1 = 18;
	private static final int TOWER_F = -10;
	private static final int TOWER_R = 1;
	private static final int POOL_F0 = 10;
	private static final int POOL_F1 = 50;

	/** A chest the piece has to place (it needs the structure's loot machinery): position and the side it faces. */
	public record ChestSpot(BlockPos pos, Direction facing) {}

	private BaseBuilder() {}

	public static BoundingBox bounds(BlockPos origin, Direction facing) {
		BlockPos a = CarrierBuilder.local(origin, facing, -REACH_F, -DEPTH, -REACH_R);
		BlockPos b = CarrierBuilder.local(origin, facing, REACH_F, HEIGHT, REACH_R);
		return BoundingBox.fromCorners(a, b);
	}

	/** The supply chests: one in the hangar, two in the headquarters. */
	public static List<ChestSpot> chests(BlockPos origin, Direction facing) {
		Direction left = facing.getCounterClockWise();
		return List.of(
			new ChestSpot(CarrierBuilder.local(origin, facing, -50, 0, 17), left),
			new ChestSpot(CarrierBuilder.local(origin, facing, 12, 0, 29), left),
			new ChestSpot(CarrierBuilder.local(origin, facing, 24, 0, 29), left));
	}

	/** Builds the part of the base that lies in {@code chunkBB}. */
	public static void build(WorldGenLevel level, BoundingBox chunkBB, BlockPos origin, Direction facing, Team team) {
		new Site(level, chunkBB, origin, facing, team).build();
	}

	private static DyeColor dye(Team team) {
		return switch (team) {
			case RED -> DyeColor.RED;
			case BLUE -> DyeColor.BLUE;
			case GREEN -> DyeColor.GREEN;
			case YELLOW -> DyeColor.YELLOW;
		};
	}

	private static final class Site {
		private final WorldGenLevel level;
		private final BoundingBox box;
		private final BlockPos origin;
		private final Direction facing;
		private final Direction right;
		private final Direction left;
		private final Team team;
		private final BlockState air = Blocks.AIR.defaultBlockState();
		private final BlockState light = concrete(DyeColor.LIGHT_GRAY);
		private final BlockState gray = concrete(DyeColor.GRAY);
		private final BlockState white = concrete(DyeColor.WHITE);
		private final BlockState black = concrete(DyeColor.BLACK);
		private final BlockState flag;

		Site(WorldGenLevel level, BoundingBox box, BlockPos origin, Direction facing, Team team) {
			this.level = level;
			this.box = box;
			this.origin = origin;
			this.facing = facing;
			this.right = facing.getClockWise();
			this.left = facing.getCounterClockWise();
			this.team = team;
			this.flag = concrete(dye(team));
		}

		private static BlockState concrete(DyeColor color) {
			return Blocks.CONCRETE.pick(color).defaultBlockState();
		}

		private BlockPos at(int f, int y, int r) {
			return CarrierBuilder.local(origin, facing, f, y, r);
		}

		private void set(int f, int y, int r, BlockState state) {
			BlockPos p = at(f, y, r);
			if (box.isInside(p)) {
				level.setBlock(p, state, 2);
			}
		}

		/** The same number in every chunk that builds a piece of this base: variation without seams. */
		private int noise(int f, int r, int salt) {
			long h = origin.asLong() * 0x9E3779B97F4A7C15L + f * 0xC2B2AE3D27D4EB4FL + r * 0x165667B19E3779F9L + salt * 0x27D4EB2F165667C5L;
			h ^= h >>> 32;
			h *= 0xD6E8FEB86659FD93L;
			h ^= h >>> 32;
			return (int) (h & 0x7FFFFFFFL);
		}

		/** The world direction of a local step: (1,0) ahead, (-1,0) back, (0,1) right, (0,-1) left. */
		private Direction dirOf(int df, int dr) {
			if (df != 0) {
				return df > 0 ? facing : facing.getOpposite();
			}
			return dr > 0 ? right : left;
		}

		/** Does the box f0..f1 x r0..r1 (local) reach into the chunk that is being built? */
		private boolean touches(int f0, int f1, int r0, int r1) {
			int minX = Integer.MAX_VALUE;
			int maxX = Integer.MIN_VALUE;
			int minZ = Integer.MAX_VALUE;
			int maxZ = Integer.MIN_VALUE;
			for (int f : new int[] {f0, f1}) {
				for (int r : new int[] {r0, r1}) {
					BlockPos p = at(f, 0, r);
					minX = Math.min(minX, p.getX());
					maxX = Math.max(maxX, p.getX());
					minZ = Math.min(minZ, p.getZ());
					maxZ = Math.max(maxZ, p.getZ());
				}
			}
			return maxX >= box.minX() && minX <= box.maxX() && maxZ >= box.minZ() && minZ <= box.maxZ();
		}

		private void fill(int f0, int f1, int y0, int y1, int r0, int r1, BlockState state) {
			if (!touches(f0, f1, r0, r1)) {
				return;
			}
			for (int f = f0; f <= f1; f++) {
				for (int r = r0; r <= r1; r++) {
					for (int y = y0; y <= y1; y++) {
						set(f, y, r, state);
					}
				}
			}
		}

		void build() {
			groundwork();
			perimeter();
			hangar();
			controlTower();
			building(-50, -30, 21, 30, -40, gray, false);
			building(-26, -6, 21, 30, -16, gray, false);
			building(8, 28, 21, 30, 18, gray, true);
			depot();
			motorPool();
			defences();
			plaza();
			mines();
			aircraft();
			tanks();
			soldiers();
		}

		// ------------------------------------------------------------------ ground

		private boolean softGround(BlockState state) {
			return state.isAir() || state.canBeReplaced() || !state.getFluidState().isEmpty() || state.is(BlockTags.LEAVES) || state.is(BlockTags.LOGS);
		}

		/** Clears the airspace, fills holes below the platform with stone and lays the floor, column by column. */
		private void groundwork() {
			BlockState stone = Blocks.STONE.defaultBlockState();
			for (int x = box.minX(); x <= box.maxX(); x++) {
				for (int z = box.minZ(); z <= box.maxZ(); z++) {
					int dx = x - origin.getX();
					int dz = z - origin.getZ();
					int f = dx * facing.getStepX() + dz * facing.getStepZ();
					int r = dx * right.getStepX() + dz * right.getStepZ();
					if (Math.abs(f) > PLATFORM_F || Math.abs(r) > PLATFORM_R) {
						continue;
					}
					for (int y = 0; y < HEIGHT; y++) {
						BlockPos p = new BlockPos(x, origin.getY() + y, z);
						if (box.isInside(p) && !level.getBlockState(p).isAir()) {
							level.setBlock(p, air, 2);
						}
					}
					for (int y = -2; y >= -DEPTH; y--) {
						BlockPos p = new BlockPos(x, origin.getY() + y, z);
						if (!box.isInside(p) || !softGround(level.getBlockState(p))) {
							break;
						}
						level.setBlock(p, stone, 2);
					}
					BlockPos floor = new BlockPos(x, origin.getY() - 1, z);
					if (box.isInside(floor)) {
						level.setBlock(floor, floorBlock(f, r), 2);
					}
				}
			}
		}

		private BlockState floorBlock(int f, int r) {
			int af = Math.abs(f);
			if (r >= -26 && r <= -14 && af <= 54) {
				// runway: edge lights, edge lines, a dashed centre line and "piano keys" at both ends
				if ((r == -26 || r == -14) && Math.floorMod(f, 8) == 0) {
					return Blocks.SEA_LANTERN.defaultBlockState();
				}
				if (af >= 50 && af <= 53 && r >= -25 && r <= -15 && Math.floorMod(r, 2) == 1) {
					return white;
				}
				if (r == -25 || r == -15) {
					return white;
				}
				if (r == -20 && af <= 46 && Math.floorMod(f, 8) < 5) {
					return white;
				}
				return black;
			}
			if (r >= -13 && r <= -3 && af <= 48) {
				return r == -12 && Math.floorMod(f, 4) < 3 ? concrete(DyeColor.YELLOW) : light;
			}
			if (f >= HANGAR_F0 && f <= HANGAR_F1 && r >= HANGAR_R0 && r <= HANGAR_R1 || f >= POOL_F0 && f <= POOL_F1 && r >= -2 && r <= 18) {
				return gray;
			}
			if (af <= 2 && r >= -2) {
				return Blocks.POLISHED_ANDESITE.defaultBlockState();
			}
			if (r >= 21 && r <= 30 && (f >= -50 && f <= -30 || f >= -26 && f <= -6 || f >= 8 && f <= 28 || f >= 32 && f <= 48)) {
				return Blocks.POLISHED_ANDESITE.defaultBlockState();
			}
			int n = noise(f, r, 1) % 100;
			return n < 35 ? Blocks.GRAVEL.defaultBlockState()
				: n < 65 ? Blocks.COBBLESTONE.defaultBlockState()
				: n < 85 ? Blocks.ANDESITE.defaultBlockState() : Blocks.MOSSY_COBBLESTONE.defaultBlockState();
		}

		// ------------------------------------------------------------------ perimeter

		private BlockState bars(Direction a, Direction b) {
			BlockState s = Blocks.IRON_BARS.defaultBlockState();
			s = s.setValue(CrossCollisionBlock.PROPERTY_BY_DIRECTION.get(a), true);
			return s.setValue(CrossCollisionBlock.PROPERTY_BY_DIRECTION.get(b), true);
		}

		/** Concrete wall with a fence on top; open at the gate (north) and at both ends of the runway. */
		private void perimeter() {
			BlockState alongF = bars(facing, facing.getOpposite());
			BlockState alongR = bars(right, left);
			for (int f = -WALL_F; f <= WALL_F; f++) {
				for (int r : new int[] {-WALL_R, WALL_R}) {
					if (r == WALL_R && Math.abs(f) <= 3) {
						continue; // the gate
					}
					boolean post = Math.floorMod(f, 8) == 0;
					fill(f, f, 0, 2, r, r, light);
					set(f, 3, r, post ? light : alongF);
					if (post) {
						set(f, 4, r, light);
						set(f, 5, r, Blocks.LANTERN.defaultBlockState());
					}
				}
			}
			for (int r = -WALL_R + 1; r < WALL_R; r++) {
				if (r >= -27 && r <= -13) {
					continue; // the runway runs through the wall at both ends
				}
				for (int f : new int[] {-WALL_F, WALL_F}) {
					boolean post = Math.floorMod(r, 8) == 0;
					fill(f, f, 0, 2, r, r, light);
					set(f, 3, r, post ? light : alongR);
					if (post) {
						set(f, 4, r, light);
						set(f, 5, r, Blocks.LANTERN.defaultBlockState());
					}
				}
			}
			// gate posts in the colour of the team, with banners
			for (int f : new int[] {-4, 4}) {
				fill(f, f, 0, 4, WALL_R, WALL_R, gray);
				fill(f, f, 5, 6, WALL_R, WALL_R, flag);
				set(f, 7, WALL_R, Blocks.BANNER.pick(dye(team)).defaultBlockState());
			}
			fill(-3, 3, 7, 7, WALL_R, WALL_R, light);
			// corner watchtowers
			watchtower(-53, -29, 0, 1, 9);
			watchtower(53, -29, 0, 1, 9);
			watchtower(-53, 29, 0, -1, 9);
			watchtower(53, 29, 0, -1, 9);
		}

		/** Does the local cell belong to the ring of a 5 x 5 platform? */
		private static boolean inRing(int df, int dr) {
			return Math.abs(df) <= 2 && Math.abs(dr) <= 2 && Math.max(Math.abs(df), Math.abs(dr)) == 2;
		}

		private BlockState ringBars(int df, int dr) {
			BlockState s = Blocks.IRON_BARS.defaultBlockState();
			s = connect(s, facing, inRing(df + 1, dr));
			s = connect(s, facing.getOpposite(), inRing(df - 1, dr));
			s = connect(s, right, inRing(df, dr + 1));
			return connect(s, left, inRing(df, dr - 1));
		}

		private static BlockState connect(BlockState state, Direction side, boolean connected) {
			return connected ? state.setValue(CrossCollisionBlock.PROPERTY_BY_DIRECTION.get(side), true) : state;
		}

		/** Concrete watchtower: hollow shaft of height {@code h} with a ladder, lookout platform, railing and roof. */
		private void watchtower(int cf, int cr, int doorDf, int doorDr, int h) {
			if (!touches(cf - 3, cf + 3, cr - 3, cr + 3)) {
				return;
			}
			BlockState slab = Blocks.CONCRETE_SLAB.pick(DyeColor.GRAY).defaultBlockState();
			for (int df = -1; df <= 1; df++) {
				for (int dr = -1; dr <= 1; dr++) {
					if (df == 0 && dr == 0) {
						continue;
					}
					boolean corner = df != 0 && dr != 0;
					boolean door = df == doorDf && dr == doorDr;
					boolean support = df == -doorDf && dr == -doorDr;
					for (int y = 0; y < h; y++) {
						BlockState s = corner ? gray : light;
						if (!corner && !door && !support && y == h / 2) {
							s = air; // arrow slit
						}
						if (door && y <= 1) {
							s = air;
						}
						set(cf + df, y, cr + dr, s);
					}
				}
			}
			BlockState ladder = Blocks.LADDER.defaultBlockState().setValue(LadderBlock.FACING, dirOf(doorDf, doorDr));
			for (int y = 0; y <= h; y++) {
				set(cf, y, cr, ladder);
			}
			for (int df = -2; df <= 2; df++) {
				for (int dr = -2; dr <= 2; dr++) {
					if (df != 0 || dr != 0) {
						set(cf + df, h, cr + dr, gray);
					}
					if (inRing(df, dr)) {
						if (Math.abs(df) == 2 && Math.abs(dr) == 2) {
							for (int y = h + 1; y <= h + 3; y++) {
								set(cf + df, y, cr + dr, gray);
							}
						} else {
							set(cf + df, h + 1, cr + dr, ringBars(df, dr));
						}
					}
				}
			}
			for (int df = -3; df <= 3; df++) {
				for (int dr = -3; dr <= 3; dr++) {
					int d = Math.max(Math.abs(df), Math.abs(dr));
					set(cf + df, h + 4, cr + dr, d <= 2 ? gray : slab);
					if (d <= 1) {
						set(cf + df, h + 5, cr + dr, slab);
					}
				}
			}
			set(cf, h + 3, cr, Blocks.LANTERN.defaultBlockState().setValue(LanternBlock.HANGING, true));
		}

		// ------------------------------------------------------------------ hangar

		private boolean pillar(int f) {
			return f == HANGAR_F0 || f == HANGAR_F1 || f == -43 || f == -34 || f == -25;
		}

		/** The big hangar: open towards the apron, gable roof, three jets inside and a supply chest in the back. */
		private void hangar() {
			if (!touches(HANGAR_F0, HANGAR_F1, HANGAR_R0, HANGAR_R1)) {
				return;
			}
			for (int f = HANGAR_F0; f <= HANGAR_F1; f++) {
				for (int r = HANGAR_R0; r <= HANGAR_R1; r++) {
					int roof = 9 + (10 - Math.abs(r - 8)) / 2;
					boolean end = f == HANGAR_F0 || f == HANGAR_F1;
					boolean back = r == HANGAR_R1;
					boolean front = r == HANGAR_R0;
					for (int y = 0; y <= roof; y++) {
						BlockState s;
						if (y == roof) {
							// skylights: lamps in the roof
							s = (r == 4 || r == 12) && Math.floorMod(f - HANGAR_F0, 8) == 4 ? Blocks.SEA_LANTERN.defaultBlockState() : light;
						} else if (end || back) {
							s = light;
						} else if (front) {
							s = y >= 8 || pillar(f) ? light : air;
						} else {
							continue;
						}
						set(f, y, r, s);
					}
				}
			}
			// workshop corner at the back
			for (int f = -51; f <= -47; f++) {
				set(f, 0, 17, Blocks.BARREL.defaultBlockState());
			}
			set(-51, 1, 17, Blocks.BARREL.defaultBlockState());
			set(-47, 0, 16, Blocks.ANVIL.defaultBlockState());
			set(-21, 0, 17, Blocks.BARREL.defaultBlockState());
			set(-20, 0, 17, Blocks.BARREL.defaultBlockState());
			set(-21, 1, 17, Blocks.BARREL.defaultBlockState());
			// the supply chest at (-50, 0, 17) is placed by the piece
		}

		// ------------------------------------------------------------------ control tower

		private void controlTower() {
			int cf = TOWER_F;
			int cr = TOWER_R;
			if (!touches(cf - 6, cf + 6, cr - 6, cr + 6)) {
				return;
			}
			// shaft 5 x 5, hollow, y 0..16
			for (int df = -2; df <= 2; df++) {
				for (int dr = -2; dr <= 2; dr++) {
					if (Math.abs(df) != 2 && Math.abs(dr) != 2) {
						continue;
					}
					boolean corner = Math.abs(df) == 2 && Math.abs(dr) == 2;
					for (int y = 0; y <= 16; y++) {
						BlockState s = corner ? gray : light;
						if (df == 2 && dr == 0 && y <= 1) {
							s = air; // door towards the road
						}
						set(cf + df, y, cr + dr, s);
					}
				}
			}
			BlockState ladder = Blocks.LADDER.defaultBlockState().setValue(LadderBlock.FACING, facing);
			for (int y = 0; y <= 17; y++) {
				set(cf - 1, y, cr, ladder);
			}
			// cab: floor, glass walls, roof with radar and antennas
			for (int df = -4; df <= 4; df++) {
				for (int dr = -4; dr <= 4; dr++) {
					if (!(df == -1 && dr == 0)) {
						set(cf + df, 17, cr + dr, gray);
					}
					if (Math.abs(df) == 4 || Math.abs(dr) == 4) {
						boolean corner = Math.abs(df) == 4 && Math.abs(dr) == 4;
						for (int y = 18; y <= 20; y++) {
							set(cf + df, y, cr + dr, corner ? gray : Blocks.GLASS.defaultBlockState());
						}
					}
				}
			}
			for (int df = -5; df <= 5; df++) {
				for (int dr = -5; dr <= 5; dr++) {
					set(cf + df, 21, cr + dr, Math.abs(df) == 5 || Math.abs(dr) == 5 ? light : gray);
				}
			}
			set(cf, 20, cr, Blocks.SEA_LANTERN.defaultBlockState());
			set(cf, 22, cr, ModBlocks.RADAR_STATION.defaultBlockState());
			for (int y = 22; y <= 25; y++) {
				set(cf + 4, y, cr + 4, Blocks.END_ROD.defaultBlockState());
			}
			for (int y = 22; y <= 24; y++) {
				set(cf - 4, y, cr - 4, Blocks.END_ROD.defaultBlockState());
			}
		}

		// ------------------------------------------------------------------ buildings

		/**
		 * A low concrete building with a flat roof; the door is in the south wall (r0) at {@code doorF}. With
		 * {@code headquarters} the inside holds chests and desks, otherwise bunks in the colour of the team.
		 */
		private void building(int f0, int f1, int r0, int r1, int doorF, BlockState roof, boolean headquarters) {
			if (!touches(f0, f1, r0, r1)) {
				return;
			}
			for (int f = f0; f <= f1; f++) {
				for (int r = r0; r <= r1; r++) {
					boolean wall = f == f0 || f == f1 || r == r0 || r == r1;
					for (int y = 0; y <= 4; y++) {
						BlockState s = wall ? light : air;
						if (wall && y == 2 && Math.floorMod(f + r, 4) == 0 && (r == r0 || r == r1)) {
							s = Blocks.GLASS.defaultBlockState();
						}
						if (r == r0 && (f == doorF || f == doorF + 1) && y <= 1) {
							s = air;
						}
						set(f, y, r, s);
					}
					set(f, 5, r, f == f0 || f == f1 || r == r0 || r == r1 ? light : roof);
					if (!wall && Math.floorMod(f - f0, 6) == 3 && Math.floorMod(r - r0, 4) == 2) {
						set(f, 4, r, Blocks.SEA_LANTERN.defaultBlockState());
					}
				}
			}
			if (headquarters) {
				// desks along the back wall (the two chests at (12, 0, 29) and (24, 0, 29) are placed by the piece)
				for (int f = f0 + 2; f <= f1 - 2; f += 2) {
					set(f, 0, r1 - 4, Blocks.CRAFTING_TABLE.defaultBlockState());
				}
				set(f0 + 2, 0, r0 + 2, Blocks.BARREL.defaultBlockState());
				set(f1 - 2, 0, r0 + 2, Blocks.BARREL.defaultBlockState());
			} else {
				// two rows of bunks along the back wall
				for (int f = f0 + 2; f <= f1 - 2; f += 3) {
					set(f, 0, r1 - 1, Blocks.WOOL.pick(dye(team)).defaultBlockState());
					set(f, 0, r1 - 2, Blocks.WOOL.pick(DyeColor.WHITE).defaultBlockState());
					set(f + 1, 0, r1 - 1, Blocks.WOOL.pick(dye(team)).defaultBlockState());
					set(f + 1, 0, r1 - 2, Blocks.WOOL.pick(DyeColor.WHITE).defaultBlockState());
				}
			}
		}

		/** Ammunition and fuel depot behind the headquarters. */
		private void depot() {
			if (!touches(32, 48, 22, 30)) {
				return;
			}
			fill(32, 48, 0, 1, 22, 22, light);
			fill(32, 48, 0, 1, 30, 30, light);
			fill(32, 32, 0, 1, 22, 30, light);
			fill(48, 48, 0, 1, 22, 30, light);
			for (int f = 34; f <= 46; f += 2) {
				for (int r = 24; r <= 28; r += 2) {
					set(f, 0, r, Blocks.BARREL.defaultBlockState());
					if (noise(f, r, 6) % 3 == 0) {
						set(f, 1, r, Blocks.BARREL.defaultBlockState());
					}
				}
			}
			set(40, 0, 22, air); // gap in the south wall
			set(40, 1, 22, air);
			set(41, 0, 22, air);
			set(41, 1, 22, air);
		}

		// ------------------------------------------------------------------ motor pool

		private void motorPool() {
			if (!touches(POOL_F0, POOL_F1, -2, 18)) {
				return;
			}
			for (int f = POOL_F0; f <= POOL_F1; f += 10) {
				fill(f, f, 0, 1, 2, 18, light);
			}
			fill(POOL_F0, POOL_F1, 0, 1, 18, 18, light);
			// the fourth bay holds the fuel
			for (int f = 41; f <= 49; f += 2) {
				set(f, 0, 15, Blocks.BARREL.defaultBlockState());
				set(f, 0, 16, Blocks.BARREL.defaultBlockState());
				set(f, 1, 16, Blocks.BARREL.defaultBlockState());
			}
		}

		// ------------------------------------------------------------------ air defence and sentry guns

		private void defences() {
			for (int[] site : new int[][] {{-36, -30}, {36, -30}, {52, -6}}) {
				BlockPos pos = at(site[0], 0, site[1]);
				if (box.isInside(pos)) {
					level.setBlock(pos, ModBlocks.SAM_SITE.defaultBlockState(), 2);
					if (level.getBlockEntity(pos) instanceof SamSiteBlockEntity be) {
						be.setupBase(team, SamSiteBlockEntity.CAPACITY);
					}
				}
			}
			BlockPos battery = at(0, 0, -30);
			if (box.isInside(battery)) {
				level.setBlock(battery, ModBlocks.AIR_DEFENSE.defaultBlockState(), 2);
				if (level.getBlockEntity(battery) instanceof AirDefenseBlockEntity be) {
					be.load(AirDefenseBlockEntity.CAPACITY);
				}
			}
			// sentry gun nests: both sides of the gate, both ends of the compound
			nest(-9, 27, 0, 1);
			nest(9, 27, 0, 1);
			nest(-54, 8, 1, 0);
			nest(54, 8, -1, 0);
		}

		/** Raised sentry gun with a low parapet on the side it covers ((frontDf, frontDr) points outwards). */
		private void nest(int cf, int cr, int frontDf, int frontDr) {
			if (!touches(cf - 1, cf + 1, cr - 1, cr + 1)) {
				return;
			}
			BlockState brick = Blocks.STONE_BRICKS.defaultBlockState();
			BlockState slab = Blocks.COBBLESTONE_SLAB.defaultBlockState();
			for (int df = -1; df <= 1; df++) {
				for (int dr = -1; dr <= 1; dr++) {
					set(cf + df, 0, cr + dr, brick);
					if ((df != 0 || dr != 0) && df * frontDf + dr * frontDr >= 0) {
						set(cf + df, 1, cr + dr, slab);
					}
				}
			}
			BlockPos turret = at(cf, 1, cr);
			if (box.isInside(turret)) {
				level.setBlock(turret, ModBlocks.SENTRY_TURRET.defaultBlockState(), 2);
				if (level.getBlockEntity(turret) instanceof SentryTurretBlockEntity be) {
					be.setupOutpost(team, 256);
				}
			}
		}

		// ------------------------------------------------------------------ plaza

		private void plaza() {
			for (int f : new int[] {-7, 7}) {
				if (!touches(f, f, 12, 12)) {
					continue;
				}
				for (int y = 0; y <= 9; y++) {
					set(f, y, 12, Blocks.IRON_BARS.defaultBlockState());
				}
				set(f, 10, 12, Blocks.BANNER.pick(dye(team)).defaultBlockState());
			}
		}

		// ------------------------------------------------------------------ minefield

		/**
		 * Mines on the ground around the walls, on a loose grid of 4 x 4 blocks: no two are closer than three blocks, so
		 * a single mine never sets off its neighbours. The gate lane and the lanes at both runway ends stay clear.
		 */
		private void mines() {
			BlockState mine = ModBlocks.LANDMINE.defaultBlockState().setValue(LandmineBlock.TEAM, LandmineBlock.Marking.of(team));
			for (int cf = -17; cf <= 16; cf++) {
				for (int cr = -11; cr <= 10; cr++) {
					int n = noise(cf, cr, 3);
					if (n % 100 >= 45) {
						continue;
					}
					int f = cf * 4 + 1 + ((n >> 8) & 1);
					int r = cr * 4 + 1 + ((n >> 9) & 1);
					if (Math.abs(f) > REACH_F || Math.abs(r) > REACH_R) {
						continue;
					}
					if (Math.abs(f) <= WALL_F + 3 && Math.abs(r) <= WALL_R + 3) {
						continue;
					}
					if (r > 0 && Math.abs(f) <= 4 || r >= -29 && r <= -11 && Math.abs(f) > WALL_F) {
						continue;
					}
					BlockPos column = at(f, 0, r);
					if (!box.isInside(column)) {
						continue;
					}
					int y = level.getHeight(Heightmap.Types.WORLD_SURFACE_WG, column.getX(), column.getZ());
					BlockPos pos = new BlockPos(column.getX(), y, column.getZ());
					BlockState here = level.getBlockState(pos);
					if (!box.isInside(pos) || !(here.isAir() || here.canBeReplaced()) || !here.getFluidState().isEmpty() || !mine.canSurvive(level, pos)) {
						continue;
					}
					level.setBlock(pos, mine, 2);
					// worldgen does not call onPlace: start the mine's own scan for standing feet by hand
					level.scheduleTick(pos, ModBlocks.LANDMINE, 4);
				}
			}
		}

		// ------------------------------------------------------------------ vehicles

		private <T extends Mob> T spawn(EntityType<T> type, int f, int y, int r, float yaw) {
			BlockPos pos = at(f, y, r);
			if (!box.isInside(pos)) {
				return null;
			}
			T mob = type.create(level.getLevel(), EntitySpawnReason.STRUCTURE);
			if (mob == null) {
				return null;
			}
			mob.snapTo(pos.getX() + 0.5, pos.getY(), pos.getZ() + 0.5, yaw, 0.0F);
			mob.setYHeadRot(yaw);
			mob.setYBodyRot(yaw);
			return mob;
		}

		/** Parked aircraft: three fighters in the hangar (noses to the apron), a strike jet and a bomber on the apron, an alert fighter at the head of the runway. */
		private void aircraft() {
			float intoHangarYaw = left.toYRot();
			for (int f : new int[] {-46, -34, -22}) {
				FighterJetEntity jet = spawn(ModEntities.FIGHTER_JET, f, 0, 7, intoHangarYaw);
				if (jet != null) {
					jet.setStores(4, 2);
					level.addFreshEntity(jet);
				}
			}
			// the alert fighter stands at the head of the runway (the aircraft on the apron cannot taxi): its pilot scrambles when a
			// foe comes near and lands on the same runway afterwards
			FighterJetEntity fighter = spawn(ModEntities.FIGHTER_JET, -46, 0, -20, facing.toYRot());
			if (fighter != null) {
				fighter.setStores(4, 2);
				fighter.setStrip(Vec3.atBottomCenterOf(at(0, 0, -20)), facing.toYRot(), 44.0);
				SoldierEntity pilot = spawn(ModEntities.SOLDIER, -46, 0, -20, facing.toYRot());
				if (pilot != null) {
					pilot.setup(team, SoldierEntity.Role.RIFLEMAN);
					pilot.setGarrison(true);
					// the pilot must sit in the cockpit before the aircraft is saved into the chunk
					if (fighter.seatPilot(pilot)) {
						pilot.orderGuard(at(-46, 0, -20), SoldierEntity.DEFAULT_GUARD_RADIUS);
					}
				}
				level.addFreshEntityWithPassengers(fighter);
			}
			FighterJetEntity strike = spawn(ModEntities.STRIKE_JET, 18, 0, -8, facing.toYRot());
			if (strike != null) {
				level.addFreshEntity(strike);
			}
			FighterJetEntity bomber = spawn(ModEntities.HEAVY_BOMBER, 38, 0, -8, facing.toYRot());
			if (bomber != null) {
				level.addFreshEntity(bomber);
			}
		}

		/** Three tanks in the motor pool, facing the apron; they guard the base while nobody sits in them. */
		private void tanks() {
			for (int f : new int[] {15, 25, 35}) {
				TankEntity tank = spawn(ModEntities.TANK, f, 0, 9, left.toYRot());
				if (tank != null) {
					tank.setGarrison(team);
					level.addFreshEntity(tank);
				}
			}
		}

		// ------------------------------------------------------------------ garrison

		private void soldiers() {
			// snipers in the four corner towers (on the platform, next to the ladder) and in the control tower
			soldier(SoldierEntity.Role.SNIPER, -53, 10, 28, 24);
			soldier(SoldierEntity.Role.SNIPER, 53, 10, 28, 24);
			soldier(SoldierEntity.Role.SNIPER, -53, 10, -28, 24);
			soldier(SoldierEntity.Role.SNIPER, 53, 10, -28, 24);
			soldier(SoldierEntity.Role.SNIPER, TOWER_F + 2, 18, TOWER_R, 24);
			// gate
			soldier(SoldierEntity.Role.RIFLEMAN, -6, 0, 28, 9);
			soldier(SoldierEntity.Role.RIFLEMAN, 6, 0, 28, 9);
			soldier(SoldierEntity.Role.GUNNER, 0, 0, 24, 9);
			// plaza
			soldier(SoldierEntity.Role.RIFLEMAN, -4, 0, 14, 9);
			soldier(SoldierEntity.Role.RIFLEMAN, 4, 0, 6, 9);
			// apron and hangar
			soldier(SoldierEntity.Role.RIFLEMAN, -34, 0, -5, 10);
			soldier(SoldierEntity.Role.RIFLEMAN, -22, 0, -5, 10);
			soldier(SoldierEntity.Role.GUNNER, 0, 0, -6, 10);
			// barracks and headquarters
			soldier(SoldierEntity.Role.GUNNER, -40, 0, 19, 9);
			soldier(SoldierEntity.Role.GUNNER, -16, 0, 19, 9);
			soldier(SoldierEntity.Role.MEDIC, -28, 0, 17, 9);
			soldier(SoldierEntity.Role.RIFLEMAN, 14, 0, 25, 8);
			soldier(SoldierEntity.Role.RIFLEMAN, 22, 0, 25, 8);
			// motor pool
			soldier(SoldierEntity.Role.RIFLEMAN, 20, 0, 14, 9);
			soldier(SoldierEntity.Role.RIFLEMAN, 40, 0, 3, 9);
		}

		private void soldier(SoldierEntity.Role role, int f, int y, int r, int radius) {
			SoldierEntity soldier = spawn(ModEntities.SOLDIER, f, y, r, facing.toYRot());
			if (soldier == null) {
				return;
			}
			soldier.setup(team, role);
			soldier.setGarrison(true);
			soldier.orderGuard(at(f, y, r), radius);
			level.addFreshEntity(soldier);
		}
	}
}
