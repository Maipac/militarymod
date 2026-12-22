package de.militarymod.world;

import net.minecraft.core.Direction;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.item.DyeColor;
import net.minecraft.world.level.block.BedBlock;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.ChestBlock;
import net.minecraft.world.level.block.CrossCollisionBlock;
import net.minecraft.world.level.block.DoorBlock;
import net.minecraft.world.level.block.LadderBlock;
import net.minecraft.world.level.block.LanternBlock;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.block.SlabBlock;
import net.minecraft.world.level.block.StairBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BedPart;
import net.minecraft.world.level.block.state.properties.DoubleBlockHalf;
import net.minecraft.world.level.block.state.properties.Half;
import net.minecraft.world.level.block.state.properties.SlabType;
import net.minecraft.world.level.storage.loot.LootTable;

/**
 * A rectangle in the world seen from its front: local x runs along the front from left to right as seen from inside the
 * frame's own north, local z from the front (0) to the back. Buildings are drawn once, with their front towards local north;
 * the frame turns them (and their stairs, doors and chests) to face their street.
 */
final class Frame {
	final Canvas canvas;
	/** Width along the front and depth behind it. */
	final int w;
	final int d;
	private final int x0;
	private final int z0;
	private final int x1;
	private final int z1;
	private final Direction front;
	private final Rotation rotation;

	Frame(Canvas canvas, int x0, int z0, int x1, int z1, Direction front) {
		this.canvas = canvas;
		this.x0 = x0;
		this.z0 = z0;
		this.x1 = x1;
		this.z1 = z1;
		this.front = front;
		boolean sideways = front.getAxis() == Direction.Axis.X;
		this.w = sideways ? z1 - z0 + 1 : x1 - x0 + 1;
		this.d = sideways ? x1 - x0 + 1 : z1 - z0 + 1;
		this.rotation = switch (front) {
			case SOUTH -> Rotation.CLOCKWISE_180;
			case EAST -> Rotation.CLOCKWISE_90;
			case WEST -> Rotation.COUNTERCLOCKWISE_90;
			default -> Rotation.NONE;
		};
	}

	boolean visible() {
		// eaves, porches and steps may stick out by two blocks
		return canvas.touches(x0 - 3, z0 - 3, x1 + 3, z1 + 3);
	}

	int wx(int lx, int lz) {
		return switch (front) {
			case SOUTH -> x1 - lx;
			case EAST -> x1 - lz;
			case WEST -> x0 + lz;
			default -> x0 + lx;
		};
	}

	int wz(int lx, int lz) {
		return switch (front) {
			case SOUTH -> z1 - lz;
			case EAST -> z0 + lx;
			case WEST -> z1 - lx;
			default -> z0 + lz;
		};
	}

	/** The world direction of a local one (local north is the front). */
	Direction world(Direction local) {
		return rotation.rotate(local);
	}

	void set(int lx, int y, int lz, BlockState state) {
		int x = wx(lx, lz);
		int z = wz(lx, lz);
		if (canvas.inside(x, z)) {
			canvas.set(x, y, z, state.rotate(rotation));
		}
	}

	void fill(int lx0, int y0, int lz0, int lx1, int y1, int lz1, BlockState state) {
		int ax = wx(lx0, lz0);
		int az = wz(lx0, lz0);
		int bx = wx(lx1, lz1);
		int bz = wz(lx1, lz1);
		canvas.fill(Math.min(ax, bx), y0, Math.min(az, bz), Math.max(ax, bx), y1, Math.max(az, bz), state.rotate(rotation));
	}

	/** Lamps set flush into the ceiling at height {@code y}, spread evenly, so that rooms are bright inside. */
	void ceilingLights(int lx0, int lz0, int lx1, int lz1, int y) {
		int width = lx1 - lx0 + 1;
		int depth = lz1 - lz0 + 1;
		int across = Math.max(1, (width + 3) / 6);
		int deep = Math.max(1, (depth + 3) / 6);
		for (int i = 0; i < across; i++) {
			for (int k = 0; k < deep; k++) {
				set(lx0 + (2 * i + 1) * width / (2 * across), y, lz0 + (2 * k + 1) * depth / (2 * deep),
					Blocks.PEARLESCENT_FROGLIGHT.defaultBlockState());
			}
		}
	}

	/** The four walls of the rectangle. */
	void walls(int lx0, int y0, int lz0, int lx1, int y1, int lz1, BlockState state) {
		fill(lx0, y0, lz0, lx1, y1, lz0, state);
		fill(lx0, y0, lz1, lx1, y1, lz1, state);
		fill(lx0, y0, lz0 + 1, lx0, y1, lz1 - 1, state);
		fill(lx1, y0, lz0 + 1, lx1, y1, lz1 - 1, state);
	}

	void chest(int lx, int y, int lz, Direction facing, ResourceKey<LootTable> table, long seed) {
		canvas.loot(wx(lx, lz), y, wz(lx, lz), Blocks.CHEST.defaultBlockState().setValue(ChestBlock.FACING, world(facing)), table, seed);
	}

	void loot(int lx, int y, int lz, BlockState state, ResourceKey<LootTable> table, long seed) {
		canvas.loot(wx(lx, lz), y, wz(lx, lz), state.rotate(rotation), table, seed);
	}

	/** A door whose panel closes towards {@code out} (the side the visitor comes from). */
	void door(int lx, int y, int lz, Direction out, net.minecraft.world.level.block.Block door) {
		BlockState state = door.defaultBlockState().setValue(DoorBlock.FACING, out.getOpposite());
		set(lx, y, lz, state.setValue(DoorBlock.HALF, DoubleBlockHalf.LOWER));
		set(lx, y + 1, lz, state.setValue(DoorBlock.HALF, DoubleBlockHalf.UPPER));
	}

	/** A bed with its foot at (lx, lz) and its head one step towards {@code head}. */
	void bed(int lx, int y, int lz, Direction head, DyeColor color) {
		BlockState bed = Blocks.BED.pick(color).defaultBlockState().setValue(BedBlock.FACING, head);
		set(lx, y, lz, bed.setValue(BedBlock.PART, BedPart.FOOT));
		set(lx + head.getStepX(), y, lz + head.getStepZ(), bed.setValue(BedBlock.PART, BedPart.HEAD));
	}

	/** A stair that climbs towards {@code up}. */
	void stair(int lx, int y, int lz, net.minecraft.world.level.block.Block stair, Direction up) {
		set(lx, y, lz, stair.defaultBlockState().setValue(StairBlock.FACING, up));
	}

	void stairUpsideDown(int lx, int y, int lz, net.minecraft.world.level.block.Block stair, Direction up) {
		set(lx, y, lz, stair.defaultBlockState().setValue(StairBlock.FACING, up).setValue(StairBlock.HALF, Half.TOP));
	}

	void topSlab(int lx, int y, int lz, net.minecraft.world.level.block.Block slab) {
		set(lx, y, lz, slab.defaultBlockState().setValue(SlabBlock.TYPE, SlabType.TOP));
	}

	/** A ladder on a wall behind it: {@code facing} points away from that wall. */
	void ladder(int lx, int y, int lz, Direction facing) {
		set(lx, y, lz, Blocks.LADDER.defaultBlockState().setValue(LadderBlock.FACING, facing));
	}

	void lantern(int lx, int y, int lz, boolean hanging) {
		set(lx, y, lz, Blocks.LANTERN.defaultBlockState().setValue(LanternBlock.HANGING, hanging));
	}

	/** A window pane in a wall that runs along local x (front and back walls) or along local z (side walls). */
	static BlockState pane(BlockState pane, boolean alongX) {
		return pane.setValue(CrossCollisionBlock.EAST, alongX).setValue(CrossCollisionBlock.WEST, alongX)
			.setValue(CrossCollisionBlock.NORTH, !alongX).setValue(CrossCollisionBlock.SOUTH, !alongX);
	}
}
