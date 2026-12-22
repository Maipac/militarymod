package de.militarymod.entity;

import de.militarymod.Hits;
import de.militarymod.ModDamageTypes;
import de.militarymod.item.AmmoHelper;
import de.militarymod.item.ModItems;
import de.militarymod.item.TargetMemoryItem;
import de.militarymod.team.Team;
import de.militarymod.team.Teams;
import java.util.List;
import java.util.Optional;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Mth;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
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
 * Close air support aircraft in the spirit of the A-10 Warthog ("the Hog"): slow, tough and built around a huge rotary
 * cannon. It turns tightly at low speed, shrugs off small arms, and carries three kinds of stores that V cycles through:
 * rockets, bombs and four Maverick missiles. The cannon needs a moment to spin up (hold the left click), then it fires
 * bursts of armour-piercing shells ({@link ModDamageTypes#CANNON}) that tear through tanks and trucks.
 *
 * <p>The Maverick locks onto whatever the pilot flies towards (a narrow cone around the nose); with nothing in the
 * cone it goes for the target on the target memory the pilot carries, and without one it flies straight.
 * It is slow and light enough for the carrier: it takes off from the catapult and lands in the arresting gear, and the
 * hangar keeps its rockets, bombs and missiles.
 */
public class WarthogEntity extends FighterJetEntity {
	public static final int WEAPON_MAVERICK = 2;
	public static final int ROCKET_CAPACITY = 14;
	public static final int BOMB_CAPACITY = 8;
	public static final int MAVERICK_CAPACITY = 4;
	/** Ticks the cannon needs to spin up before the first burst (and to spin down again). */
	public static final int SPIN_UP = 8;
	/** Point the renderer pitches and rolls the model around (+Z = forward). */
	public static final Vec3 WARTHOG_PIVOT = new Vec3(0.0, 1.4, 0.0);
	/** How far in front of the pivot the nose gun's muzzle is. */
	private static final double MUZZLE_DISTANCE = 6.0;
	/** Pilot's eye just above the bubble canopy at level flight. */
	private static final Vec3 PILOT_EYE = new Vec3(0.0, 2.62, 2.2);

	private static final int BURST_SHOTS = 6;
	private static final int BURST_INTERVAL = 2;
	private static final float SHELL_DAMAGE = 3.0F;
	private static final double CANNON_RANGE = 200.0;
	private static final double SHELL_SPREAD = Math.toRadians(0.45);
	private static final double MAVERICK_RANGE = 240.0;
	private static final double MAVERICK_MIN_RANGE = 24.0;
	/** Cone around the nose in which a Maverick finds its target, in degrees. */
	private static final double MAVERICK_CONE = 5.0;
	/** How far away a target from the target memory may be and still be fired at. */
	private static final double MEMORY_RANGE = 380.0;
	/** A creature or vehicle this close to the stored point counts as the target. */
	private static final double MEMORY_RADIUS = 10.0;

	private static final EntityDataAccessor<Integer> DATA_MAVERICKS = SynchedEntityData.defineId(WarthogEntity.class, EntityDataSerializers.INT);
	/** 0 (cannon at rest) to {@link #SPIN_UP} (ready to fire); the barrels turn on the client by this much. */
	private static final EntityDataAccessor<Integer> DATA_SPIN = SynchedEntityData.defineId(WarthogEntity.class, EntityDataSerializers.INT);

	/** Client: angle of the barrel cluster. */
	public float gunAngle;
	public float gunAngleO;

	private int gunCooldown;
	private int maverickCooldown;
	/** Ticks since the pilot last pulled the trigger. */
	private int sinceTrigger = 100;
	private boolean leftWing;

	public WarthogEntity(EntityType<? extends WarthogEntity> type, Level level) {
		super(type, level);
	}

	public static AttributeSupplier.Builder createAttributes() {
		return FighterJetEntity.createAttributes()
			.add(Attributes.MAX_HEALTH, 160.0)
			.add(Attributes.ARMOR, 10.0)
			.add(Attributes.CAMERA_DISTANCE, 16.0);
	}

	@Override
	protected void defineSynchedData(SynchedEntityData.Builder builder) {
		super.defineSynchedData(builder);
		builder.define(DATA_MAVERICKS, 0);
		builder.define(DATA_SPIN, 0);
	}

	public int missiles() {
		return this.entityData.get(DATA_MAVERICKS);
	}

	public int spin() {
		return this.entityData.get(DATA_SPIN);
	}

	// ------------------------------------------------------------------ flight characteristics

	@Override
	protected double maxSpeed() {
		return 1.45;
	}

	@Override
	protected double takeoffSpeed() {
		return 0.55;
	}

	@Override
	public double stallSpeed() {
		return 0.34;
	}

	/** Turns tighter than the fighter at low speed: that is what a ground attacker needs. */
	@Override
	protected float agility() {
		return 1.2F;
	}

	@Override
	protected float maxPitch() {
		return 62.0F;
	}

	@Override
	protected boolean leavesContrails() {
		return false;
	}

	@Override
	protected Vec3 pilotEye() {
		return PILOT_EYE;
	}

	@Override
	protected Vec3 modelPivot() {
		return WARTHOG_PIVOT;
	}

	/** The titanium bathtub around the pilot: small arms hardly scratch it. */
	@Override
	protected float bulletFactor() {
		return 0.12F;
	}

	@Override
	public float engineLoudness() {
		return 0.95F;
	}

	// ------------------------------------------------------------------ stores

	@Override
	public int maxRockets() {
		return ROCKET_CAPACITY;
	}

	@Override
	public int maxBombs() {
		return BOMB_CAPACITY;
	}

	@Override
	public int selectedStores() {
		return weapon() == WEAPON_MAVERICK ? missiles() : super.selectedStores();
	}

	@Override
	protected int nextWeapon(int current) {
		return (current + 1) % 3;
	}

	@Override
	public Loadout loadout() {
		return new Loadout(rockets(), bombs(), missiles(), weapon());
	}

	@Override
	public void setLoadout(Loadout loadout) {
		super.setLoadout(loadout);
		this.entityData.set(DATA_MAVERICKS, Mth.clamp(loadout.missiles(), 0, MAVERICK_CAPACITY));
		setWeapon(Mth.clamp(loadout.weapon(), 0, 2));
	}

	@Override
	protected boolean loadStores(Player player, ItemStack held) {
		boolean handled;
		if (held.is(ModItems.GUIDED_MISSILE)) {
			handled = true;
			if (!this.level().isClientSide()) {
				int taken = Math.min(held.getCount(), MAVERICK_CAPACITY - missiles());
				if (taken > 0) {
					this.entityData.set(DATA_MAVERICKS, missiles() + taken);
					if (!player.getAbilities().instabuild) {
						held.shrink(taken);
					}
					this.playSound(SoundEvents.IRON_DOOR_CLOSE, 1.0F, 1.1F);
				}
			}
		} else {
			handled = super.loadStores(player, held);
		}
		if (handled && !this.level().isClientSide()) {
			player.sendOverlayMessage(Component.translatable("message.militarymod.warthog_stores", rockets(), ROCKET_CAPACITY, bombs(), BOMB_CAPACITY,
				missiles(), MAVERICK_CAPACITY).withStyle(ChatFormatting.GREEN));
		}
		return handled;
	}

	@Override
	protected void packUp(Player player, ServerLevel level) {
		give(player, level, new ItemStack(ModItems.WARTHOG));
		give(player, level, new ItemStack(ModItems.ROCKET, rockets()));
		give(player, level, new ItemStack(ModItems.AIRCRAFT_BOMB, bombs()));
		give(player, level, new ItemStack(ModItems.GUIDED_MISSILE, missiles()));
	}

	// ------------------------------------------------------------------ the rotary cannon

	private Vec3 muzzle() {
		return this.position().add(0.0, WARTHOG_PIVOT.y, 0.0).add(this.getLookAngle().scale(MUZZLE_DISTANCE));
	}

	/**
	 * Called every tick the pilot holds the left click. The barrels spin up first ({@link #SPIN_UP} ticks), then a burst
	 * of {@link #BURST_SHOTS} shells leaves every {@link #BURST_INTERVAL} ticks for one round of .50 BMG ammunition.
	 */
	@Override
	protected void fireCannon(ServerLevel level, Player pilot) {
		sinceTrigger = 0;
		if (spin() < SPIN_UP) {
			if (spin() == 0) {
				level.playSound(null, this.getX(), this.getY(), this.getZ(), SoundEvents.PISTON_EXTEND, SoundSource.PLAYERS, 1.4F, 1.9F);
			}
			this.entityData.set(DATA_SPIN, spin() + 1);
			return;
		}
		if (gunCooldown > 0) {
			return;
		}
		gunCooldown = BURST_INTERVAL;
		if (!pilot.getAbilities().instabuild && AmmoHelper.take(pilot, ModItems.BULLET_50BMG, 1) < 1) {
			pilot.sendOverlayMessage(Component.translatable("message.militarymod.no_ammo", ModItems.BULLET_50BMG.getDefaultInstance().getHoverName()).withStyle(ChatFormatting.RED));
			gunCooldown = 10;
			return;
		}
		Vec3 from = muzzle();
		Vec3 look = this.getLookAngle();
		Vec3 far = from.add(look.scale(CANNON_RANGE));
		// one look at what is in the way for the whole burst; every shell then only tests its own line against it
		List<Entity> inWay = level.getEntities(this, new AABB(from, far).inflate(3.0), e -> e.getRootVehicle() != this && e.isPickable() && !e.isSpectator());
		Vec3 firstEnd = far;
		Vec3 firstDir = look;
		for (int i = 0; i < BURST_SHOTS; i++) {
			Vec3 dir = look.add(this.random.nextGaussian() * SHELL_SPREAD, this.random.nextGaussian() * SHELL_SPREAD, this.random.nextGaussian() * SHELL_SPREAD).normalize();
			Vec3 to = from.add(dir.scale(CANNON_RANGE));
			BlockHitResult blockHit = level.clip(new ClipContext(from, to, ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, this));
			if (blockHit.getType() != HitResult.Type.MISS) {
				to = blockHit.getLocation();
			}
			Entity target = null;
			Vec3 end = to;
			double nearest = from.distanceToSqr(to);
			for (Entity e : inWay) {
				Optional<Vec3> hit = e.getBoundingBox().inflate(0.3).clip(from, to);
				if (hit.isPresent() && from.distanceToSqr(hit.get()) < nearest) {
					nearest = from.distanceToSqr(hit.get());
					target = e;
					end = hit.get();
				}
			}
			if (target != null) {
				Hits.clearPause(target);
				target.hurtServer(level, ModDamageTypes.cannon(level, pilot), SHELL_DAMAGE);
			}
			if (i < 2 && (target != null || blockHit.getType() == HitResult.Type.BLOCK)) {
				level.sendParticles(ParticleTypes.EXPLOSION, end.x, end.y, end.z, 1, 0.3, 0.3, 0.3, 0);
				level.sendParticles(ParticleTypes.SMOKE, end.x, end.y, end.z, 3, 0.4, 0.3, 0.4, 0.02);
			}
			if (i == 0) {
				firstEnd = end;
				firstDir = dir;
			}
		}
		// one tracer line and the muzzle flash per burst
		double len = firstEnd.distanceTo(from);
		for (double d = 3.0; d < len; d += 5.0) {
			Vec3 p = from.add(firstDir.scale(d));
			level.sendParticles(ParticleTypes.ELECTRIC_SPARK, true, false, p.x, p.y, p.z, 1, 0, 0, 0, 0);
		}
		level.sendParticles(ParticleTypes.FLAME, from.x, from.y, from.z, 3, 0.12, 0.12, 0.12, 0.02);
		level.sendParticles(ParticleTypes.SMOKE, from.x, from.y, from.z, 2, 0.15, 0.15, 0.15, 0.02);
		// the tearing buzz of the gun: a low blast and a high crack in every burst
		level.playSound(null, from.x, from.y, from.z, SoundEvents.FIREWORK_ROCKET_BLAST, SoundSource.PLAYERS, 1.8F, 0.55F);
		level.playSound(null, from.x, from.y, from.z, SoundEvents.GENERIC_EXPLODE, SoundSource.PLAYERS, 0.8F, 1.9F);
	}

	// ------------------------------------------------------------------ Maverick missiles

	@Override
	protected void fireSecondary(ServerLevel level, Player pilot) {
		if (weapon() != WEAPON_MAVERICK) {
			super.fireSecondary(level, pilot);
			return;
		}
		if (maverickCooldown > 0 || !(pilot instanceof ServerPlayer shooter)) {
			return;
		}
		maverickCooldown = 16;
		if (missiles() <= 0 && !pilot.getAbilities().instabuild) {
			pilot.sendOverlayMessage(Component.translatable("message.militarymod.warthog_maverick_empty").withStyle(ChatFormatting.RED));
			maverickCooldown = 12;
			return;
		}
		leftWing = !leftWing;
		Vec3 side = new Vec3(leftWing ? 2.4 : -2.4, 0.5, 0.9).yRot(-this.getYRot() * Mth.DEG_TO_RAD);
		Vec3 pos = this.position().add(side);
		Vec3 dir = this.getLookAngle();
		Entity lock = findLock(level, shooter, pos, dir);
		Vec3 aim = dir;
		BlockPos memory = TargetMemoryItem.target(shooter);
		boolean fromMemory = false;
		if (lock == null && memory != null) {
			Vec3 point = Vec3.atCenterOf(memory);
			if (point.distanceTo(pos) <= MEMORY_RANGE && point.distanceTo(pos) >= MAVERICK_MIN_RANGE) {
				fromMemory = true;
				lock = nearestTo(level, shooter, point);
				if (lock == null) {
					aim = point.subtract(pos).normalize();
				}
			}
		}
		if (!pilot.getAbilities().instabuild) {
			this.entityData.set(DATA_MAVERICKS, missiles() - 1);
		}
		ExplosiveProjectile missile = ExplosiveProjectile.create(ModEntities.GUIDED_MISSILE, level, ExplosiveProjectile.Kind.GUIDED_MISSILE, pilot, pos);
		Vec3 launch = lock != null ? Guidance.center(lock).subtract(pos).normalize() : aim;
		missile.setDeltaMovement(launch.scale(2.0).add(serverVelocity().scale(0.6)));
		if (lock != null) {
			missile.setTarget(lock, 2.5);
		}
		level.addFreshEntity(missile);
		level.playSound(null, pos.x, pos.y, pos.z, SoundEvents.FIREWORK_ROCKET_LAUNCH, SoundSource.PLAYERS, 2.5F, 0.5F);
		level.playSound(null, pos.x, pos.y, pos.z, SoundEvents.GENERIC_EXPLODE, SoundSource.PLAYERS, 0.6F, 1.5F);
		level.sendParticles(ParticleTypes.LARGE_SMOKE, pos.x, pos.y, pos.z, 8, 0.25, 0.25, 0.25, 0.03);
		Component message;
		if (lock != null) {
			message = Component.translatable(fromMemory ? "message.militarymod.warthog_maverick_memory" : "message.militarymod.warthog_maverick_locked",
				lock.getDisplayName(), missiles()).withStyle(ChatFormatting.RED);
		} else if (fromMemory) {
			message = Component.translatable("message.militarymod.warthog_maverick_point", missiles()).withStyle(ChatFormatting.RED);
		} else {
			message = Component.translatable("message.militarymod.warthog_maverick_free", missiles()).withStyle(ChatFormatting.YELLOW);
		}
		pilot.sendOverlayMessage(message);
	}

	/** True for what a Maverick may go for: living, alive, not on board and not on the pilot's own team. */
	private boolean hostileEnough(ServerPlayer shooter, Entity e) {
		if (!(e instanceof LivingEntity) || !e.isAlive() || e.isSpectator() || e.getRootVehicle() == this || e == shooter) {
			return false;
		}
		Team team = Teams.of(shooter);
		return !Teams.isFriend(team, e);
	}

	/** The creature or vehicle closest to the line of fire inside a narrow cone, in sight. */
	private @Nullable Entity findLock(ServerLevel level, ServerPlayer shooter, Vec3 from, Vec3 dir) {
		AABB box = new AABB(from, from.add(dir.scale(MAVERICK_RANGE))).inflate(MAVERICK_RANGE * Math.tan(Math.toRadians(MAVERICK_CONE)) + 4.0);
		Entity best = null;
		double bestCos = Math.cos(Math.toRadians(MAVERICK_CONE));
		List<Entity> candidates = level.getEntities(this, box, e -> hostileEnough(shooter, e));
		for (Entity e : candidates) {
			Vec3 to = Guidance.center(e).subtract(from);
			double dist = to.length();
			if (dist > MAVERICK_RANGE || dist < MAVERICK_MIN_RANGE) {
				continue;
			}
			double cos = to.normalize().dot(dir);
			if (cos > bestCos && shooter.hasLineOfSight(e)) {
				bestCos = cos;
				best = e;
			}
		}
		return best;
	}

	/** The creature or vehicle nearest to a point stored on the target memory, if there is one close to it. */
	private @Nullable Entity nearestTo(ServerLevel level, ServerPlayer shooter, Vec3 point) {
		Entity best = null;
		double bestDist = MEMORY_RADIUS * MEMORY_RADIUS;
		for (Entity e : level.getEntities(this, new AABB(point, point).inflate(MEMORY_RADIUS), x -> hostileEnough(shooter, x))) {
			double d = Guidance.center(e).distanceToSqr(point);
			if (d < bestDist) {
				bestDist = d;
				best = e;
			}
		}
		return best;
	}

	// ------------------------------------------------------------------ ticking, damage

	@Override
	public void tick() {
		super.tick();
		if (this.level() instanceof ServerLevel) {
			if (gunCooldown > 0) {
				gunCooldown--;
			}
			if (maverickCooldown > 0) {
				maverickCooldown--;
			}
			if (sinceTrigger < 100) {
				sinceTrigger++;
			}
			if (sinceTrigger > 3 && spin() > 0) {
				this.entityData.set(DATA_SPIN, spin() - 1);
			}
		} else {
			gunAngleO = gunAngle;
			gunAngle += spin() * 9.0F;
		}
	}

	/** The stores on the pylons go off with the aircraft. */
	private float cargoBlast() {
		return Math.min(6.0F, bombs() * 0.5F + rockets() * 0.15F + missiles() * 0.4F);
	}

	@Override
	public void crash(ServerLevel level) {
		if (this.isRemoved()) {
			return;
		}
		float extra = cargoBlast();
		Vec3 p = this.position();
		super.crash(level);
		if (extra > 0.0F) {
			level.explode(null, p.x, p.y + 1.0, p.z, extra, false, Level.ExplosionInteraction.TNT);
		}
	}

	@Override
	public void die(DamageSource source) {
		float extra = cargoBlast();
		super.die(source);
		if (extra > 0.0F && this.level() instanceof ServerLevel level) {
			level.explode(null, this.getX(), this.getY() + 1.0, this.getZ(), extra, false, Level.ExplosionInteraction.NONE);
		}
	}

	@Override
	protected void addAdditionalSaveData(ValueOutput output) {
		super.addAdditionalSaveData(output);
		output.putInt("Mavericks", missiles());
	}

	@Override
	protected void readAdditionalSaveData(ValueInput input) {
		super.readAdditionalSaveData(input);
		this.entityData.set(DATA_MAVERICKS, Mth.clamp(input.getIntOr("Mavericks", 0), 0, MAVERICK_CAPACITY));
	}
}
