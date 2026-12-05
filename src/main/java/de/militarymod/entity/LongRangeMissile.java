package de.militarymod.entity;

import de.militarymod.missile.MissileStrikes;
import de.militarymod.missile.MissileType;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Mth;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;

/**
 * Long-range missile. Two phases:
 * ASCENT – lifts off the pad, climbs and leaves the area, then hands over to {@link MissileStrikes};
 * DESCENT – spawned above the target, dives and detonates on impact.
 * The flight in between is simulated, so no chunks along the route have to be loaded.
 */
public class LongRangeMissile extends Entity {
	public static final int ASCENT = 0;
	public static final int DESCENT = 1;

	private static final EntityDataAccessor<Integer> DATA_TYPE = SynchedEntityData.defineId(LongRangeMissile.class, EntityDataSerializers.INT);
	private static final EntityDataAccessor<Integer> DATA_PHASE = SynchedEntityData.defineId(LongRangeMissile.class, EntityDataSerializers.INT);

	private Vec3 target = Vec3.ZERO;
	private double launchY;

	public LongRangeMissile(EntityType<? extends LongRangeMissile> type, Level level) {
		super(type, level);
		this.noPhysics = true;
	}

	public static LongRangeMissile ascent(ServerLevel level, MissileType type, Vec3 pos, Vec3 target) {
		LongRangeMissile m = new LongRangeMissile(ModEntities.LONG_RANGE_MISSILE, level);
		m.setPos(pos);
		m.entityData.set(DATA_TYPE, type.ordinal());
		m.entityData.set(DATA_PHASE, ASCENT);
		m.target = target;
		m.launchY = pos.y;
		m.setDeltaMovement(0, 0.15, 0);
		m.setXRot(90.0F);
		return m;
	}

	public static LongRangeMissile descent(ServerLevel level, MissileType type, Vec3 start, Vec3 impact, double speed) {
		LongRangeMissile m = new LongRangeMissile(ModEntities.LONG_RANGE_MISSILE, level);
		m.setPos(start);
		m.entityData.set(DATA_TYPE, type.ordinal());
		m.entityData.set(DATA_PHASE, DESCENT);
		m.target = impact;
		m.setDeltaMovement(impact.subtract(start).normalize().scale(speed));
		m.updateRotation();
		return m;
	}

	public MissileType missileType() {
		return MissileType.byId(this.entityData.get(DATA_TYPE));
	}

	/** Impact point (descent) or aim point (ascent). */
	public Vec3 target() {
		return target;
	}

	/** Destroyed in flight by an interceptor: harmless airburst, no warhead detonation. */
	public void intercept(ServerLevel level) {
		if (this.isRemoved()) {
			return;
		}
		Vec3 p = this.position();
		float s = missileType().renderScale;
		level.sendParticles(ParticleTypes.EXPLOSION_EMITTER, true, true, p.x, p.y, p.z, 1, 0, 0, 0, 0);
		level.sendParticles(ParticleTypes.EXPLOSION, true, true, p.x, p.y, p.z, (int) (6 * s), 1.5 * s, 1.5 * s, 1.5 * s, 0);
		level.sendParticles(ParticleTypes.LARGE_SMOKE, true, true, p.x, p.y, p.z, (int) (30 * s), 2.0 * s, 2.0 * s, 2.0 * s, 0.05);
		level.playSound(null, p.x, p.y, p.z, SoundEvents.GENERIC_EXPLODE.value(), SoundSource.HOSTILE, 12.0F, 0.7F);
		level.playSound(null, p.x, p.y, p.z, SoundEvents.FIREWORK_ROCKET_LARGE_BLAST_FAR, SoundSource.HOSTILE, 16.0F, 0.6F);
		this.discard();
	}

	public int phase() {
		return this.entityData.get(DATA_PHASE);
	}

	@Override
	protected void defineSynchedData(SynchedEntityData.Builder builder) {
		builder.define(DATA_TYPE, MissileType.CRUISE.ordinal());
		builder.define(DATA_PHASE, ASCENT);
	}

	@Override
	public void tick() {
		super.tick();
		Vec3 v = this.getDeltaMovement();

		if (this.level() instanceof ServerLevel server) {
			if (phase() == ASCENT) {
				v = ascentVelocity(v);
				this.setDeltaMovement(v);
				this.needsSync = true;
			}
			// collision along this tick's path
			Vec3 from = this.position();
			Vec3 to = from.add(v);
			if (phase() == DESCENT && v.lengthSqr() > 1.0E-6) {
				// the warhead sits at the nose, well ahead of the entity origin on big missiles
				to = to.add(v.normalize().scale(28.0 / 16.0 * 1.6 * missileType().renderScale));
			}
			if (!(phase() == ASCENT && this.tickCount < 6)) {
				BlockHitResult hit = this.level().clip(new ClipContext(from, to, ClipContext.Block.COLLIDER, ClipContext.Fluid.ANY, this));
				if (hit.getType() != HitResult.Type.MISS) {
					this.setPos(hit.getLocation());
					detonate(server);
					return;
				}
			}
			boolean icbm = missileType().strategic();
			boolean satellite = missileType() == MissileType.SATELLITE;
			if (phase() == ASCENT && (this.getY() > launchY + (satellite ? 260 : icbm ? 180 : 110) || this.getY() > server.getMaxY() + (satellite ? 96 : 32) || this.tickCount > (satellite ? 420 : icbm ? 320 : 160))) {
				if (satellite) {
					de.militarymod.missile.SatelliteNetwork.reachOrbit(server, this.position());
				} else {
					MissileStrikes.inbound(server, missileType(), this.position(), target);
				}
				this.discard();
				return;
			}
			if (phase() == DESCENT && (this.tickCount > 300 || this.getY() < server.getMinY())) {
				detonate(server);
				return;
			}
		}

		this.setPos(this.position().add(v));
		this.updateRotation();

		if (this.level().isClientSide()) {
			spawnTrail(v);
		} else if (phase() == ASCENT && this.tickCount % 10 == 0) {
			boolean icbm = missileType().strategic();
			this.level().playSound(null, this.getX(), this.getY(), this.getZ(), SoundEvents.FIREWORK_ROCKET_LARGE_BLAST_FAR, SoundSource.HOSTILE, icbm ? 24.0F : 4.0F, icbm ? 0.3F : 0.5F);
			if (icbm && this.tickCount % 20 == 0) {
				this.level().playSound(null, this.getX(), this.getY(), this.getZ(), SoundEvents.GENERIC_EXPLODE.value(), SoundSource.HOSTILE, 16.0F, 0.3F);
			}
		}
	}

	/** Accelerates upwards, then pitches over gently towards the target. */
	private Vec3 ascentVelocity(Vec3 v) {
		boolean icbm = missileType().strategic();
		double vy = Math.min(v.y + (icbm ? 0.022 : 0.06), icbm ? 2.6 : 2.2);
		int tiltStart = icbm ? 90 : 25;
		Vec3 horiz = Vec3.ZERO;
		if (this.tickCount > tiltStart && missileType() != MissileType.SATELLITE) {
			Vec3 dir = new Vec3(target.x - this.getX(), 0, target.z - this.getZ());
			if (dir.lengthSqr() > 1.0E-4) {
				double tilt = Math.min((this.tickCount - tiltStart) * (icbm ? 0.012 : 0.02), 0.9);
				horiz = dir.normalize().scale(tilt);
			}
		}
		return new Vec3(horiz.x, vy, horiz.z);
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

	private void spawnTrail(Vec3 v) {
		Level level = this.level();
		Vec3 back = v.lengthSqr() > 1.0E-6 ? v.normalize() : new Vec3(0, 1, 0);
		float s = missileType().renderScale;
		// distance from the entity origin to the nozzle (model units 19px * render scale)
		double tail = 19.0 / 16.0 * 1.6 * s;
		int puffs = s > 2 ? 8 : 3;
		double spread = s > 2 ? 0.25 * s : 0.3;
		for (int i = 0; i < puffs; i++) {
			Vec3 p = this.position().subtract(back.scale(tail + i * 0.6));
			level.addParticle(ParticleTypes.FLAME, p.x + rnd(spread * 0.5), p.y, p.z + rnd(spread * 0.5), -back.x * 0.2 + rnd(0.05), -back.y * 0.2 + rnd(0.05), -back.z * 0.2 + rnd(0.05));
			level.addAlwaysVisibleParticle(ParticleTypes.CAMPFIRE_SIGNAL_SMOKE, true, p.x + rnd(spread), p.y + rnd(spread), p.z + rnd(spread), 0, 0.02, 0);
		}
		if (phase() == ASCENT && this.tickCount < (s > 2 ? 80 : 30)) {
			double ground = this.position().y - tail;
			for (int i = 0; i < (s > 2 ? 14 : 4); i++) {
				level.addParticle(ParticleTypes.LARGE_SMOKE, this.getX() + rnd(1.5 * s), ground, this.getZ() + rnd(1.5 * s), rnd(0.3 * s), 0.02, rnd(0.3 * s));
			}
		}
	}

	private double rnd(double scale) {
		return (this.random.nextDouble() * 2 - 1) * scale;
	}

	private void detonate(ServerLevel level) {
		MissileStrikes.detonate(level, missileType(), this.position(), this);
		this.discard();
	}

	@Override
	public boolean shouldRenderAtSqrDistance(double distance) {
		return distance < 640 * 640;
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
	protected void readAdditionalSaveData(ValueInput input) {
		this.entityData.set(DATA_TYPE, input.getIntOr("MissileType", MissileType.CRUISE.ordinal()));
		this.entityData.set(DATA_PHASE, input.getIntOr("Phase", ASCENT));
		this.target = new Vec3(input.getDoubleOr("TargetX", 0), input.getDoubleOr("TargetY", 0), input.getDoubleOr("TargetZ", 0));
		this.launchY = input.getDoubleOr("LaunchY", this.getY());
	}

	@Override
	protected void addAdditionalSaveData(ValueOutput output) {
		output.putInt("MissileType", missileType().ordinal());
		output.putInt("Phase", phase());
		output.putDouble("TargetX", target.x);
		output.putDouble("TargetY", target.y);
		output.putDouble("TargetZ", target.z);
		output.putDouble("LaunchY", launchY);
	}
}
