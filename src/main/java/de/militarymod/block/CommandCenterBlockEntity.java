package de.militarymod.block;

import net.minecraft.core.BlockPos;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;

/** Remembers the target coordinates entered at the console. */
public class CommandCenterBlockEntity extends BlockEntity implements TargetHolder {
	private boolean hasTarget;
	private int targetX;
	private int targetZ;

	public CommandCenterBlockEntity(BlockPos pos, BlockState state) {
		super(ModBlocks.COMMAND_CENTER_ENTITY, pos, state);
	}

	public boolean hasTarget() {
		return hasTarget;
	}

	public int targetX() {
		return targetX;
	}

	public int targetZ() {
		return targetZ;
	}

	public void setTarget(int x, int z) {
		this.hasTarget = true;
		this.targetX = x;
		this.targetZ = z;
		this.setChanged();
	}

	@Override
	protected void loadAdditional(ValueInput input) {
		super.loadAdditional(input);
		this.hasTarget = input.getBooleanOr("HasTarget", false);
		this.targetX = input.getIntOr("TargetX", 0);
		this.targetZ = input.getIntOr("TargetZ", 0);
	}

	@Override
	protected void saveAdditional(ValueOutput output) {
		super.saveAdditional(output);
		output.putBoolean("HasTarget", hasTarget);
		output.putInt("TargetX", targetX);
		output.putInt("TargetZ", targetZ);
	}
}
