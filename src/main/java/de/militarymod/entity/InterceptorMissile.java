package de.militarymod.entity;

import de.militarymod.Hits;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Mth;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;
import net.minecraft.world.phys.Vec3;

/** Small, very fast homing missile fired by an air defense battery against incoming missiles and rockets. */
public class InterceptorMissile extends Entity {
	private static final double MAX_SPEED = 5.0;
	private static final double KILL_DISTANCE = 4.5;
	private int targetId = -1;

	public InterceptorMissile(EntityType<? extends InterceptorMissile> type, Level level) {
		super(type, level);
		this.noPhysics = true;
	}

	public static InterceptorMissile launch(ServerLevel level, Vec3 pos, Entity target) {
		InterceptorMissile m = new InterceptorMissile(ModEntities.INTERCEPTOR, level);
		m.setPos(pos);
		m.targetId = target.getId();
		m.setDeltaMovement(new Vec3((level.getRandom().nextDouble() - 0.5) * 0.2, 1.2, (level.getRandom().nextDouble() - 0.5) * 0.2));
		m.updateRotation();
		return m;
	}

	public int targetId() {
		return targetId;
	}

	@Override
	protected void defineSynchedData(SynchedEntityData.Builder builder) {}

	@Override
	public void tick() {
		super.tick();
		Vec3 v = this.getDeltaMovement();
		if (this.level() instanceof ServerLevel server) {
			Entity target = targetId >= 0 ? server.getEntity(targetId) : null;
			if (target == null || !target.isAlive() || this.tickCount > 120) {
				selfDestruct(server);
				return;
			}
			double speed = Math.min(MAX_SPEED, 1.2 + this.tickCount * 0.3);
			Vec3 tv = target.getDeltaMovement();
			Vec3 to = target.position().subtract(this.position());
			double dist = to.length();
			if (dist < KILL_DISTANCE + speed * 0.5) {
				hit(server, target);
				return;
			}
			// lead the target: aim where it will be when we get there
			double t = dist / (speed + tv.length() + 0.1);
			Vec3 aim = target.position().add(tv.scale(t)).subtract(this.position());
			Vec3 desired = aim.normalize().scale(speed);
			double turn = this.tickCount < 6 ? 0.15 : 0.45;
			v = v.add(desired.subtract(v).scale(turn));
			v = v.normalize().scale(speed);
			this.setDeltaMovement(v);
			this.needsSync = true;
		}
		this.setPos(this.position().add(v));
		this.updateRotation();
		if (this.level().isClientSide()) {
			Vec3 back = v.lengthSqr() > 1.0E-6 ? v.normalize() : new Vec3(0, 1, 0);
			for (int i = 0; i < 3; i++) {
				Vec3 p = this.position().subtract(back.scale(0.6 + i * Math.min(1.5, v.length() / 3)));
				this.level().addParticle(ParticleTypes.FLAME, p.x, p.y, p.z, 0, 0, 0);
				this.level().addAlwaysVisibleParticle(ParticleTypes.CLOUD, true, p.x, p.y, p.z, 0, 0.01, 0);
			}
		} else if (this.tickCount == 1) {
			this.level().playSound(null, this.getX(), this.getY(), this.getZ(), SoundEvents.FIREWORK_ROCKET_LAUNCH, SoundSource.BLOCKS, 4.0F, 1.4F);
		}
	}

	private void hit(ServerLevel level, Entity target) {
		float chance;
		if (target instanceof LongRangeMissile m) {
			chance = m.missileType().interceptChance;
		} else {
			chance = 0.9F;
		}
		boolean kill = level.getRandom().nextFloat() < chance;
		if (kill) {
			if (target instanceof LongRangeMissile m) {
				m.intercept(level);
			} else if (target instanceof DroneEntity) {
				// the drone is shot to pieces; a warhead goes off where it was
				level.sendParticles(ParticleTypes.EXPLOSION, true, true, target.getX(), target.getY(), target.getZ(), 3, 0.5, 0.5, 0.5, 0);
				Hits.clearPause(target);
				target.hurtServer(level, level.damageSources().explosion(this, null), 100.0F);
			} else {
				level.sendParticles(ParticleTypes.EXPLOSION, true, true, target.getX(), target.getY(), target.getZ(), 3, 0.5, 0.5, 0.5, 0);
				level.playSound(null, target.getX(), target.getY(), target.getZ(), SoundEvents.GENERIC_EXPLODE.value(), SoundSource.HOSTILE, 6.0F, 1.0F);
				target.discard();
			}
		}
		selfDestruct(level);
	}

	private void selfDestruct(ServerLevel level) {
		Vec3 p = this.position();
		level.sendParticles(ParticleTypes.EXPLOSION, true, true, p.x, p.y, p.z, 2, 0.4, 0.4, 0.4, 0);
		level.sendParticles(ParticleTypes.LARGE_SMOKE, true, true, p.x, p.y, p.z, 12, 0.8, 0.8, 0.8, 0.02);
		level.playSound(null, p.x, p.y, p.z, SoundEvents.FIREWORK_ROCKET_BLAST_FAR, SoundSource.BLOCKS, 8.0F, 0.9F);
		this.discard();
	}

	private void updateRotation() {
		Vec3 v = this.getDeltaMovement();
		double h = v.horizontalDistance();
		if (v.lengthSqr() < 1.0E-6) {
			return;
		}
		if (h > 1.0E-4) {
			this.setYRot((float) (Mth.atan2(v.x, v.z) * Mth.RAD_TO_DEG));
		}
		this.setXRot((float) (Mth.atan2(v.y, h) * Mth.RAD_TO_DEG));
		this.yRotO = this.getYRot();
		this.xRotO = this.getXRot();
	}

	@Override
	public boolean shouldRenderAtSqrDistance(double distance) {
		return distance < 512 * 512;
	}

	@Override
	public boolean hurtServer(ServerLevel level, DamageSource source, float damage) {
		return false;
	}

	@Override
	public boolean isPickable() {
		return false;
	}

	@Override
	protected void readAdditionalSaveData(ValueInput input) {}

	@Override
	protected void addAdditionalSaveData(ValueOutput output) {}
}
