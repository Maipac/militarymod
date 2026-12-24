package de.militarymod.entity;

import de.militarymod.item.AmmoHelper;
import de.militarymod.item.ModItems;
import de.militarymod.team.Team;
import de.militarymod.team.Teams;
import java.util.Comparator;
import net.minecraft.ChatFormatting;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Mth;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityDimensions;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import org.jspecify.annotations.Nullable;

/** Drivable main battle tank. W/S drive, A/D turn the hull, the turret follows the driver's view. */
public class TankEntity extends Mob implements Crewed {
	public static final int FIRE_COOLDOWN = 60;
	private static final net.minecraft.network.syncher.EntityDataAccessor<Integer> DATA_COOLDOWN =
		net.minecraft.network.syncher.SynchedEntityData.defineId(TankEntity.class, net.minecraft.network.syncher.EntityDataSerializers.INT);
	/** Tanks of world-generated bases fight for a team while nobody sits in them: range, reload and shell speed. */
	public static final double GARRISON_RANGE = 56.0;
	private static final double GARRISON_MIN_RANGE = 10.0;
	/** A soldier gunner also takes closer shots: just outside the blast of his own shell. */
	private static final double CREW_MIN_RANGE = 7.0;
	/** Ticks without a shot at the foe the crew fights, after which the driver moves to get one. */
	private static final int BLIND_AFTER = 30;
	private static final int GARRISON_RELOAD = 100;
	private static final double SHELL_SPEED = 4.0;
	private static final EntityDataAccessor<Boolean> DATA_AI = SynchedEntityData.defineId(TankEntity.class, EntityDataSerializers.BOOLEAN);
	private static final EntityDataAccessor<Float> DATA_AI_YAW = SynchedEntityData.defineId(TankEntity.class, EntityDataSerializers.FLOAT);
	private static final EntityDataAccessor<Float> DATA_AI_PITCH = SynchedEntityData.defineId(TankEntity.class, EntityDataSerializers.FLOAT);
	private int fireCooldown;
	private int engineSoundTimer;
	private @Nullable Team garrison;
	private float aiYaw;
	private float aiPitch;
	private int aiTimer;
	private int aiTargetId = -1;
	private int blindTicks;
	/** The levers of a soldier who drives the tank. */
	private final GroundDriver npcWheel = new GroundDriver();
	private static final float NPC_TURN = 6.0F;

	public TankEntity(EntityType<? extends TankEntity> type, Level level) {
		super(type, level);
		this.setPersistenceRequired();
		this.moveControl = new VehiclePatrol.SteeringControl<>(this, NPC_TURN);
	}

	// ------------------------------------------------------------------ a soldier as crew

	@Override
	public int crewSeats() {
		return 1;
	}

	@Override
	public boolean mayCommand(Player player) {
		return true; // an empty tank is anybody's, a crewed one obeys whom its soldier obeys
	}

	@Override
	public void crewJoined(Player player) {
		setGarrison(null);
	}

	@Override
	public double halfLength() {
		return 2.5;
	}

	@Override
	public double standoff() {
		return 24.0;
	}

	@Override
	protected void defineSynchedData(net.minecraft.network.syncher.SynchedEntityData.Builder builder) {
		super.defineSynchedData(builder);
		builder.define(DATA_COOLDOWN, 0);
		builder.define(DATA_AI, false);
		builder.define(DATA_AI_YAW, 0.0F);
		builder.define(DATA_AI_PITCH, 0.0F);
	}

	public static AttributeSupplier.Builder createAttributes() {
		return Mob.createMobAttributes()
			.add(Attributes.MAX_HEALTH, 200.0)
			.add(Attributes.ARMOR, 8.0)
			.add(Attributes.ARMOR_TOUGHNESS, 4.0)
			.add(Attributes.MOVEMENT_SPEED, 0.22)
			.add(Attributes.KNOCKBACK_RESISTANCE, 1.0)
			.add(Attributes.EXPLOSION_KNOCKBACK_RESISTANCE, 1.0)
			.add(Attributes.STEP_HEIGHT, 1.1)
			.add(Attributes.SAFE_FALL_DISTANCE, 8.0);
	}

	// ------------------------------------------------------------------ riding

	@Override
	protected InteractionResult mobInteract(Player player, InteractionHand hand) {
		InteractionResult crew = Crews.interact(this, player, hand);
		if (crew != null) {
			return crew;
		}
		ItemStack held = player.getItemInHand(hand);
		if (held.is(net.minecraft.world.item.Items.IRON_BLOCK) && this.getHealth() < this.getMaxHealth()) {
			if (!this.level().isClientSide()) {
				this.heal(40.0F);
				held.consume(1, player);
				this.playSound(SoundEvents.ANVIL_USE, 0.8F, 1.2F);
			}
			return InteractionResult.SUCCESS;
		}
		if (player.isSecondaryUseActive() && held.isEmpty() && this.getPassengers().isEmpty()) {
			// pack the tank back into an item (only when not badly damaged)
			if (!this.level().isClientSide()) {
				if (this.getHealth() >= this.getMaxHealth() * 0.5F) {
					ItemStack item = new ItemStack(ModItems.TANK);
					if (!player.getInventory().add(item)) {
						player.spawnAtLocation((ServerLevel) this.level(), item);
					}
					this.discard();
				} else {
					player.sendOverlayMessage(Component.translatable("message.militarymod.tank_too_damaged").withStyle(ChatFormatting.RED));
				}
			}
			return InteractionResult.SUCCESS;
		}
		if (this.getPassengers().isEmpty() && !player.isSecondaryUseActive()) {
			if (!this.level().isClientSide()) {
				player.startRiding(this);
			}
			return InteractionResult.SUCCESS;
		}
		if (npcDriver() != null && !player.isSecondaryUseActive()) {
			if (!this.level().isClientSide()) {
				player.sendOverlayMessage(Component.translatable("message.militarymod.crew_occupied").withStyle(ChatFormatting.YELLOW));
			}
			return InteractionResult.SUCCESS;
		}
		return super.mobInteract(player, hand);
	}

	@Override
	public @Nullable LivingEntity getControllingPassenger() {
		return this.getFirstPassenger() instanceof Player p ? p : null;
	}

	@Override
	protected void tickRidden(Player controller, Vec3 riddenInput) {
		super.tickRidden(controller, riddenInput);
		float turn = -controller.xxa * 3.0F;
		if (controller.zza < 0) {
			turn = -turn; // reversing: steer like a vehicle
		}
		this.setYRot(this.getYRot() + turn);
		this.yRotO = this.yBodyRot = this.yHeadRot = this.getYRot();
		this.setXRot(0.0F);
	}

	@Override
	protected Vec3 getRiddenInput(Player controller, Vec3 selfInput) {
		float forward = controller.zza;
		if (forward < 0) {
			forward *= 0.5F;
		}
		return new Vec3(0.0, 0.0, forward);
	}

	@Override
	protected float getRiddenSpeed(Player controller) {
		return (float) this.getAttributeValue(Attributes.MOVEMENT_SPEED);
	}

	@Override
	protected Vec3 getPassengerAttachmentPoint(Entity passenger, EntityDimensions dimensions, float scale) {
		return new Vec3(0.0, 1.25, 0.0);
	}

	@Override
	public Vec3 getDismountLocationForPassenger(LivingEntity passenger) {
		Vec3 side = new Vec3(2.2, 0, 0).yRot(-this.getYRot() * Mth.DEG_TO_RAD);
		return this.position().add(side);
	}

	// ------------------------------------------------------------------ cannon

	public void tryFire(Player gunner) {
		if (!(this.level() instanceof ServerLevel server) || gunner != this.getControllingPassenger()) {
			return;
		}
		if (fireCooldown > 0) {
			return;
		}
		if (!gunner.getAbilities().instabuild && AmmoHelper.take(gunner, ModItems.TANK_SHELL, 1) < 1) {
			gunner.sendOverlayMessage(Component.translatable("message.militarymod.no_ammo", ModItems.TANK_SHELL.getDefaultInstance().getHoverName()).withStyle(ChatFormatting.RED));
			fireCooldown = 10;
			return;
		}
		fireCooldown = FIRE_COOLDOWN;
		launchShell(server, gunner, gunner.getYRot(), Mth.clamp(gunner.getXRot(), -25.0F, 10.0F), SoundSource.PLAYERS);
	}

	/** Fires one shell from the turret in the given direction. */
	private void launchShell(ServerLevel server, LivingEntity shooter, float yaw, float pitch, SoundSource sound) {
		Vec3 dir = Vec3.directionFromRotation(pitch, yaw);
		Vec3 turretPivot = this.position().add(0, 1.55, 0);
		Vec3 muzzle = turretPivot.add(dir.scale(3.4));

		ExplosiveProjectile shell = ExplosiveProjectile.create(ModEntities.TANK_SHELL, server, ExplosiveProjectile.Kind.TANK_SHELL, shooter, muzzle);
		shell.setDeltaMovement(dir.scale(SHELL_SPEED));
		server.addFreshEntity(shell);

		server.playSound(null, muzzle.x, muzzle.y, muzzle.z, SoundEvents.GENERIC_EXPLODE, sound, 2.5F, 0.6F);
		server.sendParticles(ParticleTypes.EXPLOSION, muzzle.x, muzzle.y, muzzle.z, 1, 0, 0, 0, 0);
		server.sendParticles(ParticleTypes.LARGE_SMOKE, muzzle.x, muzzle.y, muzzle.z, 12, 0.3, 0.3, 0.3, 0.05);
	}

	// ------------------------------------------------------------------ garrison

	public @Nullable Team garrison() {
		return garrison;
	}

	/** Puts the tank on guard for {@code team} (null ends it): while nobody sits in it, it turns on foes and shells them. */
	public void setGarrison(@Nullable Team team) {
		this.garrison = team;
		this.aiYaw = this.getYRot();
		this.aiPitch = 0.0F;
		this.aiTargetId = -1;
		this.entityData.set(DATA_AI, team != null);
		this.entityData.set(DATA_AI_YAW, aiYaw);
		this.entityData.set(DATA_AI_PITCH, aiPitch);
	}

	/** Client: whether the turret is aimed by the garrison's gunnery instead of a driver. */
	public boolean aiTurret() {
		return this.entityData.get(DATA_AI);
	}

	/** Client: absolute yaw of the garrison's turret. */
	public float aiTurretYaw() {
		return this.entityData.get(DATA_AI_YAW);
	}

	public float aiTurretPitch() {
		return this.entityData.get(DATA_AI_PITCH);
	}

	@Override
	protected void addPassenger(Entity passenger) {
		super.addPassenger(passenger);
		if (passenger instanceof Player && garrison != null && !this.level().isClientSide()) {
			setGarrison(null); // whoever climbs in takes the tank over
		}
	}

	/** Whether a soldier crew has been fighting a foe for a while that the cannon cannot get at from here. */
	boolean gunBlind() {
		return blindTicks > BLIND_AFTER;
	}

	/** The gunnery of a garrison tank, or of one a soldier drives ({@code crewed}: that one only fights other teams). */
	private void gunTick(ServerLevel level, Team team, boolean crewed) {
		Vec3 pivot = this.position().add(0, 1.55, 0);
		if (--aiTimer <= 0) {
			aiTimer = 8 + this.random.nextInt(5);
			LivingEntity found = findFoe(level, pivot, team, crewed);
			aiTargetId = found == null ? -1 : found.getId();
		}
		Entity t = aiTargetId >= 0 ? level.getEntity(aiTargetId) : null;
		if (!(t instanceof LivingEntity target) || !target.isAlive() || target.distanceToSqr(this) > Mth.square(GARRISON_RANGE * 1.2)) {
			aiTargetId = -1;
			return;
		}
		Vec3 point = crewed ? visiblePoint(level, pivot, target) : aimPoint(target);
		if (point == null) {
			aiTargetId = -1;
			return;
		}
		Vec3 aim = point.subtract(pivot);
		double flight = aim.length() / SHELL_SPEED;
		double drop = 0.5 * 0.01 * flight * flight;
		float wantYaw = (float) (Mth.atan2(-aim.x, aim.z) * Mth.RAD_TO_DEG);
		float wantPitch = Mth.clamp((float) (-Mth.atan2(aim.y + drop, aim.horizontalDistance()) * Mth.RAD_TO_DEG), -25.0F, 10.0F);
		float turn = Mth.wrapDegrees(wantYaw - aiYaw);
		aiYaw += Mth.clamp(turn, -6.0F, 6.0F);
		aiPitch += Mth.clamp(wantPitch - aiPitch, -3.0F, 3.0F);
		this.entityData.set(DATA_AI_YAW, aiYaw);
		this.entityData.set(DATA_AI_PITCH, aiPitch);
		if (fireCooldown <= 0 && Math.abs(turn) < 4.0F && Math.abs(wantPitch - aiPitch) < 4.0F) {
			fireCooldown = GARRISON_RELOAD;
			launchShell(level, this, aiYaw, aiPitch, SoundSource.HOSTILE);
		}
	}

	private static Vec3 aimPoint(LivingEntity e) {
		return e.position().add(0, e.getBbHeight() * 0.6, 0);
	}

	private boolean clearShot(ServerLevel level, Vec3 pivot, Vec3 point) {
		return level.clip(new ClipContext(pivot, point, ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, this)).getType() == HitResult.Type.MISS
			&& !SmokeScreens.obscures(level, pivot, point);
	}

	/** Where a soldier gunner can hit {@code e}: the body, or else the head that shows over a wall; null if neither. */
	private @Nullable Vec3 visiblePoint(ServerLevel level, Vec3 pivot, LivingEntity e) {
		Vec3 body = aimPoint(e);
		if (clearShot(level, pivot, body)) {
			return body;
		}
		Vec3 head = e.position().add(0, e.getBbHeight() * 0.95, 0);
		return clearShot(level, pivot, head) ? head : null;
	}

	private @Nullable LivingEntity findFoe(ServerLevel level, Vec3 pivot, Team team, boolean crewed) {
		AABB box = this.getBoundingBox().inflate(GARRISON_RANGE, 16.0, GARRISON_RANGE);
		return level.getEntitiesOfClass(LivingEntity.class, box,
				e -> e != this && isFoe(level, pivot, team, e, crewed) && (!crewed || safeToShell(level, team, e))).stream()
			.min(Comparator.comparingDouble(this::distanceToSqr)).orElse(null);
	}

	/**
	 * A soldier gunner leaves monsters to the rifles and does not shell anything next to players or vehicles of his own
	 * side. Own soldiers do not count: nothing of their own side hurts them.
	 */
	private boolean safeToShell(ServerLevel level, Team team, LivingEntity target) {
		if (Teams.of(target) == null) {
			return false;
		}
		SoldierEntity driver = npcDriver();
		return level.getEntitiesOfClass(LivingEntity.class, target.getBoundingBox().inflate(6.0),
			e -> e != target && e != this && e.getVehicle() != this && !(e instanceof SoldierEntity)
				&& !(e instanceof Player c && (c.isCreative() || c.isSpectator()))
				&& (Teams.isFriend(team, e) || driver != null && e instanceof Player p && p.getUUID().equals(driver.owner()))).isEmpty();
	}

	private boolean isFoe(ServerLevel level, Vec3 pivot, Team team, LivingEntity e, boolean crewed) {
		if (!e.isAlive() || e.isInvisible() || e.isSpectator() || e.getVehicle() == this) {
			return false;
		}
		boolean foe = e instanceof Player p ? !p.isCreative() && !Teams.isFriend(team, p) : Teams.isFoe(team, e);
		if (!foe) {
			return false;
		}
		double d = e.distanceToSqr(pivot);
		if (d > Mth.square(GARRISON_RANGE) || d < Mth.square(crewed ? CREW_MIN_RANGE : GARRISON_MIN_RANGE)) {
			return false;
		}
		return crewed ? visiblePoint(level, pivot, e) != null : clearShot(level, pivot, aimPoint(e));
	}

	@Override
	protected void addAdditionalSaveData(ValueOutput output) {
		super.addAdditionalSaveData(output);
		if (garrison != null) {
			output.putString("Garrison", garrison.getSerializedName());
		}
	}

	@Override
	protected void readAdditionalSaveData(ValueInput input) {
		super.readAdditionalSaveData(input);
		Team saved = Team.byName(input.getStringOr("Garrison", ""));
		if (saved != null) {
			setGarrison(saved);
		}
	}

	/** Remaining reload ticks (synced to clients for the HUD). */
	public int getFireCooldown() {
		return this.entityData.get(DATA_COOLDOWN);
	}

	@Override
	public void tick() {
		super.tick();
		if (fireCooldown > 0) {
			fireCooldown--;
		}
		if (!this.level().isClientSide() && this.entityData.get(DATA_COOLDOWN) != fireCooldown) {
			this.entityData.set(DATA_COOLDOWN, fireCooldown);
		}
		if (this.level() instanceof ServerLevel server) {
			SoldierEntity driver = npcDriver();
			if (driver != null) {
				this.getAttribute(Attributes.FOLLOW_RANGE).setBaseValue(48.0);
				npcWheel.tick(server, this, this, driver, NPC_TURN);
			} else {
				npcWheel.reset(this);
			}
			// the turret aims by itself for a soldier crew and for a garrison nobody sits in
			boolean aimed = driver != null || garrison != null;
			if (this.entityData.get(DATA_AI) != aimed) {
				this.aiYaw = this.getYRot();
				this.aiPitch = 0.0F;
				this.aiTargetId = -1;
				this.entityData.set(DATA_AI, aimed);
				this.entityData.set(DATA_AI_YAW, aiYaw);
				this.entityData.set(DATA_AI_PITCH, aiPitch);
			}
			Team gun = driver != null ? driver.team() : this.isVehicle() ? null : garrison;
			if (gun != null) {
				gunTick(server, gun, driver != null);
			}
			boolean blind = driver != null && aiTargetId < 0 && driver.aiming() && driver.getTarget() != null;
			blindTicks = blind ? blindTicks + 1 : 0;
		}
		if (!this.level().isClientSide()) {
			double speed = this.getDeltaMovement().horizontalDistance();
			if (this.isVehicle() && ++engineSoundTimer >= (speed > 0.05 ? 8 : 20)) {
				engineSoundTimer = 0;
				this.playSound(speed > 0.05 ? SoundEvents.MINECART_RIDING : SoundEvents.BEACON_AMBIENT, 0.5F, speed > 0.05 ? 0.5F : 0.4F);
			}
		} else if (this.isVehicle() && this.getDeltaMovement().horizontalDistanceSqr() > 0.002) {
			Vec3 back = this.position().add(new Vec3(0, 0.9, 2.0).yRot(-this.getYRot() * Mth.DEG_TO_RAD));
			this.level().addParticle(ParticleTypes.SMOKE, back.x, back.y, back.z, 0, 0.05, 0);
		}
	}

	// ------------------------------------------------------------------ misc behaviour

	@Override
	public boolean hurtServer(ServerLevel level, DamageSource source, float damage) {
		// small arms barely scratch it
		if (source.is(de.militarymod.ModDamageTypes.BULLET)) {
			damage *= 0.15F;
		}
		return super.hurtServer(level, source, damage);
	}

	@Override
	public void die(DamageSource source) {
		super.die(source);
		if (this.level() instanceof ServerLevel) {
			this.ejectPassengers();
			this.level().explode(this, this.getX(), this.getY() + 1.0, this.getZ(), 3.0F, true, Level.ExplosionInteraction.NONE);
		}
	}

	@Override
	public boolean removeWhenFarAway(double distSqr) {
		return false;
	}

	@Override
	public boolean isPushable() {
		return false;
	}

	@Override
	public boolean canBreatheUnderwater() {
		return true;
	}

	@Override
	public boolean isAffectedByPotions() {
		return false;
	}

	@Override
	protected net.minecraft.sounds. SoundEvent getHurtSound(DamageSource source) {
		return SoundEvents.ANVIL_PLACE;
	}

	@Override
	protected net.minecraft.sounds. SoundEvent getDeathSound() {
		return SoundEvents.GENERIC_EXPLODE.value();
	}

	@Override
	protected float getSoundVolume() {
		return 0.6F;
	}
}
