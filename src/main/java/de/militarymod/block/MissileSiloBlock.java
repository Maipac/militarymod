package de.militarymod.block;

import java.util.ArrayList;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;

/**
 * Underground missile silo. The control block stands on the ground; placing it digs a 23 block deep
 * concrete shaft right in front of it, closed by a 3x3 blast door flush with the ground. The doors open
 * when the countdown starts and close again after the launch.
 */
public class MissileSiloBlock extends StrategicLauncherBlock {
	public static final int DEPTH = 23;
	/** Horizontal distance from the control block to the shaft axis. */
	public static final int OFFSET = 3;
	private static final int HATCH_CLOSE_DELAY = 100;

	public MissileSiloBlock(Properties properties) {
		super(properties);
	}

	/** Shaft axis at ground level (the level of the blast doors). */
	private static BlockPos top(BlockPos core, Direction facing) {
		return core.below().relative(facing, OFFSET);
	}

	@Override
	protected List<Part> structure(BlockPos core, Direction facing) {
		List<Part> parts = new ArrayList<>();
		BlockPos t = top(core, facing);
		for (int dy = 0; dy >= -DEPTH - 1; dy--) {
			for (int dx = -2; dx <= 2; dx++) {
				for (int dz = -2; dz <= 2; dz++) {
					boolean rim = Math.abs(dx) == 2 || Math.abs(dz) == 2;
					BlockPos p = t.offset(dx, dy, dz);
					if (dy == -DEPTH - 1) {
						parts.add(new Part(p, SiloPartBlock.of(SiloPartBlock.Part.FLOOR)));
					} else if (rim) {
						boolean lamp = dy < 0 && (dy % 5 == -2) && (dx == 0 || dz == 0);
						parts.add(new Part(p, SiloPartBlock.of(lamp ? SiloPartBlock.Part.LAMP : SiloPartBlock.Part.WALL)));
					} else if (dy == 0) {
						parts.add(new Part(p, SiloPartBlock.of(SiloPartBlock.Part.HATCH)));
					}
				}
			}
		}
		// foundation under the control block
		parts.add(new Part(core.below(), SiloPartBlock.of(SiloPartBlock.Part.WALL)));
		return parts;
	}

	private static List<BlockPos> hatch(BlockPos core, Direction facing) {
		List<BlockPos> list = new ArrayList<>();
		BlockPos t = top(core, facing);
		for (int dx = -1; dx <= 1; dx++) {
			for (int dz = -1; dz <= 1; dz++) {
				list.add(t.offset(dx, 0, dz));
			}
		}
		return list;
	}

	@Override
	protected List<BlockPos> clearance(BlockPos core, Direction facing) {
		List<BlockPos> list = new ArrayList<>();
		BlockPos t = top(core, facing);
		for (int dy = -1; dy >= -DEPTH; dy--) {
			for (int dx = -1; dx <= 1; dx++) {
				for (int dz = -1; dz <= 1; dz++) {
					list.add(t.offset(dx, dy, dz));
				}
			}
		}
		// the missile must not hit anything above the doors either
		for (int dy = 1; dy <= 4; dy++) {
			for (int dx = -1; dx <= 1; dx++) {
				for (int dz = -1; dz <= 1; dz++) {
					list.add(t.offset(dx, dy, dz));
				}
			}
		}
		return list;
	}

	@Override
	protected boolean canBuildAt(Level level, BlockPos pos) {
		BlockState state = level.getBlockState(pos);
		if (state.canBeReplaced()) {
			return true;
		}
		// digging through natural ground is fine, but not through bedrock, machines or other launchers
		return state.getDestroySpeed(level, pos) >= 0 && state.getDestroySpeed(level, pos) < 50
			&& !state.hasBlockEntity() && !(state.getBlock() instanceof SiloPartBlock) && !(state.getBlock() instanceof LaunchFrameBlock);
	}

	@Override
	public Vec3 missileOrigin(BlockState state) {
		Direction f = state.getValue(FACING);
		return new Vec3(0.5 + f.getStepX() * OFFSET, -1 - DEPTH + MISSILE_TAIL, 0.5 + f.getStepZ() * OFFSET);
	}

	@Override
	protected Vec3 exhaust(BlockPos pos, BlockState state) {
		return Vec3.atBottomCenterOf(top(pos, state.getValue(FACING))).add(0, 1, 0);
	}

	@Override
	protected Component noSpaceMessage() {
		return Component.translatable("message.militarymod.silo_no_space", DEPTH + 2);
	}

	@Override
	protected void onCountdownStarted(ServerLevel level, BlockPos pos, BlockState state, IcbmComplexBlockEntity be) {
		setHatch(level, pos, state.getValue(FACING), false);
	}

	@Override
	protected void onLaunched(ServerLevel level, BlockPos pos, BlockState state, IcbmComplexBlockEntity be) {
		be.hatchTimer = HATCH_CLOSE_DELAY;
		be.setChanged();
	}

	@Override
	protected void extraTick(ServerLevel level, BlockPos pos, BlockState state, IcbmComplexBlockEntity be) {
		if (be.hatchTimer > 0 && --be.hatchTimer == 0 && !be.countingDown()) {
			setHatch(level, pos, state.getValue(FACING), true);
			be.setChanged();
		}
	}

	private static void setHatch(ServerLevel level, BlockPos core, Direction facing, boolean closed) {
		for (BlockPos p : hatch(core, facing)) {
			BlockState s = level.getBlockState(p);
			if (closed && s.isAir()) {
				level.setBlock(p, SiloPartBlock.of(SiloPartBlock.Part.HATCH), Block.UPDATE_ALL);
			} else if (!closed && s.getBlock() instanceof SiloPartBlock) {
				level.setBlock(p, Blocks.AIR.defaultBlockState(), Block.UPDATE_ALL);
			}
		}
		Vec3 c = Vec3.atCenterOf(top(core, facing));
		level.playSound(null, c.x, c.y, c.z, closed ? SoundEvents.IRON_DOOR_CLOSE : SoundEvents.IRON_DOOR_OPEN, SoundSource.BLOCKS, 4.0F, 0.5F);
		level.playSound(null, c.x, c.y, c.z, closed ? SoundEvents.PISTON_CONTRACT : SoundEvents.PISTON_EXTEND, SoundSource.BLOCKS, 4.0F, 0.5F);
		level.sendParticles(ParticleTypes.CLOUD, c.x, c.y + 0.6, c.z, 20, 1.2, 0.2, 1.2, 0.03);
	}
}
