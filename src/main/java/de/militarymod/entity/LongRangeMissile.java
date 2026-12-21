package de.militarymod.entity;

import de.militarymod.missile.MissileStrikes;
import de.militarymod.missile.MissileType;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.TicketType;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Mth;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import org.jspecify.annotations.Nullable;

/**
 * Long-range missile. Two phases:
 * ASCENT – lifts off the pad, climbs and leaves the area, then hands over to {@link MissileStrikes};
 * DESCENT – spawned above the target, dives and detonates on impact.
 * The flight in between is simulated, so no chunks along the route have to be loaded.
 * DIRECT – air-launched by the strike fighter: drops off the pylon, ignites and flies the whole way itself,
 * hugging the terrain, then dives onto the target; follows a marked vehicle or creature.
 */
public class LongRangeMissile extends Entity {
	public static final int ASCENT = 0;
	public static final int DESCENT = 1;
	public static final int DIRECT = 2;
	/** Cruise speed of an air-launched missile, blocks per tick. */
	public static final double DIRECT_SPEED = 3.0;
	private static final int DROP_TICKS = 8;
	private static final int DIRECT_LIFETIME = 900;

	private static final EntityDataAccessor<Integer> DATA_TYPE = SynchedEntityData.defineId(LongRangeMissile.class, EntityDataSerializers.INT);
	private static final EntityDataAccessor<Integer> DATA_PHASE = SynchedEntityData.defineId(LongRangeMissile.class, EntityDataSerializers.INT);

	private Vec3 target = Vec3.ZERO;
	private double launchY;
	// air-launched: followed entity and its motion
	private int targetEntityId = -1;
	private @Nullable Vec3 lastTargetPos;
	private Vec3 targetStep = Vec3.ZERO;
	// orbital rockets: team of the launching player (-1: none) and the satellite an anti-satellite rocket goes after
	private int team = -1;
	private int satellite = -1;
	/** Client: the missile was in water a tick ago (it has just come out of the sea). */
	private boolean wasWet;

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

	/** Air-launched cruise missile from the strike fighter, aimed at a point or at a marked entity. */
	public static LongRangeMissile airLaunch(ServerLevel level, Vec3 pos, Vec3 velocity, Vec3 target, int targetEntityId) {
		LongRangeMissile m = new LongRangeMissile(ModEntities.LONG_RANGE_MISSILE, level);
		m.setPos(pos);
		m.entityData.set(DATA_TYPE, MissileType.CRUISE.ordinal());
		m.entityData.set(DATA_PHASE, DIRECT);
		m.target = target;
		m.targetEntityId = targetEntityId;
		m.launchY = pos.y;
		m.setDeltaMovement(velocity);
		m.updateRotation();
		return m;
	}

	/** Whose rocket this is and, for an anti-satellite rocket, which satellite it is after. */
	public void setPayload(int team, int satellite) {
		this.team = team;
		this.satellite = satellite;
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
			} else if (phase() == DIRECT) {
				v = directVelocity(server, v);
				if (v == null) {
					detonate(server);
					return;
				}
				this.setDeltaMovement(v);
				this.needsSync = true;
				if (this.tickCount % 10 == 0) {
					// keep the route ahead ticking, so the missile flies on with no player around
					keepLoaded(server, this.position());
					keepLoaded(server, this.position().add(v.scale(25.0)));
				}
			}
			// collision along this tick's path
			Vec3 from = this.position();
			Vec3 to = from.add(v);
			if (phase() != ASCENT && v.lengthSqr() > 1.0E-6) {
				// the warhead sits at the nose, well ahead of the entity origin on big missiles
				to = to.add(v.normalize().scale(28.0 / 16.0 * 1.6 * missileType().renderScale));
			}
			if (!(phase() != DESCENT && this.tickCount < 6)) {
				// a missile that leaves a submarine climbs out of the water: only blocks stop it on the way up
				ClipContext.Fluid fluid = phase() == ASCENT ? ClipContext.Fluid.NONE : ClipContext.Fluid.ANY;
				BlockHitResult hit = this.level().clip(new ClipContext(from, to, ClipContext.Block.COLLIDER, fluid, this));
				if (hit.getType() != HitResult.Type.MISS) {
					this.setPos(hit.getLocation());
					detonate(server);
					return;
				}
			}
			boolean icbm = missileType().strategic();
			boolean orbital = missileType().orbital();
			if (phase() == ASCENT && (this.getY() > launchY + (orbital ? 260 : icbm ? 180 : 110) || this.getY() > server.getMaxY() + (orbital ? 96 : 32) || this.tickCount > (orbital ? 420 : icbm ? 320 : 160))) {
				if (missileType().satellite()) {
					de.militarymod.missile.SatelliteNetwork.reachOrbit(server, this.position(),
						missileType() == MissileType.WEAPON_SATELLITE ? de.militarymod.missile.Satellite.Kind.WEAPON : de.militarymod.missile.Satellite.Kind.RECON, team);
				} else if (missileType() == MissileType.ASAT) {
					de.militarymod.missile.SatelliteNetwork.asatStrike(server, this.position(), satellite, team);
				} else {
					MissileStrikes.inbound(server, missileType(), this.position(), target);
				}
				this.discard();
				return;
			}
			if (phase() == DESCENT && (this.tickCount > 300 || this.getY() < server.getMinY())
				|| phase() == DIRECT && (this.tickCount > DIRECT_LIFETIME || this.getY() < server.getMinY())) {
				detonate(server);
				return;
			}
		}

		this.setPos(this.position().add(v));
		this.updateRotation();

		if (this.level().isClientSide()) {
			if (!(phase() == DIRECT && this.tickCount <= DROP_TICKS)) {
				spawnTrail(v);
			}
		} else if (phase() == ASCENT && this.tickCount % 10 == 0) {
			boolean icbm = missileType().strategic();
			this.level().playSound(null, this.getX(), this.getY(), this.getZ(), SoundEvents.FIREWORK_ROCKET_LARGE_BLAST_FAR, SoundSource.HOSTILE, icbm ? 24.0F : 4.0F, icbm ? 0.3F : 0.5F);
			if (icbm && this.tickCount % 20 == 0) {
				this.level().playSound(null, this.getX(), this.getY(), this.getZ(), SoundEvents.GENERIC_EXPLODE.value(), SoundSource.HOSTILE, 16.0F, 0.3F);
			}
		}
	}

	/**
	 * Air-launched flight: falls clear of the jet, then cruises about 12 blocks above the terrain ahead and finally
	 * dives onto the (moving) target. Returns null when the proximity fuze fires next to a marked entity.
	 */
	private @Nullable Vec3 directVelocity(ServerLevel level, Vec3 v) {
		if (this.tickCount <= DROP_TICKS) {
			return v.scale(0.98).add(0, -0.05, 0);
		}
		if (this.tickCount == DROP_TICKS + 1) {
			level.playSound(null, this.getX(), this.getY(), this.getZ(), SoundEvents.FIREWORK_ROCKET_LARGE_BLAST, SoundSource.HOSTILE, 4.0F, 0.5F);
		}
		Vec3 pos = this.position();
		double speed = Math.min(DIRECT_SPEED, v.length() + 0.12);
		if (targetEntityId >= 0) {
			Entity e = level.getEntity(targetEntityId);
			if (e != null && e.isAlive()) {
				Vec3 tp = Guidance.center(e);
				if (lastTargetPos != null) {
					targetStep = targetStep.scale(0.5).add(tp.subtract(lastTargetPos).scale(0.5));
				}
				lastTargetPos = tp;
				target = tp;
				Vec3 dir = v.lengthSqr() > 1.0E-6 ? v.normalize() : new Vec3(0, -1, 0);
				double[] closest = Guidance.closestApproach(pos, dir.scale(speed), tp, targetStep);
				if (closest[0] < 2.0) {
					this.setPos(pos.add(dir.scale(speed * closest[1])));
					return null;
				}
			} else if (e == null || !e.isAlive()) {
				// gone or out of reach: fly on to the last known position
				targetEntityId = e == null ? targetEntityId : -1;
			}
		}
		Vec3 to = target.subtract(pos);
		double hd = to.horizontalDistance();
		Vec3 wanted;
		double maxTurn;
		if (hd > 30.0 + speed * 4.0) {
			// cruise: hug the terrain ahead
			Vec3 heading = hd > 1.0E-4 ? new Vec3(to.x / hd, 0, to.z / hd) : new Vec3(0, 0, 1);
			double ground = Double.NEGATIVE_INFINITY;
			for (double d : new double[] {0.0, 8.0, 16.0, 28.0, 44.0}) {
				Vec3 s = pos.add(heading.scale(d));
				BlockPos b = BlockPos.containing(s);
				if (level.isLoaded(b)) {
					ground = Math.max(ground, level.getHeight(Heightmap.Types.MOTION_BLOCKING, b.getX(), b.getZ()));
				}
			}
			double wantY = ground == Double.NEGATIVE_INFINITY ? pos.y : Math.max(ground + 12.0, target.y + 12.0);
			double slope = Mth.clamp((wantY - pos.y) / 20.0, -0.35, 0.7);
			wanted = new Vec3(heading.x, slope, heading.z).normalize();
			maxTurn = Math.toRadians(4.0);
		} else {
			// terminal dive, leading a moving target
			double t = Math.min(30.0, to.length() / speed);
			Vec3 aim = target.add(targetStep.scale(t));
			wanted = aim.subtract(pos).normalize();
			maxTurn = Math.toRadians(9.0);
		}
		Vec3 dir = v.lengthSqr() > 1.0E-6 ? v.normalize() : wanted;
		return Guidance.turn(dir, wanted, maxTurn).scale(speed);
	}

	private static void keepLoaded(ServerLevel level, Vec3 pos) {
		level.getChunkSource().addTicketWithRadius(TicketType.PORTAL, ChunkPos.containing(BlockPos.containing(pos)), 3);
	}

	/** Accelerates upwards, then pitches over gently towards the target. */
	private Vec3 ascentVelocity(Vec3 v) {
		boolean icbm = missileType().strategic();
		double vy = Math.min(v.y + (icbm ? 0.022 : 0.06), icbm ? 2.6 : 2.2);
		int tiltStart = icbm ? 90 : 25;
		Vec3 horiz = Vec3.ZERO;
		if (this.tickCount > tiltStart && !missileType().orbital()) {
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
		// launched from a submarine: a stream of bubbles under water, a burst of spray where it breaks through
		boolean wet = this.isInWater();
		if (wet) {
			for (int i = 0; i < 5; i++) {
				level.addParticle(ParticleTypes.BUBBLE, this.getX() + rnd(0.5), this.getY() - i * 0.7 + rnd(0.3), this.getZ() + rnd(0.5), rnd(0.1), 0.1, rnd(0.1));
			}
			level.addParticle(ParticleTypes.BUBBLE_COLUMN_UP, this.getX(), this.getY(), this.getZ(), 0, 0.2, 0);
		} else if (wasWet) {
			for (int i = 0; i < 40; i++) {
				level.addParticle(ParticleTypes.SPLASH, this.getX() + rnd(1.5), this.getY() + rnd(0.5), this.getZ() + rnd(1.5), rnd(0.5), 0.4 + this.random.nextDouble() * 0.6, rnd(0.5));
			}
			for (int i = 0; i < 12; i++) {
				level.addParticle(ParticleTypes.CLOUD, this.getX() + rnd(1.0), this.getY(), this.getZ() + rnd(1.0), rnd(0.3), 0.2, rnd(0.3));
			}
		}
		wasWet = wet;
		if (wet) {
			return;
		}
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
		this.targetEntityId = input.getIntOr("TargetEntity", -1);
		this.team = input.getIntOr("Team", -1);
		this.satellite = input.getIntOr("Satellite", -1);
	}

	@Override
	protected void addAdditionalSaveData(ValueOutput output) {
		output.putInt("MissileType", missileType().ordinal());
		output.putInt("Phase", phase());
		output.putDouble("TargetX", target.x);
		output.putDouble("TargetY", target.y);
		output.putDouble("TargetZ", target.z);
		output.putDouble("LaunchY", launchY);
		output.putInt("TargetEntity", targetEntityId);
		output.putInt("Team", team);
		output.putInt("Satellite", satellite);
	}
}
