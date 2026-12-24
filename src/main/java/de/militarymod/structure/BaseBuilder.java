package de.militarymod.structure;

import de.militarymod.block.AirDefenseBlockEntity;
import de.militarymod.block.CramBlockEntity;
import de.militarymod.block.LandmineBlock;
import de.militarymod.block.ModBlocks;
import de.militarymod.block.SamSiteBlockEntity;
import de.militarymod.block.SentryTurretBlockEntity;
import de.militarymod.entity.FighterJetEntity;
import de.militarymod.entity.ModEntities;
import de.militarymod.entity.SoldierEntity;
import de.militarymod.entity.TankEntity;
import de.militarymod.team.Team;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.resources.ResourceKey;
import net.minecraft.tags.BlockTags;
import net.minecraft.util.RandomSource;
import net.minecraft.world.RandomizableContainer;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.item.DyeColor;
import net.minecraft.world.level.WorldGenLevel;
import net.minecraft.world.level.block.BedBlock;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.ChestBlock;
import net.minecraft.world.level.block.CrossCollisionBlock;
import net.minecraft.world.level.block.LadderBlock;
import net.minecraft.world.level.block.LanternBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BedPart;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.levelgen.structure.BoundingBox;
import net.minecraft.world.level.storage.loot.LootTable;
import net.minecraft.world.phys.Vec3;

/**
 * Procedural military base, the big sibling of the outpost: a walled compound of 233 x 151 blocks with a 225 block runway
 * (25 wide), an apron that doubles as taxiway, three roomy hangars with 11 parking places (fighters, A-10s, heavy bombers), a
 * control tower, pads for four helicopters and two strike jets, a service road, four barracks, a mess, an infirmary,
 * headquarters, a communications building, a motor pool with tanks and convoy vehicles, a parade ground, an ammunition depot, a
 * fuel farm, SAM batteries, C-RAM guns, sentry nests and ten watchtowers. A minefield rings the walls; the lanes at the gate and in
 * front of the runway ends stay clear.
 * The geometry that pilots need (stalls, taxi routes) is in {@link BaseLayout}. Local frame like the carrier's: f runs along
 * the runway, r to the right, y is relative to the first block above the base floor.
 */
public final class BaseBuilder {
	/** The structure's area reaches this far from the centre along the runway and across it (minefield included). */
	public static final int REACH_F = 124;
	/** North (behind the gate) and south (behind the runway). A structure may reach 8 chunks from its start chunk. */
	public static final int REACH_RN = 70;
	public static final int REACH_RS = 100;
	/** Blocks below and above the floor that belong to the structure's area. */
	public static final int DEPTH = 14;
	public static final int HEIGHT = 32;
	private static final int WALL_F = BaseLayout.WALL_F;
	private static final int WALL_R = BaseLayout.WALL_R;
	private static final int PLATFORM_F = WALL_F + 1;
	private static final int WALL_RS = BaseLayout.WALL_RS;
	private static final int PLATFORM_R = WALL_R + 1;
	private static final int PLATFORM_RS = WALL_RS + 1;
	private static final int FRONT = BaseLayout.HANGAR_FRONT;
	private static final int BACK = BaseLayout.HANGAR_BACK;
	/** The control tower stands in the gap between the A-10 hangar and the bomber hangar. */
	private static final int TOWER_F = 21;
	private static final int TOWER_R = -14;
	/** Inner compound: rows of buildings along the service road (r 16..27) and the yards behind them. */
	private static final int ROW_R0 = 16;
	private static final int ROW_R1 = 27;
	private static final Set<Integer> STALL_F = stallColumns();

	/** A chest the piece has to place (it needs the structure's loot machinery): position and the side it faces. */
	public record ChestSpot(BlockPos pos, Direction facing) {}

	private BaseBuilder() {}

	private static Set<Integer> stallColumns() {
		Set<Integer> set = new HashSet<>();
		for (BaseLayout.Stall stall : BaseLayout.stalls()) {
			set.add(stall.f());
		}
		return set;
	}

	public static BoundingBox bounds(BlockPos origin, Direction facing) {
		BlockPos a = CarrierBuilder.local(origin, facing, -REACH_F, -DEPTH, -REACH_RS);
		BlockPos b = CarrierBuilder.local(origin, facing, REACH_F, HEIGHT, REACH_RN);
		return BoundingBox.fromCorners(a, b);
	}

	/** The supply chests: one at the back wall of each hangar, two in the headquarters, one in the mess and one in the depot. */
	public static List<ChestSpot> chests(BlockPos origin, Direction facing) {
		Direction left = facing.getCounterClockWise();
		List<ChestSpot> list = new ArrayList<>();
		for (BaseLayout.Hangar hangar : BaseLayout.HANGARS) {
			list.add(new ChestSpot(CarrierBuilder.local(origin, facing, hangar.f0() + 3, 0, BACK - 1), left));
		}
		list.add(new ChestSpot(CarrierBuilder.local(origin, facing, 15, 0, ROW_R1 - 1), left));
		list.add(new ChestSpot(CarrierBuilder.local(origin, facing, 33, 0, ROW_R1 - 1), left));
		list.add(new ChestSpot(CarrierBuilder.local(origin, facing, -35, 0, ROW_R1 - 1), left));
		list.add(new ChestSpot(CarrierBuilder.local(origin, facing, 40, 0, 44), left));
		return list;
	}

	/** Whoever stands here (the middle of the parade ground, between the flags) and holds it, takes the base. */
	public static BlockPos commandPost(BlockPos origin, Direction facing) {
		return CarrierBuilder.local(origin, facing, 0, 0, 44);
	}

	/** Builds the part of the base that lies in {@code chunkBB}. */
	public static void build(WorldGenLevel level, BoundingBox chunkBB, BlockPos origin, Direction facing, Team team) {
		new Site(level, chunkBB, origin, facing, team).build();
	}

	static DyeColor dye(Team team) {
		return switch (team) {
			case RED -> DyeColor.RED;
			case BLUE -> DyeColor.BLUE;
			case GREEN -> DyeColor.GREEN;
			case YELLOW -> DyeColor.YELLOW;
		};
	}

	/**
	 * One base in one chunk, with the tools to draw it in the base's own frame. The other military places of the world
	 * (airports, harbours, naval bases, islands) are drawn with the same tools.
	 */
	static class Site {
		final WorldGenLevel level;
		final BoundingBox box;
		final BlockPos origin;
		final Direction facing;
		final Direction right;
		final Direction left;
		final Team team;
		final BlockState air = Blocks.AIR.defaultBlockState();
		final BlockState light = concrete(DyeColor.LIGHT_GRAY);
		final BlockState gray = concrete(DyeColor.GRAY);
		final BlockState white = concrete(DyeColor.WHITE);
		final BlockState black = concrete(DyeColor.BLACK);
		final BlockState yellow = concrete(DyeColor.YELLOW);
		final BlockState flag;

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

		static BlockState concrete(DyeColor color) {
			return Blocks.CONCRETE.pick(color).defaultBlockState();
		}

		BlockPos at(int f, int y, int r) {
			return CarrierBuilder.local(origin, facing, f, y, r);
		}

		/** A supply chest that opens towards {@code front}. */
		void chest(int f, int y, int r, Direction front, ResourceKey<LootTable> table) {
			BlockPos p = at(f, y, r);
			if (box.isInside(p)) {
				level.setBlock(p, Blocks.CHEST.defaultBlockState().setValue(ChestBlock.FACING, front), 2);
				RandomizableContainer.setBlockEntityLootTable(level, RandomSource.create(p.asLong() * 0x9E3779B97F4A7C15L), p, table);
			}
		}

		void set(int f, int y, int r, BlockState state) {
			BlockPos p = at(f, y, r);
			if (box.isInside(p)) {
				level.setBlock(p, state, 2);
			}
		}

		/** The same number in every chunk that builds a piece of this base: variation without seams. */
		int noise(int f, int r, int salt) {
			long h = origin.asLong() * 0x9E3779B97F4A7C15L + f * 0xC2B2AE3D27D4EB4FL + r * 0x165667B19E3779F9L + salt * 0x27D4EB2F165667C5L;
			h ^= h >>> 32;
			h *= 0xD6E8FEB86659FD93L;
			h ^= h >>> 32;
			return (int) (h & 0x7FFFFFFFL);
		}

		/** The world direction of a local step: (1,0) ahead, (-1,0) back, (0,1) right, (0,-1) left. */
		Direction dirOf(int df, int dr) {
			if (df != 0) {
				return df > 0 ? facing : facing.getOpposite();
			}
			return dr > 0 ? right : left;
		}

		/** Does the box f0..f1 x r0..r1 (local) reach into the chunk that is being built? */
		boolean touches(int f0, int f1, int r0, int r1) {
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

		void fill(int f0, int f1, int y0, int y1, int r0, int r1, BlockState state) {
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

		/** Paves a rectangle (the floor layer, one block below the first walkable block). */
		void floor(int f0, int f1, int r0, int r1, BlockState state) {
			fill(f0, f1, -1, -1, r0, r1, state);
		}

		void build() {
			groundwork();
			perimeter();
			for (BaseLayout.Hangar hangar : BaseLayout.HANGARS) {
				hangar(hangar);
			}
			controlTower();
			compound();
			defences();
			mines();
			aircraft();
			vehicles();
			soldiers();
		}

		// ------------------------------------------------------------------ ground

		boolean softGround(BlockState state) {
			return state.isAir() || state.canBeReplaced() || !state.getFluidState().isEmpty() || state.is(BlockTags.LEAVES) || state.is(BlockTags.LOGS);
		}

		/** Clears the airspace, fills holes below the platform with stone and lays the floor, column by column. */
		void groundwork() {
			BlockState stone = Blocks.STONE.defaultBlockState();
			for (int x = box.minX(); x <= box.maxX(); x++) {
				for (int z = box.minZ(); z <= box.maxZ(); z++) {
					int dx = x - origin.getX();
					int dz = z - origin.getZ();
					int f = dx * facing.getStepX() + dz * facing.getStepZ();
					int r = dx * right.getStepX() + dz * right.getStepZ();
					if (Math.abs(f) > PLATFORM_F || r > PLATFORM_R || r < -PLATFORM_RS) {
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

		/** The rows (r) of lamps in a hangar: in the floor and in the roof. */
		static boolean isLampRow(int r) {
			return r == -24 || r == -13 || r == -2;
		}

		BlockState floorBlock(int f, int r) {
			int af = Math.abs(f);
			int half = BaseLayout.RUNWAY_HALF;
			if (r >= BaseLayout.RUNWAY_R0 && r <= BaseLayout.RUNWAY_R1 && af <= half) {
				// runway: edge lights, edge lines, a dashed centre line, "piano keys" at both ends, touchdown bars and aiming point bars
				if ((r == BaseLayout.RUNWAY_R0 || r == BaseLayout.RUNWAY_R1) && Math.floorMod(f, 8) == 0) {
					return Blocks.SEA_LANTERN.defaultBlockState();
				}
				int off = Math.abs(r - BaseLayout.RUNWAY_MID);
				if (af >= half - 6 && af <= half - 3 && r > BaseLayout.RUNWAY_R0 && r < BaseLayout.RUNWAY_R1 && Math.floorMod(r, 2) == 1) {
					return white;
				}
				if (af >= half - 36 && af <= half - 30 && off >= 3 && off <= 5) {
					return white;
				}
				if (af >= 16 && af <= 22 && off >= 4 && off <= 6) {
					return white; // where the pilots touch down
				}
				if (af >= half - 56 && af <= half - 52 && off >= 3 && off <= 4) {
					return white;
				}
				if (r == BaseLayout.RUNWAY_R0 + 1 || r == BaseLayout.RUNWAY_R1 - 1) {
					return white;
				}
				if (r == BaseLayout.RUNWAY_MID && af <= half - 10 && Math.floorMod(f, 8) < 5) {
					return white;
				}
				return black;
			}
			if (r >= BaseLayout.RUNWAY_R0 - 3 && r < BaseLayout.RUNWAY_R0 && af <= half) {
				return light; // shoulder
			}
			if (r >= BaseLayout.LANE_R0 && r <= BaseLayout.LANE_R1 && af <= WALL_F) {
				// apron and taxiway: hold-short line, dashed centre line, guide line from every stall
				if (r == BaseLayout.LANE_R0) {
					return yellow;
				}
				if (r == BaseLayout.LANE_MID && Math.floorMod(f, 4) < 3) {
					return yellow;
				}
				if (r >= BaseLayout.LANE_MID && STALL_F.contains(f)) {
					return yellow;
				}
				if (r == BaseLayout.LANE_R0 + 2 && Math.floorMod(f, 16) == 8) {
					return Blocks.SEA_LANTERN.defaultBlockState(); // apron lights (no monsters at night)
				}
				return light;
			}
			if (r >= FRONT && r <= BACK && af <= WALL_F) {
				for (BaseLayout.Hangar hangar : BaseLayout.HANGARS) {
					if (f >= hangar.f0() && f <= hangar.f1()) {
						// floor lamps: the roof alone is too high to keep monsters out of the hall
						if (isLampRow(r) && Math.floorMod(f - hangar.f0(), 8) == 4) {
							return Blocks.SEA_LANTERN.defaultBlockState();
						}
						return STALL_F.contains(f) && r <= FRONT + 3 ? yellow : gray;
					}
				}
				return Blocks.POLISHED_ANDESITE.defaultBlockState();
			}
			if (r >= 8 && r <= 13 && af <= WALL_F) {
				if (r == 13 && Math.floorMod(f, 16) == 8) {
					return Blocks.SEA_LANTERN.defaultBlockState();
				}
				return r == 10 && Math.floorMod(f, 6) < 3 ? white : gray;
			}
			if (r == 7 || r == 14 || r == 15) {
				return light;
			}
			if (af <= 3 && r >= 14 && r <= WALL_R) {
				return f == 0 && Math.floorMod(r, 4) < 2 ? yellow : gray;
			}
			int n = noise(f, r, 1) % 100;
			return n < 35 ? Blocks.GRAVEL.defaultBlockState()
				: n < 65 ? Blocks.COBBLESTONE.defaultBlockState()
				: n < 85 ? Blocks.ANDESITE.defaultBlockState() : Blocks.MOSSY_COBBLESTONE.defaultBlockState();
		}

		// ------------------------------------------------------------------ perimeter

		BlockState bars(Direction a, Direction b) {
			BlockState s = Blocks.IRON_BARS.defaultBlockState();
			s = s.setValue(CrossCollisionBlock.PROPERTY_BY_DIRECTION.get(a), true);
			return s.setValue(CrossCollisionBlock.PROPERTY_BY_DIRECTION.get(b), true);
		}

		/** Concrete wall with a fence on top; open at the gate (north) and at both ends of the runway. */
		void perimeter() {
			BlockState alongF = bars(facing, facing.getOpposite());
			BlockState alongR = bars(right, left);
			for (int f = -WALL_F; f <= WALL_F; f++) {
				for (int r : new int[] {-WALL_RS, WALL_R}) {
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
			for (int r = -WALL_RS + 1; r < WALL_R; r++) {
				if (r >= BaseLayout.RUNWAY_R0 - 1 && r <= BaseLayout.LANE_R0) {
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
			for (int[] tower : WATCHTOWERS) {
				watchtower(tower[0], tower[1], tower[2], tower[3], 9);
			}
		}

		/** Ten watchtowers: (f, r, door df, door dr). */
		static final int[][] WATCHTOWERS = {
			{-113, -89, 0, 1}, {113, -89, 0, 1}, {-113, 55, 0, -1}, {113, 55, 0, -1},
			{-58, 55, 0, -1}, {58, 55, 0, -1}, {-70, -89, 0, 1}, {70, -89, 0, 1},
			{-30, -89, 0, 1}, {30, -89, 0, 1}};

		/** Does the local cell belong to the ring of a 5 x 5 platform? */
		static boolean inRing(int df, int dr) {
			return Math.abs(df) <= 2 && Math.abs(dr) <= 2 && Math.max(Math.abs(df), Math.abs(dr)) == 2;
		}

		BlockState ringBars(int df, int dr) {
			BlockState s = Blocks.IRON_BARS.defaultBlockState();
			s = connect(s, facing, inRing(df + 1, dr));
			s = connect(s, facing.getOpposite(), inRing(df - 1, dr));
			s = connect(s, right, inRing(df, dr + 1));
			return connect(s, left, inRing(df, dr - 1));
		}

		static BlockState connect(BlockState state, Direction side, boolean connected) {
			return connected ? state.setValue(CrossCollisionBlock.PROPERTY_BY_DIRECTION.get(side), true) : state;
		}

		/** Concrete watchtower: hollow shaft of height {@code h} with a ladder, lookout platform, railing and roof. */
		void watchtower(int cf, int cr, int doorDf, int doorDr, int h) {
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

		// ------------------------------------------------------------------ hangars

		boolean isPillar(BaseLayout.Hangar hangar, int f) {
			for (int p : hangar.pillars()) {
				if (p == f) {
					return true;
				}
			}
			return false;
		}

		/** The height of the roof above row r: a gable over the 35 deep hall, high enough for the tail of a heavy bomber. */
		static int roofHeight(int r) {
			int mid = (FRONT + BACK) / 2;
			int half = (BACK - FRONT) / 2;
			return 11 + (half - Math.abs(r - mid)) / 3;
		}

		/** A hangar hall: open towards the apron between the pillars, gable roof with lamps, a workshop at the back wall. */
		void hangar(BaseLayout.Hangar hangar) {
			int f0 = hangar.f0();
			int f1 = hangar.f1();
			if (!touches(f0, f1, FRONT, BACK)) {
				return;
			}
			for (int f = f0; f <= f1; f++) {
				for (int r = FRONT; r <= BACK; r++) {
					int roof = roofHeight(r);
					boolean end = f == f0 || f == f1;
					boolean back = r == BACK;
					boolean front = r == FRONT;
					for (int y = 0; y <= roof; y++) {
						BlockState s;
						if (y == roof) {
							// lamps in the roof
							s = isLampRow(r) && Math.floorMod(f - f0, 8) == 4 ? Blocks.SEA_LANTERN.defaultBlockState() : light;
						} else if (end || back) {
							s = light;
						} else if (front) {
							if (y == 10) {
								s = flag;
							} else if (y > 10 || isPillar(hangar, f)) {
								s = light;
							} else {
								s = air;
							}
						} else {
							continue;
						}
						set(f, y, r, s);
					}
				}
			}
			// workshop along the back wall; the supply chest at (f0 + 3, 0, 5) is placed by the piece
			set(f0 + 5, 0, BACK - 1, Blocks.CRAFTING_TABLE.defaultBlockState());
			set(f0 + 6, 0, BACK - 1, Blocks.ANVIL.defaultBlockState());
			set(f0 + 7, 0, BACK - 1, Blocks.GRINDSTONE.defaultBlockState());
			for (int f = f0 + 10; f <= f1 - 4; f += 4) {
				set(f, 0, BACK - 1, Blocks.BARREL.defaultBlockState());
				if (noise(f, hangar.f0(), 7) % 2 == 0) {
					set(f, 1, BACK - 1, Blocks.BARREL.defaultBlockState());
				}
			}
		}

		// ------------------------------------------------------------------ control tower

		void controlTower() {
			int cf = TOWER_F;
			int cr = TOWER_R;
			if (!touches(cf - 6, cf + 6, cr - 6, cr + 6)) {
				return;
			}
			// shaft 5 x 5, hollow, y 0..16, the door faces the apron
			for (int df = -2; df <= 2; df++) {
				for (int dr = -2; dr <= 2; dr++) {
					if (Math.abs(df) != 2 && Math.abs(dr) != 2) {
						continue;
					}
					boolean corner = Math.abs(df) == 2 && Math.abs(dr) == 2;
					for (int y = 0; y <= 16; y++) {
						BlockState s = corner ? gray : light;
						if (df == 0 && dr == -2 && y <= 1) {
							s = air;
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

		// ------------------------------------------------------------------ inner compound

		enum Use { BARRACKS, MESS, INFIRMARY, HEADQUARTERS, COMMS }

		void compound() {
			building(-96, -77, ROW_R0, ROW_R1, -87, Use.BARRACKS);
			building(-73, -54, ROW_R0, ROW_R1, -64, Use.BARRACKS);
			building(-50, -33, ROW_R0, ROW_R1, -42, Use.MESS);
			building(-29, -12, ROW_R0, ROW_R1, -21, Use.INFIRMARY);
			building(12, 36, ROW_R0, ROW_R1, 23, Use.HEADQUARTERS);
			building(40, 52, ROW_R0, ROW_R1, 45, Use.COMMS);
			building(56, 75, ROW_R0, ROW_R1, 65, Use.BARRACKS);
			building(79, 98, ROW_R0, ROW_R1, 88, Use.BARRACKS);
			motorPool();
			parade();
			depot();
			fuelFarm();
			for (BaseLayout.Pad pad : BaseLayout.PADS) {
				landingPad(pad);
			}
		}

		/** A square pad with a white border and corner lamps: an "H" for a helicopter, a stripe for a jet. */
		void landingPad(BaseLayout.Pad pad) {
			int cf = pad.f();
			int cr = pad.r();
			if (!touches(cf - 6, cf + 6, cr - 6, cr + 6)) {
				return;
			}
			floor(cf - 5, cf + 5, cr - 5, cr + 5, gray);
			floor(cf - 5, cf + 5, cr - 5, cr - 5, white);
			floor(cf - 5, cf + 5, cr + 5, cr + 5, white);
			floor(cf - 5, cf - 5, cr - 5, cr + 5, white);
			floor(cf + 5, cf + 5, cr - 5, cr + 5, white);
			if (pad.kind() == BaseLayout.Kind.HELICOPTER) {
				floor(cf - 2, cf - 2, cr - 3, cr + 3, white);
				floor(cf + 2, cf + 2, cr - 3, cr + 3, white);
				floor(cf - 2, cf + 2, cr, cr, white);
			} else {
				floor(cf, cf, cr - 4, cr + 4, white);
			}
			for (int df : new int[] {-5, 5}) {
				for (int dr : new int[] {-5, 5}) {
					floor(cf + df, cf + df, cr + dr, cr + dr, Blocks.SEA_LANTERN.defaultBlockState());
				}
			}
		}

		BlockState bed(Direction head, boolean isHead, DyeColor color) {
			return Blocks.BED.pick(color).defaultBlockState().setValue(BedBlock.FACING, head).setValue(BedBlock.PART, isHead ? BedPart.HEAD : BedPart.FOOT);
		}

		/** A bed with its foot at local (f, r) and its head one block further in direction (df, dr). */
		void bedAt(int f, int r, int df, int dr, DyeColor color) {
			Direction head = dirOf(df, dr);
			set(f, 0, r, bed(head, false, color));
			set(f + df, 0, r + dr, bed(head, true, color));
		}

		/**
		 * A low concrete building with a flat roof; the door is in the south wall (r0) at {@code doorF}. The inside depends on the
		 * use: bunk beds in the colour of the team (barracks), tables and a kitchen (mess), white beds (infirmary), desks and chests
		 * (headquarters), radio desks under the antenna (communications).
		 */
		void building(int f0, int f1, int r0, int r1, int doorF, Use use) {
			if (!touches(f0, f1, r0, r1)) {
				return;
			}
			floor(f0, f1, r0, r1, Blocks.POLISHED_ANDESITE.defaultBlockState());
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
					set(f, 5, r, wall ? light : gray);
					if (!wall && Math.floorMod(f - f0, 6) == 3 && Math.floorMod(r - r0, 4) == 2) {
						set(f, 4, r, Blocks.SEA_LANTERN.defaultBlockState());
					}
				}
			}
			switch (use) {
				case BARRACKS -> {
					// two rows of beds, heads at the walls; the door and the way in stay free
					for (int f = f0 + 2; f <= f1 - 2; f += 2) {
						bedAt(f, r1 - 2, 0, 1, dye(team));
						if (Math.abs(f - doorF) > 2) {
							bedAt(f, r0 + 2, 0, -1, DyeColor.WHITE);
						}
						if (f % 4 == 0) {
							set(f + 1, 0, r1 - 1, Blocks.BARREL.defaultBlockState());
						}
					}
				}
				case INFIRMARY -> {
					for (int f = f0 + 2; f <= f1 - 2; f += 3) {
						bedAt(f, r1 - 2, 0, 1, DyeColor.WHITE);
						set(f + 1, 0, r1 - 1, Blocks.CARPET.pick(DyeColor.WHITE).defaultBlockState());
					}
					set(f0 + 2, 0, r0 + 2, Blocks.CAULDRON.defaultBlockState());
					set(f1 - 2, 0, r0 + 2, Blocks.BARREL.defaultBlockState());
				}
				case MESS -> {
					// tables (a fence post with a pressure plate), the kitchen along the back wall
					for (int f = f0 + 3; f <= f1 - 3; f += 4) {
						for (int r = r0 + 3; r <= r1 - 5; r += 3) {
							set(f, 0, r, Blocks.OAK_FENCE.defaultBlockState());
							set(f, 1, r, Blocks.OAK_PRESSURE_PLATE.defaultBlockState());
						}
					}
					for (int f = f0 + 2; f <= f1 - 2; f += 2) {
						set(f, 0, r1 - 1, f % 4 == 0 ? Blocks.SMOKER.defaultBlockState() : Blocks.BARREL.defaultBlockState());
					}
					set(f0 + 2, 0, r1 - 2, Blocks.CRAFTING_TABLE.defaultBlockState());
					// the supply chest at (-35, 0, ROW_R1 - 1) is placed by the piece
				}
				case HEADQUARTERS -> {
					// desks along the back wall (the two chests are placed by the piece), a map table in the middle
					for (int f = f0 + 2; f <= f1 - 2; f += 2) {
						if (f != 15 && f != 33) {
							set(f, 0, r1 - 1, Blocks.CRAFTING_TABLE.defaultBlockState());
						}
					}
					for (int f = f0 + 4; f <= f1 - 4; f += 4) {
						set(f, 0, (r0 + r1) / 2, Blocks.LECTERN.defaultBlockState());
					}
					set(f0 + 2, 0, r0 + 2, Blocks.BARREL.defaultBlockState());
					set(f1 - 2, 0, r0 + 2, Blocks.BARREL.defaultBlockState());
				}
				case COMMS -> {
					for (int f = f0 + 2; f <= f1 - 2; f += 2) {
						set(f, 0, r1 - 1, Blocks.LECTERN.defaultBlockState());
					}
					set((f0 + f1) / 2, 6, (r0 + r1) / 2, ModBlocks.RADAR_STATION.defaultBlockState());
					for (int y = 6; y <= 11; y++) {
						set(f1, y, r1, Blocks.END_ROD.defaultBlockState());
					}
				}
			}
		}

		// ------------------------------------------------------------------ motor pool, parade ground, depots

		/** A carport: a slab roof on posts, open on all sides. */
		void carport(int f0, int f1, int r0, int r1) {
			if (!touches(f0, f1, r0, r1)) {
				return;
			}
			BlockState slab = Blocks.CONCRETE_SLAB.pick(DyeColor.GRAY).defaultBlockState();
			floor(f0, f1, r0, r1, gray);
			for (int f = f0; f <= f1; f++) {
				for (int r = r0; r <= r1; r++) {
					boolean post = (f == f0 || f == f1 || Math.floorMod(f - f0, 8) == 0) && (r == r0 || r == r1);
					if (post) {
						fill(f, f, 0, 3, r, r, light);
					}
					set(f, 4, r, f == f0 || f == f1 || r == r0 || r == r1 ? light : slab);
				}
			}
			for (int f = f0 + 4; f <= f1 - 4; f += 8) {
				set(f, 3, (r0 + r1) / 2, Blocks.LANTERN.defaultBlockState().setValue(LanternBlock.HANGING, true));
			}
		}

		void motorPool() {
			if (!touches(-96, -40, 32, 55)) {
				return;
			}
			floor(-96, -40, 32, 55, gray);
			for (int row : new int[] {35, 46}) {
				carport(-94, -70, row, row + 7);
				carport(-66, -42, row, row + 7);
			}
			// barrels and a workbench at the end of the yard
			for (int f = -60; f <= -44; f += 2) {
				set(f, 0, 55, Blocks.BARREL.defaultBlockState());
			}
			set(-62, 0, 55, Blocks.ANVIL.defaultBlockState());
			set(-64, 0, 55, Blocks.GRINDSTONE.defaultBlockState());
		}

		/** The parade ground in front of the gate with flagpoles. */
		void parade() {
			if (!touches(-34, 34, 32, 56)) {
				return;
			}
			floor(-34, 34, 32, 56, Blocks.POLISHED_ANDESITE.defaultBlockState());
			floor(-34, 34, 32, 32, white);
			floor(-34, 34, 56, 56, white);
			floor(-34, -34, 32, 56, white);
			floor(34, 34, 32, 56, white);
			floor(-4, 4, 40, 48, flag);
			for (int f : new int[] {-12, 0, 12}) {
				for (int y = 0; y <= 9; y++) {
					set(f, y, 52, Blocks.IRON_BARS.defaultBlockState());
				}
				set(f, 10, 52, Blocks.BANNER.pick(dye(team)).defaultBlockState());
			}
		}

		/** Ammunition and fuel depot: a walled yard full of barrels. */
		void depot() {
			if (!touches(38, 58, 34, 46)) {
				return;
			}
			floor(38, 58, 34, 46, light);
			fill(38, 58, 0, 1, 34, 34, light);
			fill(38, 58, 0, 1, 46, 46, light);
			fill(38, 38, 0, 1, 34, 46, light);
			fill(58, 58, 0, 1, 34, 46, light);
			for (int f = 40; f <= 56; f += 2) {
				for (int r = 37; r <= 43; r += 2) {
					set(f, 0, r, Blocks.BARREL.defaultBlockState());
					if (noise(f, r, 6) % 3 == 0) {
						set(f, 1, r, Blocks.BARREL.defaultBlockState());
					}
				}
			}
			for (int y = 0; y <= 1; y++) {
				set(47, y, 34, air); // gap in the south wall
				set(48, y, 34, air);
			}
			// the chest at (40, 0, 44) is placed by the piece
			set(40, 0, 43, air);
			set(40, 0, 45, air);
		}

		/** The fuel farm: three tank cylinders with a catwalk on top. */
		void fuelFarm() {
			if (!touches(62, 98, 32, 56)) {
				return;
			}
			floor(62, 98, 32, 56, gray);
			tank(72, 40, 5, 7);
			tank(86, 40, 5, 7);
			tank(79, 51, 5, 7);
			for (int f = 66; f <= 96; f += 3) {
				set(f, 0, 33, Blocks.BARREL.defaultBlockState());
			}
		}

		void tank(int cf, int cr, int radius, int height) {
			if (!touches(cf - radius, cf + radius, cr - radius, cr + radius)) {
				return;
			}
			for (int df = -radius; df <= radius; df++) {
				for (int dr = -radius; dr <= radius; dr++) {
					int d2 = df * df + dr * dr;
					if (d2 > radius * radius + 1) {
						continue;
					}
					boolean shell = d2 > (radius - 1) * (radius - 1);
					for (int y = 0; y <= height; y++) {
						if (shell || y == height) {
							set(cf + df, y, cr + dr, y == 3 && shell ? flag : light);
						}
					}
				}
			}
			set(cf, height + 1, cr, Blocks.END_ROD.defaultBlockState());
		}

		// ------------------------------------------------------------------ air defence and sentry guns

		void defences() {
			for (int[] site : new int[][] {{-80, -84}, {-40, -84}, {0, -84}, {40, -84}, {80, -84}, {-30, 54}, {30, 54}}) {
				pad(site[0], site[1]);
				BlockPos pos = at(site[0], 0, site[1]);
				if (box.isInside(pos)) {
					level.setBlock(pos, ModBlocks.SAM_SITE.defaultBlockState(), 2);
					if (level.getBlockEntity(pos) instanceof SamSiteBlockEntity be) {
						be.setupBase(team, SamSiteBlockEntity.CAPACITY);
					}
				}
			}
			for (int[] site : new int[][] {{-20, -84}, {20, -84}}) {
				pad(site[0], site[1]);
				BlockPos battery = at(site[0], 0, site[1]);
				if (box.isInside(battery)) {
					level.setBlock(battery, ModBlocks.AIR_DEFENSE.defaultBlockState(), 2);
					if (level.getBlockEntity(battery) instanceof AirDefenseBlockEntity be) {
						be.load(AirDefenseBlockEntity.CAPACITY);
						be.setTeam(team);
					}
				}
			}
			// C-RAM guns: behind the control tower, along the runway and in the north yards
			for (int[] site : new int[][] {{TOWER_F, 2}, {-60, -80}, {60, -80}, {-106, -80}, {106, -80}, {-40, 50}, {40, 50}}) {
				pad(site[0], site[1]);
				BlockPos pos = at(site[0], 0, site[1]);
				if (box.isInside(pos)) {
					level.setBlock(pos, ModBlocks.CRAM.defaultBlockState(), 2);
					if (level.getBlockEntity(pos) instanceof CramBlockEntity be) {
						be.load(CramBlockEntity.CAPACITY / CramBlockEntity.ROUNDS_PER_ITEM);
						be.setTeam(team);
					}
				}
			}
			// sentry gun nests: both sides of the gate, along the north wall, at both ends of the runway
			nest(-9, 54, 0, 1);
			nest(9, 54, 0, 1);
			nest(-50, 52, 0, 1);
			nest(50, 52, 0, 1);
			nest(-112, -86, -1, 0);
			nest(112, -86, 1, 0);
			nest(-112, 12, -1, 0);
			nest(112, 12, 1, 0);
		}

		/** A low sandbag ring (stone bricks) under an air defence block. */
		void pad(int cf, int cr) {
			if (!touches(cf - 2, cf + 2, cr - 2, cr + 2)) {
				return;
			}
			BlockState brick = Blocks.STONE_BRICKS.defaultBlockState();
			for (int df = -2; df <= 2; df++) {
				for (int dr = -2; dr <= 2; dr++) {
					set(cf + df, -1, cr + dr, brick);
				}
			}
		}

		/** Raised sentry gun with a low parapet on the side it covers ((frontDf, frontDr) points outwards). */
		void nest(int cf, int cr, int frontDf, int frontDr) {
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

		// ------------------------------------------------------------------ minefield

		/**
		 * Mines on the ground around the walls, on a loose grid of 4 x 4 blocks: no two are closer than three blocks, so
		 * a single mine never sets off its neighbours. The gate lane and the lanes at both runway ends stay clear.
		 */
		void mines() {
			BlockState mine = ModBlocks.LANDMINE.defaultBlockState().setValue(LandmineBlock.TEAM, LandmineBlock.Marking.of(team));
			for (int cf = -32; cf <= 31; cf++) {
				for (int cr = -26; cr <= 17; cr++) {
					int n = noise(cf, cr, 3);
					if (n % 100 >= 45) {
						continue;
					}
					int f = cf * 4 + 1 + ((n >> 8) & 1);
					int r = cr * 4 + 1 + ((n >> 9) & 1);
					if (Math.abs(f) > REACH_F || r > REACH_RN || r < -REACH_RS) {
						continue;
					}
					if (Math.abs(f) <= WALL_F + 3 && r <= WALL_R + 3 && r >= -WALL_RS - 3) {
						continue;
					}
					if (r > 0 && Math.abs(f) <= 4 || r >= BaseLayout.RUNWAY_R0 - 4 && r <= BaseLayout.LANE_R0 + 2 && Math.abs(f) > WALL_F) {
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

		// ------------------------------------------------------------------ aircraft

		<T extends Mob> T spawn(EntityType<T> type, int f, int y, int r, float yaw) {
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

		/**
		 * One aircraft in every parking place, noses to the apron. Four fighters and two A-10s have a pilot in the cockpit who rolls
		 * out and takes off when a foe comes near (see AirPilot); the others stand there for the players to fly.
		 */
		@SuppressWarnings("unchecked")
		void aircraft() {
			float stallYaw = BaseLayout.stallYaw(facing);
			for (BaseLayout.Stall stall : BaseLayout.stalls()) {
				Mob mob = spawn((EntityType<Mob>) BaseLayout.typeOf(stall.kind()), stall.f(), 0, stall.r(), stallYaw);
				if (mob == null) {
					continue;
				}
				if (mob instanceof FighterJetEntity jet && BaseLayout.isJet(stall.kind())) {
					// the Raptor carries air-to-air missiles: six radar-guided ones and two heat seekers
					jet.setStores(stall.kind() == BaseLayout.Kind.WARTHOG || stall.kind() == BaseLayout.Kind.RAPTOR ? 6 : 4, 2);
					if (stall.pilot()) {
						SoldierEntity pilot = spawn(ModEntities.SOLDIER, stall.f(), 0, stall.r(), stallYaw);
						if (pilot != null) {
							pilot.setup(team, SoldierEntity.Role.RIFLEMAN);
							pilot.setGarrison(true);
							// the pilot must sit in the cockpit before the aircraft is saved into the chunk
							if (jet.seatPilot(pilot)) {
								pilot.orderGuard(at(stall.f(), 0, stall.r()), SoldierEntity.DEFAULT_GUARD_RADIUS);
								jet.assignToBase(origin, facing, stall);
							}
						}
					}
					level.addFreshEntityWithPassengers(jet);
				} else {
					level.addFreshEntity(mob);
				}
			}
			// helicopters and strike jets on their pads, noses to the runway
			for (BaseLayout.Pad pad : BaseLayout.PADS) {
				Mob mob = spawn((EntityType<Mob>) BaseLayout.typeOf(pad.kind()), pad.f(), 0, pad.r(), stallYaw);
				if (mob != null) {
					level.addFreshEntity(mob);
				}
			}
		}

		// ------------------------------------------------------------------ vehicles

		void vehicles() {
			float toHangars = left.toYRot();
			// first carport row: six tanks, they guard the base while nobody sits in them
			for (int f : new int[] {-90, -82, -74, -62, -54, -46}) {
				TankEntity tank = spawn(ModEntities.TANK, f, 0, 39, toHangars);
				if (tank != null) {
					tank.setGarrison(team);
					level.addFreshEntity(tank);
				}
			}
			// second row: troop carriers, recon jeeps, air defence, self-propelled howitzer, missile defence (for the players to drive)
			park(ModEntities.TROOP_CARRIER, -90, 50, toHangars);
			park(ModEntities.TROOP_CARRIER, -82, 50, toHangars);
			park(ModEntities.RECON_JEEP, -74, 50, toHangars);
			park(ModEntities.ANTI_AIR_VEHICLE, -62, 50, toHangars);
			park(ModEntities.SELF_PROPELLED_HOWITZER, -54, 50, toHangars);
			park(ModEntities.MISSILE_DEFENSE_VEHICLE, -46, 50, toHangars);
			park(ModEntities.COMMAND_VEHICLE, 24, 12, left.toYRot());
			park(ModEntities.RECON_JEEP, 30, 12, left.toYRot());
		}

		<T extends Mob> void park(EntityType<T> type, int f, int r, float yaw) {
			T vehicle = spawn(type, f, 0, r, yaw);
			if (vehicle != null) {
				level.addFreshEntity(vehicle);
			}
		}

		// ------------------------------------------------------------------ garrison

		void soldiers() {
			// snipers in the watchtowers (on the platform, next to the ladder) and in the control tower
			for (int[] tower : WATCHTOWERS) {
				soldier(SoldierEntity.Role.SNIPER, tower[0], 10, tower[1], 24);
			}
			soldier(SoldierEntity.Role.SNIPER, TOWER_F + 2, 18, TOWER_R, 24);
			// gate
			soldier(SoldierEntity.Role.RIFLEMAN, -6, 0, 56, 9);
			soldier(SoldierEntity.Role.RIFLEMAN, 6, 0, 56, 9);
			soldier(SoldierEntity.Role.GUNNER, 0, 0, 50, 9);
			// parade ground and avenue
			soldier(SoldierEntity.Role.RIFLEMAN, -10, 0, 44, 9);
			soldier(SoldierEntity.Role.RIFLEMAN, 10, 0, 44, 9);
			soldier(SoldierEntity.Role.RIFLEMAN, -20, 0, 38, 9);
			soldier(SoldierEntity.Role.RIFLEMAN, 20, 0, 38, 9);
			soldier(SoldierEntity.Role.RIFLEMAN, 0, 0, 30, 9);
			// apron, hangars, runway side and the helicopter pads
			for (int f : new int[] {-90, -45, 45, 90}) {
				soldier(SoldierEntity.Role.RIFLEMAN, f, 0, -35, 10);
			}
			soldier(SoldierEntity.Role.GUNNER, 5, 0, -36, 10);
			soldier(SoldierEntity.Role.RIFLEMAN, -100, 0, -4, 9);
			soldier(SoldierEntity.Role.RIFLEMAN, -34, 0, -4, 9);
			soldier(SoldierEntity.Role.RIFLEMAN, 50, 0, -4, 9);
			soldier(SoldierEntity.Role.RIFLEMAN, 100, 0, -4, 9);
			soldier(SoldierEntity.Role.RIFLEMAN, -40, 0, -81, 8);
			soldier(SoldierEntity.Role.RIFLEMAN, 40, 0, -81, 8);
			soldier(SoldierEntity.Role.GUNNER, -104, 0, 40, 9);
			soldier(SoldierEntity.Role.GUNNER, 104, 0, 40, 9);
			// barracks, mess, infirmary, headquarters, communications
			soldier(SoldierEntity.Role.GUNNER, -86, 0, 20, 8);
			soldier(SoldierEntity.Role.GUNNER, -63, 0, 20, 8);
			soldier(SoldierEntity.Role.RIFLEMAN, -40, 0, 20, 8);
			soldier(SoldierEntity.Role.MEDIC, -20, 0, 20, 8);
			soldier(SoldierEntity.Role.MEDIC, -16, 0, 24, 8);
			soldier(SoldierEntity.Role.RIFLEMAN, 18, 0, 20, 8);
			soldier(SoldierEntity.Role.RIFLEMAN, 28, 0, 22, 8);
			soldier(SoldierEntity.Role.RIFLEMAN, 46, 0, 21, 8);
			soldier(SoldierEntity.Role.GUNNER, 66, 0, 20, 8);
			soldier(SoldierEntity.Role.GUNNER, 89, 0, 20, 8);
			// motor pool, depot, fuel farm
			soldier(SoldierEntity.Role.RIFLEMAN, -70, 0, 44, 9);
			soldier(SoldierEntity.Role.RIFLEMAN, -52, 0, 44, 9);
			soldier(SoldierEntity.Role.RIFLEMAN, 48, 0, 40, 9);
			soldier(SoldierEntity.Role.RIFLEMAN, 60, 0, 31, 9);
			soldier(SoldierEntity.Role.RIFLEMAN, 78, 0, 45, 9);
			soldier(SoldierEntity.Role.RIFLEMAN, 92, 0, 36, 9);
		}

		void soldier(SoldierEntity.Role role, int f, int y, int r, int radius) {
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
