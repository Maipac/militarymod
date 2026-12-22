package de.militarymod.entity;

import de.militarymod.Hits;
import java.util.UUID;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.TicketType;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import org.jspecify.annotations.Nullable;

/**
 * Homing missile against aircraft: the surface-to-air missile of a SAM site and the two air-to-air missiles of the
 * air superiority fighter (see {@link Kind}). Fast, but it can only turn so hard: a tight break at the right moment
 * or a burst of flares can make it miss. Proximity fuze; the warhead damages the aircraft, not the ground.
 */
public class SamMissile extends Entity {
	public static final double MAX_SPEED = 4.2;
	/** Proximity fuze radius. */
	public static final double FUZE = 3.5;

	/**
	 * What kind of missile it is. All of them fly the same guidance; they differ in speed, range, how hard they turn,
	 * the size of the warhead and how well flares fool them.
	 */
	public enum Kind {
		/** Fired from a SAM site, a ship or an air-defence vehicle. */
		SAM(0.8, 0.22, 4.2, 5, 150, 7.0, 10.0, 48.0F, 30.0F, 3.5, 1.0F, Integer.MAX_VALUE, 4.2, false),
		/** Long-range radar missile (AIM-120 style): fast and far, with an active radar seeker that flares only partly fool. */
		AMRAAM(1.6, 0.17, 3.9, 8, 190, 5.0, 7.5, 62.0F, 40.0F, 4.0, 0.4F, 120, 2.3, true),
		/** Short-range heat seeker (AIM-9 style): turns very hard, but flares draw it away. */
		SIDEWINDER(1.4, 0.24, 3.4, 6, 110, 10.0, 14.0, 46.0F, 30.0F, 3.2, 1.1F, 80, 2.0, false);

		final double startSpeed;
		final double accel;
		final double maxSpeed;
		final int boostTicks;
		final int lifetime;
		final double earlyTurn;
		final double turn;
		final float aircraftDamage;
		final float creatureDamage;
		final double fuze;
		final float flareFactor;
		/** After this many ticks the motor is burnt out and the missile slows down, to {@link #floorSpeed}. */
		final int burnout;
		final double floorSpeed;
		/** Keeps the chunks around it loaded and ticking so that a long shot is not frozen on the way. */
		final boolean keepsChunks;

		Kind(double startSpeed, double accel, double maxSpeed, int boostTicks, int lifetime, double earlyTurn, double turn, float aircraftDamage,
			float creatureDamage, double fuze, float flareFactor, int burnout, double floorSpeed, boolean keepsChunks) {
			this.startSpeed = startSpeed;
			this.accel = accel;
			this.maxSpeed = maxSpeed;
			this.boostTicks = boostTicks;
			this.lifetime = lifetime;
			this.earlyTurn = earlyTurn;
			this.turn = turn;
			this.aircraftDamage = aircraftDamage;
			this.creatureDamage = creatureDamage;
			this.fuze = fuze;
			this.flareFactor = flareFactor;
			this.burnout = burnout;
			this.floorSpeed = floorSpeed;
			this.keepsChunks = keepsChunks;
		}

		/** Longest distance this missile covers under power: a rough range for the pilot's display. */
		public double range() {
			return maxSpeed * Math.min(lifetime, burnout == Integer.MAX_VALUE ? lifetime : burnout + 40);
		}
	}

	/** Entity the seeker is locked on (synced so the crew gets a missile warning), -1 when decoyed or lost. */
	private static final EntityDataAccessor<Integer> DATA_TARGET = SynchedEntityData.defineId(SamMissile.class, EntityDataSerializers.INT);
	private static final EntityDataAccessor<Integer> DATA_KIND = SynchedEntityData.defineId(SamMissile.class, EntityDataSerializers.INT);

	private int targetId = -1;
	private @Nullable Vec3 lastTargetPos;
	private Vec3 targetStep = Vec3.ZERO;
	private @Nullable Vec3 decoy;
	private int decoyTicks;
	private int lostTicks;
	private @Nullable UUID owner;
	private double startSpeed = Kind.SAM.startSpeed;
	private double speedNow = Kind.SAM.startSpeed;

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

	/**
	 * An air-to-air missile leaving an aircraft that flies at {@code launcherSpeed} blocks per tick: it never starts
	 * slower than the aircraft, so it does not hang behind it.
	 */
	public static SamMissile launchAir(ServerLevel level, Vec3 pos, Vec3 dir, Entity target, @Nullable UUID owner, Kind kind, double launcherSpeed) {
		SamMissile m = new SamMissile(ModEntities.SAM_MISSILE, level);
		m.setPos(pos);
		m.targetId = target.getId();
		m.entityData.set(DATA_TARGET, target.getId());
		m.entityData.set(DATA_KIND, kind.ordinal());
		m.owner = owner;
		m.startSpeed = Math.max(kind.startSpeed, launcherSpeed + 0.3);
		m.speedNow = m.startSpeed;
		m.setDeltaMovement(dir.normalize().scale(m.startSpeed));
		m.updateRotation();
		return m;
	}

	public Kind kind() {
		int k = this.entityData.get(DATA_KIND);
		return k >= 0 && k < Kind.values().length ? Kind.values()[k] : Kind.SAM;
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
		if (decoy != null || random.nextFloat() >= chance * kind().flareFactor) {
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
		builder.define(DATA_KIND, 0);
	}

	@Override
	public void tick() {
		super.tick();
		Vec3 v = this.getDeltaMovement();
		if (this.level() instanceof ServerLevel server) {
			Kind kind = kind();
			if (this.tickCount > kind.lifetime) {
				airburst(server);
				return;
			}
			Vec3 pos = this.position();
			double speed = Math.min(kind.maxSpeed, startSpeed + this.tickCount * kind.accel);
			if (this.tickCount > kind.burnout) {
				// the motor is spent: the missile coasts and bleeds speed in the turns
				speedNow = Math.max(kind.floorSpeed, Math.min(speedNow, speed) - 0.03);
				speed = Math.min(speed, speedNow);
			} else {
				speedNow = speed;
			}
			if (kind.keepsChunks && this.tickCount % 10 == 1) {
				server.getChunkSource().addTicketWithRadius(TicketType.PORTAL, ChunkPos.containing(this.blockPosition()), 3);
			}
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
					if (this.tickCount > 2 && closest[0] < kind.fuze) {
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
			if (aim != null && this.tickCount > kind.boostTicks) {
				Vec3 wanted = aim.subtract(pos);
				if (wanted.lengthSqr() > 1.0E-6) {
					double maxTurn = Math.toRadians(this.tickCount < 12 ? kind.earlyTurn : kind.turn);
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
			this.level().playSound(null, this.getX(), this.getY(), this.getZ(), SoundEvents.FIREWORK_ROCKET_LAUNCH,
				kind() == Kind.SAM ? SoundSource.HOSTILE : SoundSource.PLAYERS, kind() == Kind.SAM ? 6.0F : 3.0F, kind() == Kind.SIDEWINDER ? 1.0F : 0.7F);
		} else if (this.tickCount % 8 == 0) {
			this.level().playSound(null, this.getX(), this.getY(), this.getZ(), SoundEvents.FIREWORK_ROCKET_LARGE_BLAST_FAR, SoundSource.HOSTILE, 3.0F, 1.6F);
		}
	}

	/** Proximity fuze went off next to the target: the closer, the harder the hit. */
	private void detonate(ServerLevel level, Entity target, double miss) {
		boolean aircraft = target instanceof FighterJetEntity || target instanceof GunshipEntity || target instanceof AttackHelicopterEntity;
		Kind kind = kind();
		float damage = aircraft ? kind.aircraftDamage * (float) Mth.clamp(1.25 - miss / kind.fuze * 0.75, 0.5, 1.0) : kind.creatureDamage;
		Player shooter = owner != null ? level.getPlayerByUUID(owner) : null;
		DamageSource source = level.damageSources().explosion(this, shooter);
		Hits.clearPause(target);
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
