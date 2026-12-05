package de.militarymod.structure;

import de.militarymod.block.ModBlocks;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.item.DyeColor;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.LanternBlock;
import net.minecraft.world.level.block.LadderBlock;
import net.minecraft.world.level.block.StairBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.structure.BoundingBox;

/**
 * Procedural aircraft carrier. Local frame: f along the ship (bow = +f), r to starboard, y relative to the
 * first block above the water. Used both by the carrier item and by world generation.
 */
public final class CarrierBuilder {
	public static final int STERN = -48;
	public static final int BOW = 47;
	public static final int HALF_WIDTH = 10;
	public static final int KEEL = -6;
	public static final int DECK = 7;
	public static final int TOP = 23;

	public interface Sink {
		void set(BlockPos pos, BlockState state);
	}

	private CarrierBuilder() {}

	public static BlockPos local(BlockPos origin, Direction facing, int f, int y, int r) {
		Direction right = facing.getClockWise();
		return origin.offset(facing.getStepX() * f + right.getStepX() * r, y, facing.getStepZ() * f + right.getStepZ() * r);
	}

	public static BoundingBox bounds(BlockPos origin, Direction facing) {
		BlockPos a = local(origin, facing, STERN, KEEL, -HALF_WIDTH - 1);
		BlockPos b = local(origin, facing, BOW, TOP, HALF_WIDTH + 1);
		return BoundingBox.fromCorners(a, b);
	}

	/** Half width of the flight deck at position f. */
	static int deckHalfWidth(int f) {
		if (f <= 36) {
			return HALF_WIDTH;
		}
		return Math.max(3, HALF_WIDTH - (f - 36) * 2 / 3);
	}

	/** Half width of the hull at position f and height y. */
	static int hullHalfWidth(int f, int y) {
		int hw = 8;
		if (f > 28) {
			hw = Math.max(0, 8 - (f - 28) * 8 / 18);
		}
		if (y < -2) {
			hw -= (-2 - y);
		}
		if (f < STERN + 2 && y < 0) {
			hw -= 1;
		}
		return hw;
	}

	public static void build(BlockPos origin, Direction facing, Sink sink) {
		Direction right = facing.getClockWise();
		BlockState hullLow = Blocks.DYED_TERRACOTTA.pick(DyeColor.RED).defaultBlockState();
		BlockState hull = Blocks.CONCRETE.pick(DyeColor.LIGHT_GRAY).defaultBlockState();
		BlockState inner = Blocks.CONCRETE.pick(DyeColor.GRAY).defaultBlockState();
		BlockState deck = Blocks.CONCRETE.pick(DyeColor.GRAY).defaultBlockState();
		BlockState air = Blocks.AIR.defaultBlockState();

		// ---- hull: solid below the hangar floor, hollow hangar above it, flight deck on top
		for (int f = STERN; f <= BOW; f++) {
			int dhw = deckHalfWidth(f);
			for (int r = -HALF_WIDTH; r <= HALF_WIDTH; r++) {
				for (int y = KEEL; y <= DECK; y++) {
					int hw = y >= 3 ? Math.max(hullHalfWidth(f, y), y >= 5 ? Math.min(dhw, hullHalfWidth(f, y) + (y - 4)) : 0) : hullHalfWidth(f, y);
					if (y == DECK) {
						hw = dhw;
					}
					if (Math.abs(r) > hw) {
						if (y < 0) {
							// outside the hull below the waterline: leave the water alone
							continue;
						}
						sink.set(local(origin, facing, f, y, r), air);
						continue;
					}
					boolean shell = Math.abs(r) == hw || y == KEEL || f == STERN;
					BlockState state;
					if (y == DECK) {
						state = deckBlock(f, r, dhw);
					} else if (y <= 1) {
						state = shell ? (y < 0 ? hullLow : hull) : inner;
					} else {
						boolean hangar = f > STERN + 2 && f < 30 && Math.abs(r) < hw - 1;
						if (hangar) {
							state = air;
						} else if (shell || Math.abs(r) >= hw - 1 || f <= STERN + 2 || f >= 30) {
							state = hull;
						} else {
							state = air;
						}
					}
					sink.set(local(origin, facing, f, y, r), state);
				}
				// clear the space above the deck
				for (int y = DECK + 1; y <= TOP; y++) {
					if (Math.abs(r) <= dhw) {
						sink.set(local(origin, facing, f, y, r), air);
					}
				}
			}
		}

		// ---- hangar lamps
		for (int f = STERN + 6; f < 28; f += 7) {
			for (int r : new int[] {-4, 4}) {
				sink.set(local(origin, facing, f, DECK - 1, r), Blocks.LANTERN.defaultBlockState().setValue(LanternBlock.HANGING, true));
			}
		}

		// ---- supply crates in the hangar
		for (int f = STERN + 4; f <= STERN + 6; f++) {
			sink.set(local(origin, facing, f, 2, -5), Blocks.BARREL.defaultBlockState());
			sink.set(local(origin, facing, f, 3, -5), Blocks.BARREL.defaultBlockState());
		}

		// ---- stairs from the flight deck down into the hangar (port side, aft)
		int stairR = -6;
		int stairF = -36;
		BlockState stair = Blocks.POLISHED_ANDESITE_STAIRS.defaultBlockState().setValue(StairBlock.FACING, facing);
		for (int k = 0; k <= 5; k++) {
			sink.set(local(origin, facing, stairF + k, 2 + k, stairR), stair);
			sink.set(local(origin, facing, stairF + k, 2 + k, stairR - 1), stair);
			if (k >= 2 && k <= 4) {
				sink.set(local(origin, facing, stairF + k, DECK, stairR), air);
				sink.set(local(origin, facing, stairF + k, DECK, stairR - 1), air);
			}
			// space under the stair for the head when walking under it is not needed; railing on the inner side
			if (k >= 2) {
				sink.set(local(origin, facing, stairF + k, DECK + 1, stairR + 1), k <= 4 ? Blocks.IRON_BARS.defaultBlockState() : air);
			}
		}

		// ---- catapult tracks on the bow
		for (int r : new int[] {-4, 4}) {
			for (int f = 8; f <= 22; f++) {
				sink.set(local(origin, facing, f, DECK, r), ModBlocks.CATAPULT.defaultBlockState());
			}
		}

		// ---- island (bridge tower) on the starboard side
		int i0 = -12;
		int i1 = 6;
		for (int f = i0; f <= i1; f++) {
			for (int r = 6; r <= 9; r++) {
				for (int y = DECK + 1; y <= DECK + 12; y++) {
					boolean wall = f == i0 || f == i1 || r == 6 || r == 9;
					boolean roof = y == DECK + 12 || y == DECK + 6;
					BlockState s;
					if (roof) {
						s = hull;
					} else if (wall) {
						boolean bridgeWindow = y >= DECK + 9 && y <= DECK + 10;
						boolean window = y == DECK + 3 && (f - i0) % 3 == 1;
						s = bridgeWindow || window ? Blocks.STAINED_GLASS.pick(DyeColor.LIGHT_GRAY).defaultBlockState() : hull;
					} else {
						s = air;
					}
					sink.set(local(origin, facing, f, y, r), s);
				}
			}
		}
		// door and ladder inside the island
		sink.set(local(origin, facing, -2, DECK + 1, 6), air);
		sink.set(local(origin, facing, -2, DECK + 2, 6), air);
		for (int y = DECK + 1; y <= DECK + 11; y++) {
			sink.set(local(origin, facing, i0 + 1, y, 8), Blocks.LADDER.defaultBlockState().setValue(LadderBlock.FACING, facing));
		}
		sink.set(local(origin, facing, i0 + 1, DECK + 6, 8), Blocks.LADDER.defaultBlockState().setValue(LadderBlock.FACING, facing));
		// ceiling light on the bridge
		sink.set(local(origin, facing, -3, DECK + 11, 8), Blocks.LANTERN.defaultBlockState().setValue(LanternBlock.HANGING, true));
		sink.set(local(origin, facing, -3, DECK + 5, 8), Blocks.LANTERN.defaultBlockState().setValue(LanternBlock.HANGING, true));
		// mast, radar and antenna
		for (int y = DECK + 13; y <= DECK + 15; y++) {
			sink.set(local(origin, facing, -3, y, 8), Blocks.IRON_BARS.defaultBlockState());
		}
		sink.set(local(origin, facing, -3, DECK + 13, 7), ModBlocks.RADAR_STATION.defaultBlockState());
		sink.set(local(origin, facing, 2, DECK + 13, 8), Blocks.END_ROD.defaultBlockState());
		sink.set(local(origin, facing, 2, DECK + 14, 8), Blocks.END_ROD.defaultBlockState());
		sink.set(local(origin, facing, -9, DECK + 13, 8), Blocks.REDSTONE_LAMP.defaultBlockState()
			.setValue(net.minecraft.world.level.block.RedstoneLampBlock.LIT, true));
		sink.set(local(origin, facing, -9, DECK + 12, 8), Blocks.REDSTONE_BLOCK.defaultBlockState());

		// ---- bow anchor hawse and stern details
		BlockState chain = Blocks.IRON_CHAIN.defaultBlockState();
		for (int y = 0; y <= 4; y++) {
			sink.set(local(origin, facing, 40, y, -4), chain);
			sink.set(local(origin, facing, 40, y, 4), chain);
		}
	}

	private static BlockState deckBlock(int f, int r, int dhw) {
		// edge lights
		if (Math.abs(r) == dhw && Math.floorMod(f, 6) == 0) {
			return Blocks.SEA_LANTERN.defaultBlockState();
		}
		// centre line, dashed
		if (r == 0 && f > STERN + 2 && f < 44 && Math.floorMod(f, 4) < 2) {
			return Blocks.CONCRETE.pick(DyeColor.WHITE).defaultBlockState();
		}
		// yellow safety lines along the edges
		if (Math.abs(r) == dhw - 1 && f > STERN + 1 && f < 38) {
			return Blocks.CONCRETE.pick(DyeColor.YELLOW).defaultBlockState();
		}
		// landing zone markers at the stern
		if (f >= STERN + 4 && f <= STERN + 6 && Math.abs(r) >= 2 && Math.abs(r) <= 6) {
			return Blocks.CONCRETE.pick(DyeColor.WHITE).defaultBlockState();
		}
		// big "M" style chevrons on the bow
		if (f >= 30 && f <= 34 && Math.abs(r) == f - 28) {
			return Blocks.CONCRETE.pick(DyeColor.WHITE).defaultBlockState();
		}
		return Blocks.CONCRETE.pick(DyeColor.GRAY).defaultBlockState();
	}
}
