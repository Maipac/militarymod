package de.militarymod.block;

import net.minecraft.core.BlockPos;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;

/** Target memory and launch countdown of the ICBM launch complex and the missile silo. */
public class IcbmComplexBlockEntity extends BlockEntity implements TargetHolder {
	private boolean hasTarget;
	private int targetX;
	private int targetZ;
	/** Ticks until lift-off, -1 when no launch is in progress. */
	int countdown = -1;
	double launchX;
	double launchZ;
	/** Team on whose behalf the current launch happens (-1: none) and the satellite an anti-satellite rocket aims at (-1: none). */
	int launchTeam = -1;
	int launchSatellite = -1;
	/** Missile silo: ticks until the blast doors close again. */
	int hatchTimer;

	public IcbmComplexBlockEntity(BlockPos pos, BlockState state) {
		super(ModBlocks.ICBM_COMPLEX_ENTITY, pos, state);
	}

	@Override
	public boolean hasTarget() {
		return hasTarget;
	}

	@Override
	public int targetX() {
		return targetX;
	}

	@Override
	public int targetZ() {
		return targetZ;
	}

	@Override
	public void setTarget(int x, int z) {
		this.hasTarget = true;
		this.targetX = x;
		this.targetZ = z;
		this.setChanged();
	}

	public boolean countingDown() {
		return countdown >= 0;
	}

	@Override
	protected void loadAdditional(ValueInput input) {
		super.loadAdditional(input);
		this.hasTarget = input.getBooleanOr("HasTarget", false);
		this.targetX = input.getIntOr("TargetX", 0);
		this.targetZ = input.getIntOr("TargetZ", 0);
		this.countdown = input.getIntOr("Countdown", -1);
		this.launchX = input.getDoubleOr("LaunchX", 0);
		this.launchZ = input.getDoubleOr("LaunchZ", 0);
		this.launchTeam = input.getIntOr("LaunchTeam", -1);
		this.launchSatellite = input.getIntOr("LaunchSatellite", -1);
		this.hatchTimer = input.getIntOr("HatchTimer", 0);
	}

	@Override
	protected void saveAdditional(ValueOutput output) {
		super.saveAdditional(output);
		output.putBoolean("HasTarget", hasTarget);
		output.putInt("TargetX", targetX);
		output.putInt("TargetZ", targetZ);
		output.putInt("Countdown", countdown);
		output.putDouble("LaunchX", launchX);
		output.putDouble("LaunchZ", launchZ);
		output.putInt("LaunchTeam", launchTeam);
		output.putInt("LaunchSatellite", launchSatellite);
		output.putInt("HatchTimer", hatchTimer);
	}
}
