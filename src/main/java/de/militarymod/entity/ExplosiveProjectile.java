package de.militarymod.entity;

import de.militarymod.Hits;
import de.militarymod.block.ModBlocks;
import de.militarymod.item.ModItems;
import de.militarymod.repair.Damage;
import de.militarymod.repair.Repairs;
import de.militarymod.team.Teams;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.projectile.throwableitemprojectile.ThrowableItemProjectile;
import net.minecraft.world.item.Item;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.gamerules.GameRules;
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
		/** The tank destroyer's armour-piercing shell: very fast and flat, hits hard and leaves hardly any crater. */
		AP_SHELL(1.4F, 55.0F, 0.002, 90),
		BOMB(5.0F, 30.0F, BOMB_GRAVITY, 600),
		BOFORS(2.2F, 14.0F, 0.005, 100),
		HOWITZER(5.5F, 40.0F, 0.012, 160),
		/** The heavy bomber's bombs: a huge crater, a sea of fire, and one that digs in first. */
		GIANT_BOMB(10.0F, 90.0F, BOMB_GRAVITY, 600),
		INCENDIARY_BOMB(3.0F, 20.0F, BOMB_GRAVITY, 600),
		BUNKER_BUSTER(7.0F, 60.0F, BOMB_GRAVITY, 600),
		/** Mortar shells: they fall on their target from high above, see {@link ArtilleryFire}. */
		MORTAR(3.4F, 20.0F, 0.012, 400),
		SMOKE_MORTAR(0.0F, 0.0F, 0.012, 400);

		/** Dropped from aircraft: falls with bomb ballistics and goes off on the water surface. */
		public boolean isBomb() {
			return this == BOMB || this == GIANT_BOMB || this == INCENDIARY_BOMB || this == BUNKER_BUSTER;
		}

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
	private Vec3 impactDirection = new Vec3(0, -1, 0);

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
		if (t == ModEntities.AP_SHELL) return Kind.AP_SHELL;
		if (t == ModEntities.AIRCRAFT_BOMB) return Kind.BOMB;
		if (t == ModEntities.BOFORS_SHELL) return Kind.BOFORS;
		if (t == ModEntities.HOWITZER_SHELL) return Kind.HOWITZER;
		if (t == ModEntities.GIANT_BOMB) return Kind.GIANT_BOMB;
		if (t == ModEntities.INCENDIARY_BOMB) return Kind.INCENDIARY_BOMB;
		if (t == ModEntities.BUNKER_BUSTER) return Kind.BUNKER_BUSTER;
		if (t == ModEntities.MORTAR_SHELL) return Kind.MORTAR;
		if (t == ModEntities.SMOKE_MORTAR_SHELL) return Kind.SMOKE_MORTAR;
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
			case AP_SHELL -> ModItems.AP_SHELL;
			case BOMB -> ModItems.AIRCRAFT_BOMB;
			case BOFORS -> ModItems.BOFORS_SHELL;
			case HOWITZER -> ModItems.HOWITZER_SHELL;
			case GIANT_BOMB -> ModItems.GIANT_BOMB;
			case INCENDIARY_BOMB -> ModItems.INCENDIARY_BOMB;
			case BUNKER_BUSTER -> ModItems.BUNKER_BUSTER;
			case MORTAR -> ModItems.MORTAR_SHELL;
			case SMOKE_MORTAR -> ModItems.SMOKE_MORTAR_SHELL;
		};
	}

	@Override
	protected double getDefaultGravity() {
		return kind().gravity;
	}

	@Override
	protected float getAirDrag() {
		return kind().isBomb() ? BOMB_DRAG : SHELL_DRAG;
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
			if (kind() != Kind.TANK_SHELL && kind() != Kind.AP_SHELL && !kind().isBomb() && kind() != Kind.BOFORS && kind() != Kind.HOWITZER
				&& kind() != Kind.MORTAR && kind() != Kind.SMOKE_MORTAR) {
				this.level().addParticle(ParticleTypes.FLAME, back.x, back.y, back.z, -v.x * 0.1, -v.y * 0.1, -v.z * 0.1);
			}
		} else if (this.tickCount > kind().maxLife) {
			detonate();
		} else if (kind().isBomb() && this.isInWater()) {
			// bombs go off on the water surface instead of sinking silently to the sea floor
			if (this.level() instanceof ServerLevel server) {
				server.sendParticles(ParticleTypes.SPLASH, this.getX(), this.getY() + 0.5, this.getZ(), 80, 2.0, 0.6, 2.0, 0.4);
				server.sendParticles(ParticleTypes.BUBBLE, this.getX(), this.getY(), this.getZ(), 60, 2.0, 1.0, 2.0, 0.2);
				server.sendParticles(ParticleTypes.CLOUD, this.getX(), this.getY() + 1.0, this.getZ(), 30, 1.5, 2.5, 1.5, 0.08);
			}
			detonate();
		}
	}

	/** A soldier gunner's shell flies past the soldiers of his own side: they cannot be hurt by it anyway. */
	@Override
	protected boolean canHitEntity(Entity entity) {
		if (entity instanceof SoldierEntity soldier) {
			// the tank fires its shell itself, the tank destroyer's is fired by the soldier at the gun
			Entity owner = this.getOwner();
			Entity gun = owner instanceof SoldierEntity gunner ? gunner.getVehicle() : owner;
			if (gun instanceof CrewCannon && Teams.isFriend(Teams.of(owner), soldier)) {
				return false;
			}
		}
		return super.canHitEntity(entity);
	}

	@Override
	protected void onHitEntity(EntityHitResult hit) {
		super.onHitEntity(hit);
		if (this.level() instanceof ServerLevel server && kind().directDamage > 0.0F) {
			Entity target = hit.getEntity();
			DamageSource source = this.damageSources().explosion(this, this.getOwner());
			Hits.clearPause(target);
			target.hurtServer(server, source, kind().directDamage);
		}
	}

	@Override
	protected void onHit(HitResult hit) {
		// remember the way it came in: bunker busters dig along it
		Vec3 v = this.getDeltaMovement();
		if (v.lengthSqr() > 1.0E-6) {
			impactDirection = v.normalize();
		}
		super.onHit(hit);
		if (!this.level().isClientSide()) {
			detonate(hit.getType() == HitResult.Type.BLOCK);
		}
	}

	private void detonate() {
		detonate(false);
	}

	private void detonate(boolean hitBlock) {
		if (this.isRemoved()) {
			return;
		}
		if (this.level() instanceof ServerLevel server) {
			if (kind() != Kind.SMOKE_MORTAR) {
				Alarm.noise(server, this.position(), 48.0);
			}
			switch (kind()) {
				case GIANT_BOMB -> BombEffects.giant(server, this);
				case INCENDIARY_BOMB -> BombEffects.incendiary(server, this);
				case BUNKER_BUSTER -> BombEffects.bunkerBuster(server, this, hitBlock, impactDirection);
				case SMOKE_MORTAR -> ArtilleryFire.smoke(server, this.position());
				default -> server.explode(this, this.getX(), this.getY(), this.getZ(), kind().power, false, Level.ExplosionInteraction.MOB);
			}
			if (kind().power > 0.0F) {
				wreckSentries(server, this.position());
			}
		}
		this.discard();
	}

	/** A shell that lands this close to a sentry gun takes it out, even when its sandbags shield it from the blast. */
	private static final double SENTRY_KILL_RADIUS = 2.0;

	private static void wreckSentries(ServerLevel level, Vec3 impact) {
		if (!level.getGameRules().get(GameRules.MOB_GRIEFING)) {
			return;
		}
		BlockPos center = BlockPos.containing(impact);
		for (BlockPos pos : BlockPos.betweenClosed(center.offset(-2, -2, -2), center.offset(2, 2, 2))) {
			if (level.getBlockState(pos).is(ModBlocks.SENTRY_TURRET) && Vec3.atCenterOf(pos).closerThan(impact, SENTRY_KILL_RADIUS)) {
				// battle damage like any explosion: what gets rebuilt does not also drop
				Damage.run(() -> level.destroyBlock(pos, !Repairs.willRebuild(level, pos)));
			}
		}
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
