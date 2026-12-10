package de.militarymod.structure;

import de.militarymod.block.LandmineBlock;
import de.militarymod.block.ModBlocks;
import de.militarymod.block.SentryTurretBlockEntity;
import de.militarymod.entity.ModEntities;
import de.militarymod.entity.SoldierEntity;
import de.militarymod.team.Team;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.tags.BlockTags;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.item.DyeColor;
import net.minecraft.world.level.WorldGenLevel;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.CrossCollisionBlock;
import net.minecraft.world.level.block.LadderBlock;
import net.minecraft.world.level.block.LanternBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.levelgen.structure.BoundingBox;

/**
 * Procedural enemy outpost. Local frame like the carrier's: f runs forward (the gate is at f = +11), r to the right,
 * y is relative to the first block above the camp floor. The camp is a walled yard of 23 x 23 blocks with a watchtower,
 * a sentry gun nest, a hut with the loot chest, a flag, and a minefield around it (the lane in front of the gate is clear).
 */
public final class OutpostBuilder {
	/** The structure's area reaches this far from the centre in every direction (minefield included). */
	public static final int REACH = 20;
	/** The yard: walls stand at this distance from the centre. */
	private static final int WALL = 11;
	/** Flat platform (foundation, floor) under the yard and a one-block apron around the walls. */
	private static final int PLATFORM = 12;
	/** Blocks below and above the floor that belong to the structure's area. */
	private static final int DEPTH = 9;
	private static final int HEIGHT = 14;
	/** Rounds in the sentry gun, and the position of the hut (centre) with the chest. */
	private static final int TURRET_ROUNDS = 192;
	private static final int HUT_F = -8;
	private static final int HUT_R = -8;
	private static final int TOWER_F = -8;
	private static final int TOWER_R = 8;
	private static final int NEST_F = 8;
	private static final int NEST_R = -8;

	private OutpostBuilder() {}

	public static BoundingBox bounds(BlockPos origin) {
		return new BoundingBox(origin.getX() - REACH, origin.getY() - DEPTH, origin.getZ() - REACH,
			origin.getX() + REACH, origin.getY() + HEIGHT, origin.getZ() + REACH);
	}

	/** Where the supply chest stands (inside the hut, against the back wall). */
	public static BlockPos chestPos(BlockPos origin, Direction facing) {
		return CarrierBuilder.local(origin, facing, HUT_F - 1, 0, HUT_R);
	}

	/** Builds the part of the outpost that lies in {@code chunkBB}. */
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
		private final Team team;
		private final BlockState air = Blocks.AIR.defaultBlockState();

		Site(WorldGenLevel level, BoundingBox box, BlockPos origin, Direction facing, Team team) {
			this.level = level;
			this.box = box;
			this.origin = origin;
			this.facing = facing;
			this.team = team;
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

		/** The same number in every chunk that builds a piece of this outpost: variation without seams. */
		private int noise(int f, int r, int salt) {
			long h = origin.asLong() * 0x9E3779B97F4A7C15L + f * 0xC2B2AE3D27D4EB4FL + r * 0x165667B19E3779F9L + salt * 0x27D4EB2F165667C5L;
			h ^= h >>> 32;
			h *= 0xD6E8FEB86659FD93L;
			h ^= h >>> 32;
			return (int) (h & 0x7FFFFFFFL);
		}

		void build() {
			groundwork();
			walls();
			tower();
			gunNest();
			hut();
			yard();
			mines();
			soldiers();
		}

		// ------------------------------------------------------------------ ground

		private boolean softGround(BlockState state) {
			return state.isAir() || state.canBeReplaced() || !state.getFluidState().isEmpty() || state.is(BlockTags.LEAVES) || state.is(BlockTags.LOGS);
		}

		/** Clears the airspace, fills holes below the platform with cobblestone and lays the floor of the camp. */
		private void groundwork() {
			BlockState cobble = Blocks.COBBLESTONE.defaultBlockState();
			for (int f = -PLATFORM; f <= PLATFORM; f++) {
				for (int r = -PLATFORM; r <= PLATFORM; r++) {
					for (int y = 0; y < HEIGHT; y++) {
						BlockPos p = at(f, y, r);
						if (box.isInside(p) && !level.getBlockState(p).isAir()) {
							level.setBlock(p, air, 2);
						}
					}
					for (int y = -2; y >= -DEPTH; y--) {
						BlockPos p = at(f, y, r);
						if (!box.isInside(p) || !softGround(level.getBlockState(p))) {
							break;
						}
						level.setBlock(p, cobble, 2);
					}
					int n = noise(f, r, 1) % 100;
					BlockState floor = n < 35 ? Blocks.GRAVEL.defaultBlockState()
						: n < 65 ? Blocks.COBBLESTONE.defaultBlockState()
						: n < 85 ? Blocks.ANDESITE.defaultBlockState() : Blocks.MOSSY_COBBLESTONE.defaultBlockState();
					set(f, -1, r, floor);
				}
			}
			// paved road from the gate to the middle of the yard
			for (int f = 1; f <= PLATFORM; f++) {
				for (int r = -1; r <= 1; r++) {
					set(f, -1, r, Blocks.POLISHED_ANDESITE.defaultBlockState());
				}
			}
		}

		// ------------------------------------------------------------------ walls and gate

		private void walls() {
			BlockState brick = Blocks.STONE_BRICKS.defaultBlockState();
			BlockState lantern = Blocks.LANTERN.defaultBlockState();
			BlockState flag = Blocks.CONCRETE.pick(dye(team)).defaultBlockState();
			for (int f = -WALL; f <= WALL; f++) {
				for (int r = -WALL; r <= WALL; r++) {
					if (Math.abs(f) != WALL && Math.abs(r) != WALL) {
						continue;
					}
					if (Math.abs(f) == WALL && Math.abs(r) == WALL) {
						// corner pillar with a lamp
						for (int y = 0; y <= 3; y++) {
							set(f, y, r, brick);
						}
						set(f, 4, r, lantern);
						continue;
					}
					if (f == WALL && Math.abs(r) <= 2) {
						if (Math.abs(r) == 2) {
							// gate pillars carry the colour of the team
							for (int y = 0; y <= 2; y++) {
								set(f, y, r, brick);
							}
							set(f, 3, r, flag);
							set(f, 4, r, lantern);
						} else {
							set(f, 3, r, Blocks.SPRUCE_PLANKS.defaultBlockState());
						}
						continue;
					}
					boolean mossy = noise(f, r, 2) % 100 < 30;
					BlockState stone = (mossy ? Blocks.MOSSY_COBBLESTONE : Blocks.COBBLESTONE).defaultBlockState();
					set(f, 0, r, stone);
					set(f, 1, r, stone);
					// battlements: every other block of the top row
					if (((f + r) & 1) == 0) {
						set(f, 2, r, Blocks.COBBLESTONE.defaultBlockState());
					}
				}
			}
		}

		// ------------------------------------------------------------------ watchtower

		private void tw(int df, int y, int dr, BlockState state) {
			set(TOWER_F + df, y, TOWER_R + dr, state);
		}

		/** Fence post that joins the neighbouring posts of a 5 x 5 ring (the local directions are ahead, behind, right, left). */
		private BlockState ringFence(int df, int dr) {
			BlockState s = Blocks.SPRUCE_FENCE.defaultBlockState();
			s = connect(s, facing, inRing(df + 1, dr));
			s = connect(s, facing.getOpposite(), inRing(df - 1, dr));
			s = connect(s, facing.getClockWise(), inRing(df, dr + 1));
			s = connect(s, facing.getCounterClockWise(), inRing(df, dr - 1));
			return s;
		}

		private static BlockState connect(BlockState state, Direction side, boolean connected) {
			return connected ? state.setValue(CrossCollisionBlock.PROPERTY_BY_DIRECTION.get(side), true) : state;
		}

		private static boolean inRing(int df, int dr) {
			return Math.abs(df) <= 2 && Math.abs(dr) <= 2 && Math.max(Math.abs(df), Math.abs(dr)) == 2;
		}

		/** Wooden watchtower: shaft with a ladder, lookout platform with railing and a roof. The sniper stands up there. */
		private void tower() {
			BlockState log = Blocks.SPRUCE_LOG.defaultBlockState();
			BlockState planks = Blocks.SPRUCE_PLANKS.defaultBlockState();
			// shaft 3 x 3, hollow, y 0..7: logs in the corners, planks in between, an arrow slit in the sides
			for (int df = -1; df <= 1; df++) {
				for (int dr = -1; dr <= 1; dr++) {
					if (df == 0 && dr == 0) {
						continue;
					}
					boolean corner = df != 0 && dr != 0;
					for (int y = 0; y <= 7; y++) {
						BlockState s = corner ? log : planks;
						if (!corner && dr != 0 && y == 4) {
							s = air; // slits in the two sides that face along the wall
						}
						if (df == 1 && dr == 0 && y <= 1) {
							s = air; // the door faces the yard
						}
						tw(df, y, dr, s);
					}
				}
			}
			// the ladder in the middle leans on the back wall and reaches up to the platform
			BlockState ladder = Blocks.LADDER.defaultBlockState().setValue(LadderBlock.FACING, facing);
			for (int y = 0; y <= 8; y++) {
				tw(0, y, 0, ladder);
			}
			// platform 5 x 5 with a hole for the ladder, railing on its edge, posts in the corners
			for (int df = -2; df <= 2; df++) {
				for (int dr = -2; dr <= 2; dr++) {
					if (df != 0 || dr != 0) {
						tw(df, 8, dr, planks);
					}
					if (inRing(df, dr)) {
						boolean corner = Math.abs(df) == 2 && Math.abs(dr) == 2;
						if (corner) {
							for (int y = 9; y <= 11; y++) {
								tw(df, y, dr, log);
							}
						} else {
							tw(df, 9, dr, ringFence(df, dr));
						}
					}
				}
			}
			// roof: boards on the posts, slabs as eaves and a cap
			for (int df = -3; df <= 3; df++) {
				for (int dr = -3; dr <= 3; dr++) {
					int d = Math.max(Math.abs(df), Math.abs(dr));
					if (d <= 2) {
						tw(df, 12, dr, planks);
					} else {
						tw(df, 12, dr, Blocks.SPRUCE_SLAB.defaultBlockState());
					}
					if (d <= 1) {
						tw(df, 13, dr, Blocks.SPRUCE_SLAB.defaultBlockState());
					}
				}
			}
			tw(0, 11, 0, Blocks.LANTERN.defaultBlockState().setValue(LanternBlock.HANGING, true));
		}

		// ------------------------------------------------------------------ sentry gun nest

		private void gunNest() {
			BlockState brick = Blocks.STONE_BRICKS.defaultBlockState();
			BlockState slab = Blocks.COBBLESTONE_SLAB.defaultBlockState();
			for (int df = -1; df <= 1; df++) {
				for (int dr = -1; dr <= 1; dr++) {
					set(NEST_F + df, 0, NEST_R + dr, brick);
					// low parapet on the front and the sides (low enough for the gun to shoot over it), open at the back
					if (df >= 0 && (df != 0 || dr != 0)) {
						set(NEST_F + df, 1, NEST_R + dr, slab);
					}
				}
			}
			BlockPos turret = at(NEST_F, 1, NEST_R);
			if (box.isInside(turret)) {
				level.setBlock(turret, ModBlocks.SENTRY_TURRET.defaultBlockState(), 2);
				if (level.getBlockEntity(turret) instanceof SentryTurretBlockEntity be) {
					be.setupOutpost(team, TURRET_ROUNDS);
				}
			}
		}

		// ------------------------------------------------------------------ hut with the chest

		private void hu(int df, int y, int dr, BlockState state) {
			set(HUT_F + df, y, HUT_R + dr, state);
		}

		private void hut() {
			BlockState log = Blocks.SPRUCE_LOG.defaultBlockState();
			BlockState planks = Blocks.SPRUCE_PLANKS.defaultBlockState();
			BlockState slab = Blocks.SPRUCE_SLAB.defaultBlockState();
			for (int df = -3; df <= 3; df++) {
				for (int dr = -3; dr <= 3; dr++) {
					int d = Math.max(Math.abs(df), Math.abs(dr));
					if (d == 3) {
						hu(df, 3, dr, slab); // eaves
						continue;
					}
					hu(df, -1, dr, planks); // wooden floor
					hu(df, 3, dr, planks); // roof
					if (d <= 1) {
						hu(df, 4, dr, slab);
					}
					if (d == 2) {
						boolean corner = Math.abs(df) == 2 && Math.abs(dr) == 2;
						for (int y = 0; y <= 2; y++) {
							BlockState s = corner ? log : planks;
							if (!corner && df == 2 && dr == 0 && y <= 1) {
								s = air; // door towards the yard
							}
							if (!corner && df == 0 && y == 1) {
								s = air; // window in the side walls
							}
							hu(df, y, dr, s);
						}
					}
				}
			}
			hu(0, 2, 0, Blocks.LANTERN.defaultBlockState().setValue(LanternBlock.HANGING, true));
			hu(-1, 0, -1, Blocks.BARREL.defaultBlockState());
			hu(-1, 0, 1, Blocks.BARREL.defaultBlockState());
			hu(-1, 1, 1, Blocks.BARREL.defaultBlockState());
			// the chest itself is placed by the piece: it needs the structure's loot machinery
		}

		// ------------------------------------------------------------------ yard

		private void yard() {
			// camp fire with two bales to sit on
			set(0, 0, 0, Blocks.CAMPFIRE.defaultBlockState());
			set(0, 0, 2, Blocks.HAY_BLOCK.defaultBlockState());
			set(0, 0, -2, Blocks.HAY_BLOCK.defaultBlockState());
			// ammunition dump in the corner next to the gate
			set(8, 0, 8, Blocks.BARREL.defaultBlockState());
			set(8, 0, 9, Blocks.BARREL.defaultBlockState());
			set(9, 0, 8, Blocks.BARREL.defaultBlockState());
			set(8, 1, 8, Blocks.HAY_BLOCK.defaultBlockState());
			// flag pole with the banner of the team
			for (int y = 0; y <= 8; y++) {
				set(-3, y, 0, Blocks.SPRUCE_FENCE.defaultBlockState());
			}
			set(-3, 9, 0, Blocks.BANNER.pick(dye(team)).defaultBlockState());
		}

		// ------------------------------------------------------------------ minefield

		/**
		 * Mines on the ground around the walls. They sit on a loose grid of 4 x 4 blocks, so no two are closer than three
		 * blocks and a single mine never sets off its neighbours. The lane in front of the gate stays clear.
		 */
		private void mines() {
			BlockState mine = ModBlocks.LANDMINE.defaultBlockState().setValue(LandmineBlock.TEAM, LandmineBlock.Marking.of(team));
			for (int cf = -5; cf <= 4; cf++) {
				for (int cr = -5; cr <= 4; cr++) {
					int n = noise(cf, cr, 3);
					if (n % 100 >= 55) {
						continue;
					}
					int f = cf * 4 + 1 + ((n >> 8) & 1);
					int r = cr * 4 + 1 + ((n >> 9) & 1);
					if (Math.abs(f) > REACH || Math.abs(r) > REACH) {
						continue;
					}
					if (Math.abs(f) <= WALL + 2 && Math.abs(r) <= WALL + 2) {
						continue;
					}
					if (f > 0 && Math.abs(r) <= 2) {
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

		// ------------------------------------------------------------------ garrison

		private void soldiers() {
			soldier(SoldierEntity.Role.SNIPER, TOWER_F + 1, 9, TOWER_R, 20);
			soldier(SoldierEntity.Role.RIFLEMAN, 6, 0, -5, 9);
			soldier(SoldierEntity.Role.RIFLEMAN, 6, 0, 5, 9);
			if (noise(0, 0, 4) % 2 == 0) {
				soldier(SoldierEntity.Role.RIFLEMAN, -4, 0, -4, 9);
			}
			soldier(SoldierEntity.Role.GUNNER, 3, 0, 7, 9);
			if (noise(0, 0, 5) % 100 < 70) {
				soldier(SoldierEntity.Role.MEDIC, -3, 0, 3, 9);
			}
		}

		private void soldier(SoldierEntity.Role role, int f, int y, int r, int radius) {
			BlockPos pos = at(f, y, r);
			if (!box.isInside(pos)) {
				return;
			}
			SoldierEntity soldier = ModEntities.SOLDIER.create(level.getLevel(), EntitySpawnReason.STRUCTURE);
			if (soldier == null) {
				return;
			}
			float yaw = facing.toYRot();
			soldier.snapTo(pos.getX() + 0.5, pos.getY(), pos.getZ() + 0.5, yaw, 0.0F);
			soldier.setYHeadRot(yaw);
			soldier.setYBodyRot(yaw);
			soldier.setup(team, role);
			soldier.setGarrison(true);
			soldier.orderGuard(pos, radius);
			level.addFreshEntity(soldier);
		}
	}
}
