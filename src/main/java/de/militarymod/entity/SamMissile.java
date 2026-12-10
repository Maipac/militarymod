package de.militarymod.entity;

import java.util.UUID;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import org.jspecify.annotations.Nullable;

/**
 * Surface-to-air missile fired by a SAM site. Fast, but it can only turn so hard: a tight break at the right moment
 * or a burst of flares can make it miss. Proximity fuze; the warhead damages the aircraft, not the ground.
 */
public class SamMissile extends Entity {
	public static final double MAX_SPEED = 4.2;
	/** Proximity fuze radius. */
	public static final double FUZE = 3.5;
	private static final int BOOST_TICKS = 5;
	private static final int LIFETIME = 150;
	private static final float AIRCRAFT_DAMAGE = 48.0F;
	private static final float CREATURE_DAMAGE = 30.0F;

	/** Entity the seeker is locked on (synced so the crew gets a missile warning), -1 when decoyed or lost. */
	private static final EntityDataAccessor<Integer> DATA_TARGET = SynchedEntityData.defineId(SamMissile.class, EntityDataSerializers.INT);

	private int targetId = -1;
	private @Nullable Vec3 lastTargetPos;
	private Vec3 targetStep = Vec3.ZERO;
	private @Nullable Vec3 decoy;
	private int decoyTicks;
	private int lostTicks;
	private @Nullable UUID owner;

	public SamMissile(EntityType<? extends SamMissile> type, Level level) {
		super(type, level);
		this.noPhysics = true;
	}

	public static SamMissile launch(ServerLevel level, Vec3 pos, Vec3 dir, Entity target, @Nullable UUID owner) {
		SamMissile m = new SamMissile(ModEntities.SAM_MISSILE, level);
		m.setPos(pos);
		m.targetId = target.getId();
		m.entityData.set(DATA_TARGET, target.getId());
		m.owner = owner;
		m.setDeltaMovement(dir.normalize().scale(0.8));
		m.updateRotation();
		return m;
	}

	/** Entity the missile is homing on, as the clients see it (-1 = none). */
	public int trackedTarget() {
		return this.entityData.get(DATA_TARGET);
	}

	/**
	 * Flares released by the target: with the given chance the seeker switches to the flare cloud and the missile
	 * goes off harmlessly there. Rolled once per burst of flares.
	 */
	public boolean tryDecoy(Vec3 flare, RandomSource random, float chance) {
		if (decoy != null || random.nextFloat() >= chance) {
			return false;
		}
		decoy = flare;
		decoyTicks = 0;
		this.entityData.set(DATA_TARGET, -1);
		return true;
	}

	@Override
	protected void defineSynchedData(SynchedEntityData.Builder builder) {
		builder.define(DATA_TARGET, -1);
	}

	@Override
	public void tick() {
		super.tick();
		Vec3 v = this.getDeltaMovement();
		if (this.level() instanceof ServerLevel server) {
			if (this.tickCount > LIFETIME) {
				airburst(server);
				return;
			}
			Vec3 pos = this.position();
			double speed = Math.min(MAX_SPEED, 0.8 + this.tickCount * 0.22);
			Vec3 aim = null;
			if (decoy != null) {
				// the flares fall and burn out
				decoy = decoy.add(0, -0.3, 0);
				if (++decoyTicks > 40 || pos.distanceTo(decoy) < speed + 1.0) {
					airburst(server);
					return;
				}
				aim = decoy;
			} else {
				Entity target = targetId >= 0 ? server.getEntity(targetId) : null;
				if (target == null || !target.isAlive()) {
					this.entityData.set(DATA_TARGET, -1);
					if (++lostTicks > 15) {
						airburst(server);
						return;
					}
				} else {
					Vec3 tp = Guidance.center(target);
					if (lastTargetPos != null) {
						targetStep = targetStep.scale(0.5).add(tp.subtract(lastTargetPos).scale(0.5));
					}
					lastTargetPos = tp;
					double[] closest = Guidance.closestApproach(pos, v, tp, targetStep);
					if (this.tickCount > 2 && closest[0] < FUZE) {
						this.setPos(pos.add(v.scale(closest[1])));
						detonate(server, target, closest[0]);
						return;
					}
					// lead the target: aim at where it will be when the missile gets there
					double closing = Math.max(1.0, speed - targetStep.dot(tp.subtract(pos).normalize()));
					double t = Math.min(40.0, tp.distanceTo(pos) / closing);
					aim = tp.add(targetStep.scale(t));
				}
			}
			Vec3 dir = v.lengthSqr() > 1.0E-6 ? v.normalize() : new Vec3(0, 1, 0);
			if (aim != null && this.tickCount > BOOST_TICKS) {
				Vec3 wanted = aim.subtract(pos);
				if (wanted.lengthSqr() > 1.0E-6) {
					double maxTurn = Math.toRadians(this.tickCount < 12 ? 7.0 : 10.0);
					dir = Guidance.turn(dir, wanted.normalize(), maxTurn);
				}
			}
			v = dir.scale(speed);
			if (this.tickCount > 3) {
				BlockHitResult hit = server.clip(new ClipContext(pos, pos.add(v), ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, this));
				if (hit.getType() != HitResult.Type.MISS) {
					this.setPos(hit.getLocation());
					airburst(server);
					return;
				}
			}
			this.setDeltaMovement(v);
			this.needsSync = true;
		}
		this.setPos(this.position().add(v));
		this.updateRotation();
		if (this.level().isClientSide()) {
			Vec3 back = v.lengthSqr() > 1.0E-6 ? v.normalize() : new Vec3(0, 1, 0);
			double step = Math.max(0.5, v.length() / 4.0);
			for (int i = 0; i < 4; i++) {
				Vec3 p = this.position().subtract(back.scale(0.8 + i * step));
				if (i == 0) {
					this.level().addParticle(ParticleTypes.FLAME, p.x, p.y, p.z, 0, 0, 0);
				}
				this.level().addAlwaysVisibleParticle(ParticleTypes.CLOUD, true, p.x, p.y, p.z, 0, 0.005, 0);
			}
		} else if (this.tickCount == 1) {
			this.level().playSound(null, this.getX(), this.getY(), this.getZ(), SoundEvents.FIREWORK_ROCKET_LAUNCH, SoundSource.HOSTILE, 6.0F, 0.7F);
		} else if (this.tickCount % 8 == 0) {
			this.level().playSound(null, this.getX(), this.getY(), this.getZ(), SoundEvents.FIREWORK_ROCKET_LARGE_BLAST_FAR, SoundSource.HOSTILE, 3.0F, 1.6F);
		}
	}

	/** Proximity fuze went off next to the target: the closer, the harder the hit. */
	private void detonate(ServerLevel level, Entity target, double miss) {
		boolean aircraft = target instanceof FighterJetEntity || target instanceof GunshipEntity || target instanceof AttackHelicopterEntity;
		float damage = aircraft ? AIRCRAFT_DAMAGE * (float) Mth.clamp(1.25 - miss / FUZE * 0.75, 0.5, 1.0) : CREATURE_DAMAGE;
		Player shooter = owner != null ? level.getPlayerByUUID(owner) : null;
		DamageSource source = level.damageSources().explosion(this, shooter);
		target.setInvulnerableTime(0);
		target.hurtServer(level, source, damage);
		airburst(level);
	}

	private void airburst(ServerLevel level) {
		Vec3 p = this.position();
		level.sendParticles(ParticleTypes.EXPLOSION_EMITTER, true, true, p.x, p.y, p.z, 1, 0, 0, 0, 0);
		level.sendParticles(ParticleTypes.EXPLOSION, true, true, p.x, p.y, p.z, 6, 1.2, 1.2, 1.2, 0);
		level.sendParticles(ParticleTypes.LARGE_SMOKE, true, true, p.x, p.y, p.z, 24, 1.5, 1.5, 1.5, 0.04);
		level.playSound(null, p.x, p.y, p.z, SoundEvents.GENERIC_EXPLODE.value(), SoundSource.HOSTILE, 10.0F, 0.9F);
		level.playSound(null, p.x, p.y, p.z, SoundEvents.FIREWORK_ROCKET_LARGE_BLAST_FAR, SoundSource.HOSTILE, 12.0F, 0.7F);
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
