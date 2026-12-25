package de.militarymod.entity;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.PriorityQueue;

import org.jspecify.annotations.Nullable;

import de.militarymod.block.C4Block;
import de.militarymod.block.ClaymoreBlock;
import de.militarymod.block.LandmineBlock;
import it.unimi.dsi.fastutil.longs.Long2ByteOpenHashMap;
import it.unimi.dsi.fastutil.longs.Long2ObjectOpenHashMap;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.tags.FluidTags;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.BaseFireBlock;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.CampfireBlock;
import net.minecraft.world.level.block.DoorBlock;
import net.minecraft.world.level.block.LadderBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.material.FluidState;
import net.minecraft.world.phys.shapes.VoxelShape;

/**
 * A* over the places a soldier can stand in, from where one is towards a goal. Vanilla only looks a few dozen blocks
 * around a mob, so a long wall or a building is enough to leave it standing in front of it. This search reaches much
 * further and is worked off a few cells at a time.
 *
 * <p>A goal that is far away is approached in stretches: the search is content with a way that gets
 * {@link #STRETCH} blocks nearer, and the next one is planned from there.
 */
final class WaySearch {
	/** How far from the start the search looks, to every side. */
	private static final int RANGE = 80;
	/** After this many cells the search settles for the nearest it got. */
	private static final int MAX_CELLS = 24_000;
	private static final double STRETCH = 48.0;
	/** A way that ends early has to be at least this much nearer to be worth walking. */
	private static final double WORTH = 6.0;
	private static final int MAX_DROP = 3;

	private static final byte AIR = 1;
	/** Slabs, carpets, snow: stood on inside their own block. */
	private static final byte LOW = 2;
	/** Stood on from above. */
	private static final byte FULL = 3;
	/** Fences and walls: neither passed nor stood on. */
	private static final byte TALL = 4;
	private static final byte WATER = 5;
	private static final byte HAZARD = 6;

	private static final class Cell {
		final int x;
		final int y;
		final int z;
		final float left;
		float walked;
		@Nullable Cell from;
		boolean closed;

		Cell(int x, int y, int z, float left) {
			this.x = x;
			this.y = y;
			this.z = z;
			this.left = left;
		}
	}

	private record Open(Cell cell, float rank) {
	}

	private final Level level;
	final BlockPos start;
	final BlockPos goal;
	private final Long2ByteOpenHashMap kinds = new Long2ByteOpenHashMap();
	private final Long2ObjectOpenHashMap<Cell> cells = new Long2ObjectOpenHashMap<>();
	private final PriorityQueue<Open> open = new PriorityQueue<>((a, b) -> Float.compare(a.rank, b.rank));
	private final BlockPos.MutableBlockPos cursor = new BlockPos.MutableBlockPos();
	private Cell best;
	private float startLeft;
	private int looked;
	private boolean done;
	private @Nullable List<BlockPos> way;

	private WaySearch(Level level, BlockPos start, BlockPos goal) {
		this.level = level;
		this.start = start;
		this.goal = goal;
	}

	/** A search from {@code from} towards {@code goal}, or null if there is nowhere to stand to begin with. */
	static @Nullable WaySearch begin(Level level, BlockPos from, BlockPos goal) {
		WaySearch search = new WaySearch(level, from, goal);
		BlockPos first = search.footing(from);
		if (first == null) {
			return null;
		}
		Cell cell = new Cell(first.getX(), first.getY(), first.getZ(), search.left(first.getX(), first.getY(), first.getZ()));
		search.cells.put(first.asLong(), cell);
		search.open.add(new Open(cell, cell.left));
		search.best = cell;
		search.startLeft = cell.left;
		return search;
	}

	/** Looks at up to {@code budget} more cells and returns how many it did. */
	int run(int budget) {
		int used = 0;
		while (!done && used < budget) {
			Open next = open.poll();
			if (next == null || looked >= MAX_CELLS) {
				finish(startLeft - best.left >= WORTH ? best : null);
				break;
			}
			Cell cell = next.cell;
			if (cell.closed) {
				continue;
			}
			cell.closed = true;
			used++;
			looked++;
			if (cell.left < best.left) {
				best = cell;
			}
			if (there(cell) || startLeft - cell.left >= STRETCH) {
				finish(cell);
				break;
			}
			spread(cell);
		}
		return used;
	}

	boolean done() {
		return done;
	}

	/** The cells to walk, from the start on; null if there is no way that gets any nearer. */
	@Nullable List<BlockPos> way() {
		return way;
	}

	private void finish(@Nullable Cell end) {
		done = true;
		if (end == null || end.from == null) {
			return;
		}
		List<BlockPos> list = new ArrayList<>();
		for (Cell c = end; c != null; c = c.from) {
			list.add(new BlockPos(c.x, c.y, c.z));
		}
		Collections.reverse(list);
		way = list;
	}

	private boolean there(Cell c) {
		return Math.abs(c.x - goal.getX()) <= 1 && Math.abs(c.z - goal.getZ()) <= 1 && Math.abs(c.y - goal.getY()) <= 2;
	}

	private float left(int x, int y, int z) {
		int dx = Math.abs(x - goal.getX());
		int dz = Math.abs(z - goal.getZ());
		return Math.max(dx, dz) + 0.414F * Math.min(dx, dz) + 0.3F * Math.abs(y - goal.getY());
	}

	private void spread(Cell c) {
		for (Direction side : Direction.Plane.HORIZONTAL) {
			int x = c.x + side.getStepX();
			int z = c.z + side.getStepZ();
			if (Math.abs(x - start.getX()) > RANGE || Math.abs(z - start.getZ()) > RANGE) {
				continue;
			}
			if (standable(x, c.y, z)) {
				reach(c, x, c.y, z, 1.0F);
			} else if (standable(x, c.y + 1, z) && kind(c.x, c.y + 2, c.z) == AIR) {
				reach(c, x, c.y + 1, z, 1.5F);
			} else if (kind(x, c.y, z) == AIR && kind(x, c.y + 1, z) == AIR) {
				// over an edge
				for (int drop = 1; drop <= MAX_DROP; drop++) {
					if (standable(x, c.y - drop, z)) {
						reach(c, x, c.y - drop, z, 1.0F + 0.3F * drop);
						break;
					}
					if (kind(x, c.y - drop, z) != AIR) {
						break;
					}
				}
			}
		}
		for (int dx = -1; dx <= 1; dx += 2) {
			for (int dz = -1; dz <= 1; dz += 2) {
				// diagonally only with both sides free: no cutting of corners
				if (Math.abs(c.x + dx - start.getX()) <= RANGE && Math.abs(c.z + dz - start.getZ()) <= RANGE
						&& standable(c.x + dx, c.y, c.z + dz) && standable(c.x + dx, c.y, c.z) && standable(c.x, c.y, c.z + dz)) {
					reach(c, c.x + dx, c.y, c.z + dz, 1.414F);
				}
			}
		}
	}

	private void reach(Cell from, int x, int y, int z, float step) {
		float walked = from.walked + (kind(x, y, z) == WATER ? step * 4.0F : step);
		long key = BlockPos.asLong(x, y, z);
		Cell cell = cells.get(key);
		if (cell == null) {
			cell = new Cell(x, y, z, left(x, y, z));
			cells.put(key, cell);
		} else if (cell.closed || walked >= cell.walked) {
			return;
		}
		cell.walked = walked;
		cell.from = from;
		// leans towards the goal: a little longer way for much less searching
		open.add(new Open(cell, walked + 1.25F * cell.left));
	}

	/** {@code pos} itself or somewhere right beside it to stand on (a soldier may hang over an edge). */
	private @Nullable BlockPos footing(BlockPos pos) {
		for (BlockPos p : new BlockPos[] {pos, pos.above(), pos.below(), pos.north(), pos.south(), pos.west(), pos.east()}) {
			if (standable(p.getX(), p.getY(), p.getZ())) {
				return p;
			}
		}
		return null;
	}

	private boolean standable(int x, int y, int z) {
		if (kind(x, y + 1, z) != AIR) {
			return false;
		}
		byte feet = kind(x, y, z);
		return feet == LOW || feet == WATER || feet == AIR && kind(x, y - 1, z) == FULL;
	}

	private byte kind(int x, int y, int z) {
		long key = BlockPos.asLong(x, y, z);
		byte kind = kinds.get(key);
		if (kind == 0) {
			kind = look(cursor.set(x, y, z));
			kinds.put(key, kind);
		}
		return kind;
	}

	private byte look(BlockPos pos) {
		if (!level.isLoaded(pos)) {
			return TALL;
		}
		BlockState state = level.getBlockState(pos);
		FluidState fluid = state.getFluidState();
		Block block = state.getBlock();
		if (fluid.is(FluidTags.LAVA) || block instanceof BaseFireBlock || block instanceof CampfireBlock || block == Blocks.CACTUS
				|| block == Blocks.SWEET_BERRY_BUSH || block == Blocks.POWDER_SNOW || block == Blocks.MAGMA_BLOCK || block == Blocks.COBWEB
				|| block instanceof LandmineBlock || block instanceof ClaymoreBlock || block instanceof C4Block) {
			return HAZARD;
		}
		// soldiers open wooden doors
		if (block instanceof DoorBlock && (DoorBlock.isWoodenDoor(state) || state.getValue(DoorBlock.OPEN)) || block instanceof LadderBlock) {
			return AIR;
		}
		VoxelShape shape = state.getCollisionShape(level, pos);
		if (shape.isEmpty()) {
			return fluid.is(FluidTags.WATER) ? WATER : AIR;
		}
		double top = shape.max(Direction.Axis.Y);
		return top <= 0.625 ? LOW : top <= 1.0 ? FULL : TALL;
	}
}
