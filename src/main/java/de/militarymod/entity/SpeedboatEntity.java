package de.militarymod.entity;

import de.militarymod.item.ModItems;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityDimensions;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.vehicle.boat.Boat;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;

/**
 * A small, fast motor boat for two people. It is an ordinary boat (so it floats, steers, gets right-clicked and
 * can be moored at the dock of the aircraft carrier like any other boat), with a stronger engine: while the driver
 * holds forward it pushes on top of the paddle, which about doubles the top speed.
 */
public class SpeedboatEntity extends Boat {
	/** Extra push per tick; the paddle gives 0.04 and the water holds the boat back by a tenth per tick. */
	private static final double THRUST = 0.05;
	/** Seats: driver in front, passenger behind (blocks along the boat). */
	private static final float[] SEAT = {0.45F, -0.55F};

	private boolean throttle;

	public SpeedboatEntity(EntityType<? extends SpeedboatEntity> type, Level level) {
		super(type, level, () -> ModItems.SPEEDBOAT);
	}

	/** The pressed keys of the driver (only the driver's own game calls this): forward is the throttle. */
	@Override
	public void setInput(boolean left, boolean right, boolean up, boolean down) {
		super.setInput(left, right, up, down);
		this.throttle = up;
	}

	@Override
	public void tick() {
		if (this.throttle && this.isLocalInstanceAuthoritative() && this.isInWater() && !this.isUnderWater()) {
			float yaw = this.getYRot() * Mth.DEG_TO_RAD;
			this.setDeltaMovement(this.getDeltaMovement().add(-Mth.sin(yaw) * THRUST, 0.0, Mth.cos(yaw) * THRUST));
		}
		super.tick();
		if (this.level().isClientSide() && this.isInWater()) {
			Vec3 v = this.getDeltaMovement();
			double speed = Math.sqrt(v.x * v.x + v.z * v.z);
			if (speed > 0.25) {
				// a white wake behind the stern
				float yaw = this.getYRot() * Mth.DEG_TO_RAD;
				double x = this.getX() + Mth.sin(yaw) * 1.1;
				double z = this.getZ() - Mth.cos(yaw) * 1.1;
				for (int i = 0; i < 2; i++) {
					this.level().addParticle(ParticleTypes.SPLASH, x + (this.random.nextDouble() - 0.5) * 0.6, this.getY() + 0.3, z + (this.random.nextDouble() - 0.5) * 0.6,
						-v.x * 0.2, 0.15, -v.z * 0.2);
				}
			}
		}
	}

	@Override
	protected Vec3 getPassengerAttachmentPoint(Entity passenger, EntityDimensions dimensions, float scale) {
		int seat = Mth.clamp(this.getPassengers().indexOf(passenger), 0, SEAT.length - 1);
		return new Vec3(0.0, this.rideHeight(dimensions), SEAT[seat]).yRot(-this.getYRot() * Mth.DEG_TO_RAD);
	}

	@Override
	protected double rideHeight(EntityDimensions dimensions) {
		return 0.35;
	}
}
