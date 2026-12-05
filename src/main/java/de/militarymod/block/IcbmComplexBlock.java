package de.militarymod.block;

import java.util.ArrayList;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;

/**
 * Core of the giant ICBM launch complex. Placing it builds a 9x9 steel deck and a 25 block service tower
 * with access arms around it. Load an ICBM (or a spy satellite), enter a target at the console, confirm – 10 second countdown.
 */
public class IcbmComplexBlock extends StrategicLauncherBlock {
	public static final int DECK = 4;
	public static final int TOWER_HEIGHT = 25;
	private static final int[] ARM_LEVELS = {8, 14, 20};
	/** Height of the missile's tail above the core block's bottom; the ICBM model is huge. */
	public static final double MISSILE_BASE = 1.0 + MISSILE_TAIL;

	public IcbmComplexBlock(Properties properties) {
		super(properties);
	}

	private static BlockState frame(LaunchFrameBlock.Part part) {
		return ModBlocks.LAUNCH_FRAME.defaultBlockState().setValue(LaunchFrameBlock.PART, part);
	}

	@Override
	protected List<Part> structure(BlockPos core, Direction facing) {
		Direction right = facing.getClockWise();
		List<Part> parts = new ArrayList<>();
		for (int a = -DECK; a <= DECK; a++) {
			for (int b = -DECK; b <= DECK; b++) {
				if (a != 0 || b != 0) {
					parts.add(new Part(local(core, facing, right, a, 0, b), frame(LaunchFrameBlock.Part.DECK)));
				}
			}
		}
		for (int y = 1; y <= TOWER_HEIGHT; y++) {
			parts.add(new Part(local(core, facing, right, DECK, y, -1), frame(LaunchFrameBlock.Part.TOWER)));
			parts.add(new Part(local(core, facing, right, DECK, y, 1), frame(LaunchFrameBlock.Part.TOWER)));
			if (y % 4 == 0 || y == TOWER_HEIGHT) {
				parts.add(new Part(local(core, facing, right, DECK, y, 0), frame(LaunchFrameBlock.Part.TOWER)));
			}
		}
		for (int y : ARM_LEVELS) {
			parts.add(new Part(local(core, facing, right, 2, y, 0), frame(LaunchFrameBlock.Part.ARM)));
			parts.add(new Part(local(core, facing, right, 3, y, 0), frame(LaunchFrameBlock.Part.ARM)));
		}
		return parts;
	}

	static BlockPos local(BlockPos core, Direction forward, Direction right, int f, int y, int r) {
		return core.relative(forward, f).relative(right, r).above(y);
	}

	@Override
	protected List<BlockPos> clearance(BlockPos core, Direction facing) {
		List<BlockPos> list = new ArrayList<>();
		// room for the missile itself
		for (BlockPos p : BlockPos.betweenClosed(core.offset(-1, 1, -1), core.offset(1, 23, 1))) {
			list.add(p.immutable());
		}
		return list;
	}

	@Override
	protected boolean canBuildAt(Level level, BlockPos pos) {
		return level.getBlockState(pos).canBeReplaced();
	}

	@Override
	public Vec3 missileOrigin(BlockState state) {
		return new Vec3(0.5, MISSILE_BASE, 0.5);
	}

	@Override
	protected Vec3 exhaust(BlockPos pos, BlockState state) {
		return Vec3.atBottomCenterOf(pos).add(0, 1, 0);
	}

	@Override
	protected Component noSpaceMessage() {
		return Component.translatable("message.militarymod.complex_no_space", DECK * 2 + 1, TOWER_HEIGHT + 1);
	}
}
