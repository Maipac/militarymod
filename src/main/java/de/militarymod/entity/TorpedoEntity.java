package de.militarymod.entity;

import de.militarymod.Hits;
import de.militarymod.team.Team;
import de.militarymod.team.Teams;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.FluidTags;
import net.minecraft.util.Mth;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.vehicle.boat.Boat;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import org.jspecify.annotations.Nullable;

/**
 * A torpedo. It runs under water at the depth it was launched at, fast and straight, and homes in on the first foreign ship or
 * submarine that comes into the cone in front of it (or on the target it was fired at). It explodes on the hull it touches,
 * with a direct hit that no water takes the force out of, and fizzles out when it leaves the water or runs out of fuel.
 * Ships hear it coming (see {@link Sonar}).
 */
public class TorpedoEntity extends Entity implements Owned {
	/** Blocks per tick at full speed (it accelerates for a moment after the launch). */
	public static final double SPEED = 1.0;
	/** Direct damage of a hit; armour takes its share. */
	public static final float DAMAGE = 120.0F;
	public static final float BLAST = 3.0F;
	/** Ticks of fuel: about 700 blocks of run. */
	private static final int FUEL = 700;
	/** The fuse is safe for this long, so the launcher is not hit. */
	private static final int ARM_TICKS = 16;
	private static final float TURN_YAW = 4.0F;
	private static final float TURN_PITCH = 3.0F;
	private static final double SEEK_RANGE = 110.0;
	private static final double SEEK_CONE = Math.cos(Math.toRadians(38.0));

	private @Nullable UUID owner;
	private int launcherId = -1;
	private @Nullable UUID targetId;
	/** Where it runs to when it has no target entity (null: straight on at its depth). */
	private @Nullable Vec3 aim;
	private double runDepth;
	private int age;

	public TorpedoEntity(EntityType<? extends TorpedoEntity> type, Level level) {
		super(type, level);
		this.noPhysics = true;
		this.setNoGravity(true);
	}

	/**
	 * Puts a torpedo into the water at {@code at}, pointing at {@code yaw}. {@code target} is the entity it is fired at (may be null),
	 * {@code aim} a point to run to (may be null, then it runs straight and hunts on its own).
	 */
	public static @Nullable TorpedoEntity launch(ServerLevel level, Vec3 at, float yaw, float pitch, @Nullable UUID owner, @Nullable Entity launcher,
		@Nullable Entity target, @Nullable Vec3 aim) {
		TorpedoEntity torpedo = de.militarymod.entity.ModEntities.TORPEDO.create(level, net.minecraft.world.entity.EntitySpawnReason.TRIGGERED);
		if (torpedo == null) {
			return null;
		}
		torpedo.snapTo(at.x, at.y, at.z, yaw, pitch);
		torpedo.owner = owner;
		torpedo.launcherId = launcher == null ? -1 : launcher.getRootVehicle().getId();
		torpedo.targetId = target == null ? null : ShipPart.resolve(target).getUUID();
		torpedo.aim = aim;
		torpedo.runDepth = at.y;
		level.addFreshEntity(torpedo);
		level.playSound(null, at.x, at.y, at.z, SoundEvents.PISTON_EXTEND, SoundSource.NEUTRAL, 2.0F, 0.5F);
		level.playSound(null, at.x, at.y, at.z, SoundEvents.PLAYER_SPLASH_HIGH_SPEED, SoundSource.NEUTRAL, 2.0F, 0.7F);
		level.sendParticles(ParticleTypes.BUBBLE, at.x, at.y, at.z, 30, 0.4, 0.3, 0.4, 0.3);
		level.sendParticles(ParticleTypes.SPLASH, at.x, at.y + 0.6, at.z, 30, 0.5, 0.2, 0.5, 0.3);
		return torpedo;
	}

	@Override
	protected void defineSynchedData(SynchedEntityData.Builder builder) {}

	@Override
	public @Nullable UUID owner() {
		return owner;
	}

	@Override
	public @Nullable Team team() {
		return owner != null && this.level().getServer() != null ? Teams.ofPlayer(this.level().getServer(), owner) : null;
	}

	@Override
	public void tick() {
		super.tick();
		if (!(this.level() instanceof ServerLevel level)) {
			Vec3 back = this.position().subtract(Vec3.directionFromRotation(this.getXRot(), this.getYRot()).scale(0.9));
			this.level().addParticle(ParticleTypes.BUBBLE, back.x, back.y, back.z, 0.0, 0.02, 0.0);
			this.level().addParticle(ParticleTypes.BUBBLE, back.x, back.y, back.z, 0.0, 0.02, 0.0);
			return;
		}
		age++;
		if (age > FUEL) {
			fizzle(level);
			return;
		}
		Vec3 pos = this.position();
		Vec3 dir = Vec3.directionFromRotation(this.getXRot(), this.getYRot());

		Entity target = target(level);
		if (target == null && age % 4 == 0 && age > 8) {
			target = acquire(level, pos, dir);
			if (target != null) {
				targetId = target.getUUID();
			}
		}
		float wantYaw = this.getYRot();
		float wantPitch;
		Vec3 aimPoint = target != null ? centerOf(target) : aim;
		if (aimPoint != null) {
			Vec3 d = aimPoint.subtract(pos);
			double flat = Math.sqrt(d.x * d.x + d.z * d.z);
			if (flat > 2.0) {
				wantYaw = (float) Math.toDegrees(Math.atan2(-d.x, d.z));
			}
			wantPitch = target != null || aim != null ? (float) Math.toDegrees(-Math.atan2(d.y, Math.max(flat, 0.5))) : 0.0F;
			if (target == null && flat < 3.0) {
				// reached the aim point and nothing there: carry on straight
				aim = null;
			}
		} else {
			wantPitch = (float) Mth.clamp((pos.y - runDepth) * 10.0, -20.0, 20.0);
		}
		float yaw = this.getYRot() + Mth.clamp(Mth.wrapDegrees(wantYaw - this.getYRot()), -TURN_YAW, TURN_YAW);
		float pitch = this.getXRot() + Mth.clamp(wantPitch - this.getXRot(), -TURN_PITCH, TURN_PITCH);
		pitch = Mth.clamp(pitch, -40.0F, 40.0F);
		double speed = SPEED * Math.min(1.0, 0.45 + age * 0.04);
		Vec3 step = Vec3.directionFromRotation(pitch, yaw).scale(speed);
		Vec3 next = pos.add(step);

		// ground, rocks and walls
		BlockHitResult block = level.clip(new ClipContext(pos, next, ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, this));
		if (block.getType() == HitResult.Type.BLOCK) {
			if (age >= ARM_TICKS) {
				detonate(level, block.getLocation(), null);
			} else {
				fizzle(level);
			}
			return;
		}
		if (!level.getFluidState(BlockPos.containing(next)).is(FluidTags.WATER)) {
			// a torpedo that breaks the surface or runs aground is a dud
			fizzle(level);
			return;
		}
		// ships, boats and swimmers on the way
		if (age >= 3) {
			AABB sweep = this.getBoundingBox().expandTowards(step).inflate(0.6);
			for (Entity e : level.getEntities(this, sweep, this::hittable)) {
				detonate(level, e.getBoundingBox().clip(pos, next).orElse(next), e);
				return;
			}
		}
		this.setYRot(yaw);
		this.setXRot(pitch);
		this.setPos(next);
		this.setDeltaMovement(step);
		if (age % 5 == 0) {
			level.sendParticles(ParticleTypes.BUBBLE, pos.x, pos.y, pos.z, 2, 0.1, 0.1, 0.1, 0.01);
		}
	}

	private @Nullable Entity target(ServerLevel level) {
		if (targetId == null) {
			return null;
		}
		Entity e = level.getEntity(targetId);
		if (e == null || !e.isAlive()) {
			targetId = null;
			return null;
		}
		return e;
	}

	/** The point to aim at on a hull: below the waterline for a ship, the middle of a submarine. */
	private static Vec3 centerOf(Entity hull) {
		if (hull instanceof SubmarineEntity) {
			return hull.getBoundingBox().getCenter();
		}
		return new Vec3(hull.getX(), hull.getY() + 0.9, hull.getZ());
	}

	private boolean friendlyTo(Entity e) {
		return Sonar.friendlyTo(owner, team(), e);
	}

	private boolean hittable(Entity e) {
		if (!e.isAlive() || e == this || e instanceof TorpedoEntity || e.isSpectator()) {
			return false;
		}
		if (!(e instanceof ShipPart || e instanceof LivingEntity || e instanceof Boat || e instanceof SeaMineEntity
			|| e instanceof SubmarineEntity)) {
			return false;
		}
		if (e instanceof Player p && p.isCreative()) {
			return false;
		}
		if (age < 40 && launcherId >= 0 && (e.getRootVehicle().getId() == launcherId || ShipPart.resolve(e).getId() == launcherId)) {
			return false;
		}
		return !friendlyTo(e);
	}

	/** The first foreign hull in the cone ahead, nearest first. */
	private @Nullable Entity acquire(ServerLevel level, Vec3 pos, Vec3 dir) {
		Entity best = null;
		double bestScore = Double.MAX_VALUE;
		for (Entity e : level.getEntities(this, new AABB(pos, pos).inflate(SEEK_RANGE), x -> x.isAlive()
			&& (x instanceof ShipEntity || x instanceof SubmarineEntity || x instanceof AswBoatEntity))) {
			if (friendlyTo(e)) {
				continue;
			}
			Vec3 d = centerOf(e).subtract(pos);
			double dist = d.length();
			if (dist < 3.0 || dist > SEEK_RANGE) {
				continue;
			}
			double cos = d.scale(1.0 / dist).dot(dir);
			if (cos < SEEK_CONE) {
				continue;
			}
			double score = dist * (2.0 - cos);
			if (score < bestScore) {
				bestScore = score;
				best = e;
			}
		}
		return best;
	}

	private void detonate(ServerLevel level, Vec3 at, @Nullable Entity victim) {
		Entity ownerEntity = owner == null ? null : level.getEntity(owner);
		DamageSource source = level.damageSources().explosion(this, ownerEntity);
		if (victim != null) {
			Hits.clearPause(victim);
			victim.hurtServer(level, source, DAMAGE);
		}
		level.explode(this, at.x, at.y, at.z, BLAST, false, Level.ExplosionInteraction.NONE);
		level.sendParticles(ParticleTypes.BUBBLE_COLUMN_UP, at.x, at.y, at.z, 80, 1.0, 1.0, 1.0, 0.3);
		level.sendParticles(ParticleTypes.SPLASH, at.x, at.y + 1.0, at.z, 120, 1.5, 0.5, 1.5, 0.6);
		level.sendParticles(ParticleTypes.CLOUD, at.x, at.y + 1.5, at.z, 20, 1.0, 1.0, 1.0, 0.1);
		level.playSound(null, at.x, at.y, at.z, SoundEvents.GENERIC_EXPLODE.value(), SoundSource.NEUTRAL, 4.0F, 0.6F);
		this.discard();
	}

	private void fizzle(ServerLevel level) {
		Vec3 p = this.position();
		level.sendParticles(ParticleTypes.BUBBLE, p.x, p.y, p.z, 20, 0.3, 0.3, 0.3, 0.1);
		level.playSound(null, p.x, p.y, p.z, SoundEvents.FIRE_EXTINGUISH, SoundSource.NEUTRAL, 1.0F, 0.8F);
		this.discard();
	}

	@Override
	public boolean shouldRenderAtSqrDistance(double distance) {
		return distance < 200 * 200;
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
	public boolean isPushedByFluid() {
		return false;
	}

	@Override
	protected void readAdditionalSaveData(ValueInput input) {}

	@Override
	protected void addAdditionalSaveData(ValueOutput output) {}
}
