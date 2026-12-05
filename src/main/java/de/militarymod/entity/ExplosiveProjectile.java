package de.militarymod.entity;

import de.militarymod.item.ModItems;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.projectile.throwableitemprojectile.ThrowableItemProjectile;
import net.minecraft.world.item.Item;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;
import net.minecraft.world.phys.EntityHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;

/** Rockets, guided missiles, artillery rockets and tank shells. */
public class ExplosiveProjectile extends ThrowableItemProjectile {
	public enum Kind {
		ROCKET(3.0F, 14.0F, 0.006, 200),
		GUIDED_MISSILE(3.5F, 24.0F, 0.0, 240),
		ARTILLERY_ROCKET(3.5F, 10.0F, 0.03, 300),
		TANK_SHELL(3.0F, 30.0F, 0.01, 200),
		BOMB(5.0F, 30.0F, BOMB_GRAVITY, 600),
		BOFORS(2.2F, 14.0F, 0.005, 100),
		HOWITZER(5.5F, 40.0F, 0.012, 160);

		final float power;
		final float directDamage;
		final double gravity;
		final int maxLife;

		Kind(float power, float directDamage, double gravity, int maxLife) {
			this.power = power;
			this.directDamage = directDamage;
			this.gravity = gravity;
			this.maxLife = maxLife;
		}
	}

	/** Bomb ballistics, also used by the jet's bomb sight on the client. */
	public static final double BOMB_GRAVITY = 0.04;
	public static final float BOMB_DRAG = 0.99F;
	/** Air drag of everything but bombs. */
	public static final float SHELL_DRAG = 0.999F;

	private int targetId = -1;
	private double guidedSpeed = 2.0;

	public ExplosiveProjectile(EntityType<? extends ExplosiveProjectile> type, Level level, Kind kind) {
		super(type, level);
	}

	public static ExplosiveProjectile create(EntityType<? extends ExplosiveProjectile> type, Level level, Kind kind, LivingEntity owner, Vec3 pos) {
		ExplosiveProjectile p = new ExplosiveProjectile(type, level, kind);
		p.setOwner(owner);
		p.setPos(pos.x, pos.y, pos.z);
		return p;
	}

	/** Derived from the entity type, so it is available during super-construction (synched data defaults). */
	public Kind kind() {
		EntityType<?> t = this.getType();
		if (t == ModEntities.GUIDED_MISSILE) return Kind.GUIDED_MISSILE;
		if (t == ModEntities.ARTILLERY_ROCKET) return Kind.ARTILLERY_ROCKET;
		if (t == ModEntities.TANK_SHELL) return Kind.TANK_SHELL;
		if (t == ModEntities.AIRCRAFT_BOMB) return Kind.BOMB;
		if (t == ModEntities.BOFORS_SHELL) return Kind.BOFORS;
		if (t == ModEntities.HOWITZER_SHELL) return Kind.HOWITZER;
		return Kind.ROCKET;
	}

	public void setTarget(Entity target, double speed) {
		this.targetId = target == null ? -1 : target.getId();
		this.guidedSpeed = speed;
	}

	@Override
	protected Item getDefaultItem() {
		return switch (kind()) {
			case ROCKET -> ModItems.ROCKET;
			case GUIDED_MISSILE -> ModItems.GUIDED_MISSILE;
			case ARTILLERY_ROCKET -> ModItems.ARTILLERY_ROCKET;
			case TANK_SHELL -> ModItems.TANK_SHELL;
			case BOMB -> ModItems.AIRCRAFT_BOMB;
			case BOFORS -> ModItems.BOFORS_SHELL;
			case HOWITZER -> ModItems.HOWITZER_SHELL;
		};
	}

	@Override
	protected double getDefaultGravity() {
		return kind().gravity;
	}

	@Override
	protected float getAirDrag() {
		return kind() == Kind.BOMB ? BOMB_DRAG : SHELL_DRAG;
	}

	@Override
	public void tick() {
		if (!this.level().isClientSide() && kind() == Kind.GUIDED_MISSILE && targetId >= 0 && this.tickCount > 4) {
			Entity target = this.level().getEntity(targetId);
			if (target != null && target.isAlive()) {
				Vec3 aim = target.getBoundingBox().getCenter().subtract(this.position());
				Vec3 desired = aim.normalize().scale(guidedSpeed);
				Vec3 v = this.getDeltaMovement();
				Vec3 steered = v.add(desired.subtract(v).scale(0.18));
				this.setDeltaMovement(steered.normalize().scale(guidedSpeed));
				this.needsSync = true;
			}
		}
		super.tick();
		if (this.level().isClientSide()) {
			Vec3 v = this.getDeltaMovement();
			Vec3 back = this.position().subtract(v.scale(0.5));
			this.level().addParticle(ParticleTypes.LARGE_SMOKE, back.x, back.y, back.z, 0, 0.02, 0);
			if (kind() != Kind.TANK_SHELL && kind() != Kind.BOMB && kind() != Kind.BOFORS && kind() != Kind.HOWITZER) {
				this.level().addParticle(ParticleTypes.FLAME, back.x, back.y, back.z, -v.x * 0.1, -v.y * 0.1, -v.z * 0.1);
			}
		} else if (this.tickCount > kind().maxLife) {
			detonate();
		} else if (kind() == Kind.BOMB && this.isInWater()) {
			// bombs go off on the water surface instead of sinking silently to the sea floor
			if (this.level() instanceof ServerLevel server) {
				server.sendParticles(ParticleTypes.SPLASH, this.getX(), this.getY() + 0.5, this.getZ(), 80, 2.0, 0.6, 2.0, 0.4);
				server.sendParticles(ParticleTypes.BUBBLE, this.getX(), this.getY(), this.getZ(), 60, 2.0, 1.0, 2.0, 0.2);
				server.sendParticles(ParticleTypes.CLOUD, this.getX(), this.getY() + 1.0, this.getZ(), 30, 1.5, 2.5, 1.5, 0.08);
			}
			detonate();
		}
	}

	@Override
	protected void onHitEntity(EntityHitResult hit) {
		super.onHitEntity(hit);
		if (this.level() instanceof ServerLevel server) {
			Entity target = hit.getEntity();
			DamageSource source = this.damageSources().explosion(this, this.getOwner());
			target.setInvulnerableTime(0);
			target.hurtServer(server, source, kind().directDamage);
		}
	}

	@Override
	protected void onHit(HitResult hit) {
		super.onHit(hit);
		if (!this.level().isClientSide()) {
			detonate();
		}
	}

	private void detonate() {
		if (this.isRemoved()) {
			return;
		}
		this.level().explode(this, this.getX(), this.getY(), this.getZ(), kind().power, false, Level.ExplosionInteraction.MOB);
		this.discard();
	}

	@Override
	protected void addAdditionalSaveData(ValueOutput output) {
		super.addAdditionalSaveData(output);
		output.putDouble("GuidedSpeed", guidedSpeed);
	}

	@Override
	protected void readAdditionalSaveData(ValueInput input) {
		super.readAdditionalSaveData(input);
		guidedSpeed = input.getDoubleOr("GuidedSpeed", 2.0);
	}
}
