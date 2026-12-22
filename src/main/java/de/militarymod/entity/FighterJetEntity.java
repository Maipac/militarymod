package de.militarymod.entity;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import de.militarymod.Hits;
import de.militarymod.ModDamageTypes;
import de.militarymod.block.ModBlocks;
import de.militarymod.item.AmmoHelper;
import de.militarymod.item.ModItems;
import de.militarymod.network.ModNetworking;
import de.militarymod.structure.BaseLayout;
import java.util.function.Consumer;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Mth;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityDimensions;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.MoverType;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.projectile.ProjectileUtil;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.EntityHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import org.jspecify.annotations.Nullable;

/**
 * Fighter jet. The pilot steers with the mouse (the jet turns towards where the pilot looks), W/S set the throttle.
 * Left click fires the 20 mm cannon (.50 BMG rounds), right click fires a rocket or drops a bomb, V switches.
 * Flight physics run on the pilot's client, like every ridden vehicle; the client reports crashes.
 */
public class FighterJetEntity extends Mob {
	public static final double MAX_SPEED = 2.2;
	public static final double TAKEOFF_SPEED = 0.9;
	public static final double STALL_SPEED = 0.55;
	public static final int MAX_ROCKETS = 8;
	public static final int MAX_BOMBS = 6;
	public static final int WEAPON_ROCKETS = 0;
	public static final int WEAPON_BOMBS = 1;
	private static final float CANNON_DAMAGE = 7.0F;
	private static final double CANNON_RANGE = 160.0;
	/** Point the renderer pitches and rolls the model around (+Z = forward). */
	public static final Vec3 MODEL_PIVOT = new Vec3(0.0, 0.8, 0.0);
	/** Pilot's eye in the cockpit at level flight, just above the canopy. */
	private static final Vec3 PILOT_EYE = new Vec3(0.0, 1.62, 1.6);
	/** Where a bomb is released, relative to the jet's position: just under the hitbox. */
	public static final double BOMB_DROP_Y = -0.6;
	public static final double BOMB_DROP_VY = -0.1;

	private static final EntityDataAccessor<Integer> DATA_ROCKETS = SynchedEntityData.defineId(FighterJetEntity.class, EntityDataSerializers.INT);
	private static final EntityDataAccessor<Integer> DATA_BOMBS = SynchedEntityData.defineId(FighterJetEntity.class, EntityDataSerializers.INT);
	private static final EntityDataAccessor<Integer> DATA_WEAPON = SynchedEntityData.defineId(FighterJetEntity.class, EntityDataSerializers.INT);
	/** Speed the pilot's client starts with: a jet shot off a carrier's catapult is already flying when the pilot takes the stick. */
	private static final EntityDataAccessor<Float> DATA_LAUNCH = SynchedEntityData.defineId(FighterJetEntity.class, EntityDataSerializers.FLOAT);

	/** Set by the client: reports a crash of the locally flown jet to the server. */
	public static @Nullable Runnable clientCrashReporter;
	/** Set by the client: starts the engine sound for a jet. */
	public static @Nullable Consumer<FighterJetEntity> clientSoundStarter;

	// pilot-side flight state (only meaningful on the controlling client)
	private float throttle;
	private double speed;
	private double lastVy;
	private boolean crashed;

	// client visuals
	public float roll;
	public float rollO;
	public double clientSpeed;
	public boolean gearDown = true;
	public boolean soundPlaying;

	// server state
	private int cannonCooldown;
	private int secondaryCooldown;
	/** The nose pitch of an aircraft flown by a soldier (see travel). */
	private float aiPitch;
	private int flareCooldown;
	private int launchTimer;
	private Vec3 lastServerPos;
	private Vec3 serverVelocity = Vec3.ZERO;
	private double prevServerVy;

	// AI pilot (a soldier in the cockpit): see AirPilot
	private @Nullable AirPilot brain;
	/** Where the aircraft is parked and takes off from (set when a pilot gets in), and the heading it points to. */
	private @Nullable Vec3 home;
	private float homeYaw;
	/** Where a pilot touches down: the runway of a base; without one the aircraft lands at {@link #home}. */
	private @Nullable Vec3 strip;
	private float stripYaw;
	private float stripHalf = 8.0F;
	/** The big military base this aircraft belongs to (its origin, direction and parking place), or no stall (-1). */
	private @Nullable BlockPos baseOrigin;
	private Direction baseFacing = Direction.NORTH;
	private int baseStall = -1;

	public FighterJetEntity(EntityType<? extends FighterJetEntity> type, Level level) {
		super(type, level);
		this.setPersistenceRequired();
	}

	public static AttributeSupplier.Builder createAttributes() {
		return Mob.createMobAttributes()
			.add(Attributes.MAX_HEALTH, 80.0)
			.add(Attributes.ARMOR, 4.0)
			.add(Attributes.MOVEMENT_SPEED, 0.2)
			.add(Attributes.KNOCKBACK_RESISTANCE, 1.0)
			.add(Attributes.EXPLOSION_KNOCKBACK_RESISTANCE, 1.0)
			.add(Attributes.STEP_HEIGHT, 0.6)
			.add(Attributes.CAMERA_DISTANCE, 14.0);
	}

	@Override
	protected void defineSynchedData(SynchedEntityData.Builder builder) {
		super.defineSynchedData(builder);
		builder.define(DATA_ROCKETS, 0);
		builder.define(DATA_BOMBS, 0);
		builder.define(DATA_WEAPON, WEAPON_ROCKETS);
		builder.define(DATA_LAUNCH, 0.0F);
	}

	public int rockets() {
		return this.entityData.get(DATA_ROCKETS);
	}

	public int bombs() {
		return this.entityData.get(DATA_BOMBS);
	}

	public int weapon() {
		return this.entityData.get(DATA_WEAPON);
	}

	public float throttle() {
		return throttle;
	}

	/**
	 * What an aircraft has on its pylons. A carrier keeps this for every aircraft in its hangar, so a jet that lands with
	 * rockets, bombs or cruise missiles left takes them along when it is launched again.
	 */
	public record Loadout(int rockets, int bombs, int missiles, int weapon) {
		public static final Loadout EMPTY = new Loadout(0, 0, 0, WEAPON_ROCKETS);
		public static final Codec<Loadout> CODEC = RecordCodecBuilder.create(i -> i.group(
			Codec.INT.optionalFieldOf("Rockets", 0).forGetter(Loadout::rockets),
			Codec.INT.optionalFieldOf("Bombs", 0).forGetter(Loadout::bombs),
			Codec.INT.optionalFieldOf("Missiles", 0).forGetter(Loadout::missiles),
			Codec.INT.optionalFieldOf("Weapon", WEAPON_ROCKETS).forGetter(Loadout::weapon)).apply(i, Loadout::new));
	}

	/** Server: what this aircraft carries right now. */
	public Loadout loadout() {
		return new Loadout(rockets(), bombs(), 0, weapon());
	}

	/** Server: puts a loadout on the pylons (limits apply, so an odd value from a save cannot overload the jet). */
	public void setLoadout(Loadout loadout) {
		setStores(loadout.rockets(), loadout.bombs());
		this.entityData.set(DATA_WEAPON, loadout.weapon() == WEAPON_BOMBS ? WEAPON_BOMBS : WEAPON_ROCKETS);
	}

	/** Loads rockets and bombs without a player: for aircraft that stand parked in the world (bases). */
	public void setStores(int rockets, int bombs) {
		this.entityData.set(DATA_ROCKETS, Mth.clamp(rockets, 0, maxRockets()));
		this.entityData.set(DATA_BOMBS, Mth.clamp(bombs, 0, maxBombs()));
	}

	/** How many rockets the pylons take (the ground attacker carries more). */
	public int maxRockets() {
		return MAX_ROCKETS;
	}

	/** How many bombs the pylons take. */
	public int maxBombs() {
		return MAX_BOMBS;
	}

	/** What the right click fires right now: the number of rockets or bombs, depending on the selected weapon. */
	public int selectedStores() {
		return weapon() == WEAPON_BOMBS ? bombs() : rockets();
	}

	/** The weapon V switches to, after {@code current} (the fighter has rockets and bombs). */
	protected int nextWeapon(int current) {
		return current == WEAPON_ROCKETS ? WEAPON_BOMBS : WEAPON_ROCKETS;
	}

	protected void setWeapon(int weapon) {
		this.entityData.set(DATA_WEAPON, weapon);
	}

	// Flight characteristics: subclasses (spy plane, bomber) fly differently.

	protected double maxSpeed() {
		return MAX_SPEED;
	}

	protected double takeoffSpeed() {
		return TAKEOFF_SPEED;
	}

	/** Below this speed in the air the nose drops and the aircraft sinks. */
	public double stallSpeed() {
		return STALL_SPEED;
	}

	/** Multiplier for the turn rate. */
	protected float agility() {
		return 1.0F;
	}

	/** How far the nose may point up or down. */
	protected float maxPitch() {
		return 70.0F;
	}

	/** Whether fast flight at altitude leaves condensation trails. */
	protected boolean leavesContrails() {
		return true;
	}

	/** Pilot's eye in the cockpit at level flight (+Z = forward), relative to the aircraft's position. */
	protected Vec3 pilotEye() {
		return PILOT_EYE;
	}

	/** Point the renderer pitches and rolls the model around. */
	protected Vec3 modelPivot() {
		return MODEL_PIVOT;
	}

	/** Bullets only do this fraction of their damage. */
	protected float bulletFactor() {
		return 0.35F;
	}

	/** Engine sound volume scale (the spy plane is quiet). */
	public float engineLoudness() {
		return 1.0F;
	}

	public double speed() {
		return speed;
	}

	/** Speed of a catapult shot from a ship's deck. */
	public double launchSpeed() {
		return takeoffSpeed() + 0.35;
	}

	/** Server: the speed the pilot's client starts with (see {@link #DATA_LAUNCH}); cleared again after a moment. */
	public void setLaunchSpeed(float launch) {
		this.entityData.set(DATA_LAUNCH, launch);
		this.launchTimer = 60;
	}

	/** Server: the jet's speed, estimated from the positions the pilot's client reports. */
	public double serverSpeed() {
		return serverVelocity.length();
	}

	// ------------------------------------------------------------------ AI pilot (a soldier in the cockpit)

	/** The soldier who flies this aircraft, if one sits in it. */
	public @Nullable SoldierEntity aiPilot() {
		return this.getFirstPassenger() instanceof SoldierEntity s ? s : null;
	}

	/** What the autopilot is doing (for logs). */
	public String aiStatus() {
		return brain == null ? "no brain" : brain.describe();
	}

	/** Whether the server flies the aircraft (a soldier sits in it). */
	public boolean isAiFlown() {
		return aiPilot() != null;
	}

	@Nullable Vec3 home() {
		return home;
	}

	float homeYaw() {
		return homeYaw;
	}

	void setHome(Vec3 pos, float yaw) {
		this.home = pos;
		this.homeYaw = yaw;
	}

	/** Touchdown point and heading for a landing: the runway of a base (default: the home spot, facing the way it took off). */
	@Nullable Vec3 strip() {
		return strip != null ? strip : home;
	}

	float stripYaw() {
		return strip != null ? stripYaw : homeYaw;
	}

	/** Half the usable length of the strip: touchdown is this far in from either end of the centre point. */
	double stripHalf() {
		return strip != null ? stripHalf : 8.0;
	}

	/** Marks the runway a pilot of this aircraft lands on: its centre, its heading and half the length that may be used. */
	public void setStrip(Vec3 centre, float yaw, double half) {
		this.strip = centre;
		this.stripYaw = yaw;
		this.stripHalf = (float) half;
	}

	/**
	 * Gives the aircraft a parking place in the big military base: its runway becomes the landing strip, its pilot rolls out of
	 * the hangar by himself and backs in again after a flight. Call it after {@link #seatPilot} (that one sets another home).
	 */
	public void assignToBase(BlockPos origin, Direction facing, BaseLayout.Stall stall) {
		this.baseOrigin = origin;
		this.baseFacing = facing;
		this.baseStall = stall.index();
		Vec3 centre = BaseLayout.world(origin, facing, 0, BaseLayout.LANE_MID);
		this.home = centre;
		this.homeYaw = facing.toYRot();
		setStrip(BaseLayout.world(origin, facing, 0, BaseLayout.RUNWAY_MID), facing.toYRot(), BaseLayout.LANDING_HALF);
	}

	int baseStall() {
		return baseStall;
	}

	@Nullable BlockPos baseOrigin() {
		return baseOrigin;
	}

	Direction baseFacing() {
		return baseFacing;
	}

	/** Ticks the pilot waits after an alarm before he rolls out: the aircraft of a base leave one after the other. */
	int baseDelay() {
		BaseLayout.Stall stall = BaseLayout.stall(baseStall);
		return stall == null ? 0 : stall.delay();
	}

	/** Sounds the alarm for the pilot: he rolls out and flies (about 30 s without a foe in sight, longer with {@code ticks}). */
	public boolean raiseAlarm(int ticks) {
		if (aiPilot() == null) {
			return false;
		}
		if (brain == null) {
			brain = new AirPilot(this);
		}
		brain.alarm(ticks);
		return true;
	}

	/** Seats a soldier as the pilot; the spot where the aircraft stands now becomes its home. Returns false if the cockpit is taken. */
	public boolean seatPilot(SoldierEntity soldier) {
		if (!pilotSeatFree() || !this.isAlive()) {
			return false;
		}
		if (!soldier.startRiding(this, true, true)) {
			return false;
		}
		soldier.orderIdle();
		this.home = this.position();
		this.homeYaw = this.getYRot();
		this.brain = null;
		return true;
	}

	/** Whether nobody sits at the controls (and a soldier may be seated there). */
	public boolean pilotSeatFree() {
		return this.getPassengers().isEmpty();
	}

	/** The pilot climbs out and stands next to the aircraft. */
	public void dismountPilot() {
		SoldierEntity crew = aiPilot();
		if (crew == null) {
			return;
		}
		Vec3 spot = getDismountLocationForPassenger(crew);
		crew.stopRiding();
		crew.snapTo(spot.x, spot.y, spot.z, crew.getYRot(), 0.0F);
		crew.orderIdle();
		this.brain = null;
	}

	// ------------------------------------------------------------------ interaction

	@Override
	protected InteractionResult mobInteract(Player player, InteractionHand hand) {
		ItemStack held = player.getItemInHand(hand);
		if (loadStores(player, held)) {
			return InteractionResult.SUCCESS;
		}
		if (held.is(Items.IRON_BLOCK) && this.getHealth() < this.getMaxHealth()) {
			if (!this.level().isClientSide()) {
				this.heal(20.0F);
				held.consume(1, player);
				this.playSound(SoundEvents.ANVIL_USE, 0.8F, 1.2F);
			}
			return InteractionResult.SUCCESS;
		}
		SoldierEntity crew = aiPilot();
		if (crew != null) {
			if (!this.level().isClientSide()) {
				if (player.isSecondaryUseActive() && held.isEmpty() && crew.canCommand(player)) {
					if (this.onGround() && speed < 0.2) {
						dismountPilot();
					} else {
						player.sendOverlayMessage(Component.translatable("message.militarymod.pilot_airborne").withStyle(ChatFormatting.RED));
					}
				} else if (held.isEmpty()) {
					crew.sendStatus(player);
				}
			}
			return InteractionResult.SUCCESS;
		}
		if (player.isSecondaryUseActive() && held.isEmpty() && this.getPassengers().isEmpty()) {
			if (this.level() instanceof ServerLevel level) {
				if (this.getHealth() >= this.getMaxHealth() * 0.5F) {
					packUp(player, level);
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
		return super.mobInteract(player, hand);
	}

	/** Loads rockets or bombs from the held stack; returns whether the stack was something this jet carries. */
	protected boolean loadStores(Player player, ItemStack held) {
		if (!held.is(ModItems.ROCKET) && !held.is(ModItems.AIRCRAFT_BOMB)) {
			return false;
		}
		if (!this.level().isClientSide()) {
			boolean rockets = held.is(ModItems.ROCKET);
			EntityDataAccessor<Integer> data = rockets ? DATA_ROCKETS : DATA_BOMBS;
			int cap = rockets ? maxRockets() : maxBombs();
			int taken = Math.min(held.getCount(), cap - this.entityData.get(data));
			if (taken > 0) {
				this.entityData.set(data, this.entityData.get(data) + taken);
				if (!player.getAbilities().instabuild) {
					held.shrink(taken);
				}
				this.playSound(SoundEvents.IRON_DOOR_CLOSE, 1.0F, 1.3F);
			}
			player.sendOverlayMessage(Component.translatable("message.militarymod.jet_stores", rockets(), maxRockets(), bombs(), maxBombs()).withStyle(ChatFormatting.GREEN));
		}
		return true;
	}

	/** Sneak + empty hand: the jet goes back into the inventory together with its stores. */
	protected void packUp(Player player, ServerLevel level) {
		give(player, level, new ItemStack(ModItems.FIGHTER_JET));
		give(player, level, new ItemStack(ModItems.ROCKET, rockets()));
		give(player, level, new ItemStack(ModItems.AIRCRAFT_BOMB, bombs()));
	}

	protected static void give(Player player, ServerLevel level, ItemStack stack) {
		if (!stack.isEmpty() && !player.getInventory().add(stack)) {
			player.spawnAtLocation(level, stack);
		}
	}

	@Override
	public @Nullable LivingEntity getControllingPassenger() {
		return this.getFirstPassenger() instanceof Player p ? p : null;
	}

	@Override
	protected Vec3 getPassengerAttachmentPoint(Entity passenger, EntityDimensions dimensions, float scale) {
		// The renderer pitches and rolls the model around MODEL_PIVOT. Rotate the pilot's eye the same way so the
		// camera stays in the cockpit instead of ending up inside the fuselage when the nose goes up or down.
		Vec3 pivot = modelPivot();
		Vec3 eye = pilotEye().subtract(pivot)
			.zRot(roll * Mth.DEG_TO_RAD)
			.xRot(-this.getXRot() * Mth.DEG_TO_RAD)
			.add(pivot);
		double eyeAboveSeat = passenger.getEyeHeight() - passenger.getVehicleAttachmentPoint(this).y;
		return eye.subtract(0.0, eyeAboveSeat, 0.0).yRot(-this.getYRot() * Mth.DEG_TO_RAD);
	}

	@Override
	public Vec3 getDismountLocationForPassenger(LivingEntity passenger) {
		Vec3 side = new Vec3(3.2, 0, 0).yRot(-this.getYRot() * Mth.DEG_TO_RAD);
		return this.position().add(side);
	}

	@Override
	protected void addPassenger(Entity passenger) {
		super.addPassenger(passenger);
		if (!takesControls(passenger)) {
			return;
		}
		double launch = this.entityData.get(DATA_LAUNCH);
		throttle = launch > 0.0 ? 0.9F : 0.0F;
		speed = launch;
		crashed = false;
	}

	/** Whether this passenger sits at the controls: only the pilot's arrival resets the flight state (aircraft with more seats say no to the others). */
	protected boolean takesControls(Entity passenger) {
		return true;
	}

	@Override
	protected void removePassenger(Entity passenger) {
		super.removePassenger(passenger);
		if (this.level() instanceof ServerLevel && !this.isRemoved()) {
			// keep the momentum when the pilot bails out
			this.setDeltaMovement(serverVelocity);
			if (passenger instanceof LivingEntity crew && (passenger instanceof Player || passenger instanceof SoldierEntity) && !groundBelow(4)) {
				bailOut(crew);
			}
		}
	}

	/** A crew member left the aircraft in the air: the fighters have an ejection seat (the transport plane lets them jump with a parachute instead). */
	protected void bailOut(LivingEntity crew) {
		crew.addEffect(new MobEffectInstance(MobEffects.SLOW_FALLING, 400, 0));
		crew.setDeltaMovement(crew.getDeltaMovement().add(0, 1.2, 0));
		crew.needsSync = true;
		this.playSound(SoundEvents.FIREWORK_ROCKET_LAUNCH, 2.0F, 0.6F);
	}

	/** Nobody flies the aircraft: it is parked, or it falls and crashes when it hits something. */
	protected boolean unmanned() {
		return !this.isVehicle();
	}

	protected boolean groundBelow(int blocks) {
		BlockPos p = this.blockPosition();
		for (int i = 0; i <= blocks; i++) {
			if (!this.level().getBlockState(p.below(i)).getCollisionShape(this.level(), p.below(i)).isEmpty()) {
				return true;
			}
		}
		return false;
	}

	@Override
	public boolean isFlyingVehicle() {
		return true;
	}

	// ------------------------------------------------------------------ flight

	@Override
	protected void tickRidden(Player controller, Vec3 riddenInput) {
		super.tickRidden(controller, riddenInput);
		this.yBodyRot = this.yHeadRot = this.getYRot();
	}

	@Override
	protected Vec3 getRiddenInput(Player controller, Vec3 selfInput) {
		return new Vec3(controller.xxa, 0.0, controller.zza);
	}

	@Override
	public void travel(Vec3 input) {
		LivingEntity pilot = this.getControllingPassenger();
		if (pilot instanceof Player player && this.isVehicle()) {
			// throttle
			if (input.z > 0) {
				throttle = Math.min(1.0F, throttle + 0.02F);
			} else if (input.z < 0) {
				throttle = Math.max(0.0F, throttle - 0.03F);
			}
			// steering: turn towards where the pilot looks, rate limited
			flightStep(player.getYRot(), player.getXRot(), input.z < 0, false);
			return;
		}
		SoldierEntity crew = aiPilot();
		if (crew != null && this.level() instanceof ServerLevel level) {
			// a soldier flies: the server runs the same flight model, the autopilot supplies the "mouse" and the throttle
			if (brain == null) {
				brain = new AirPilot(this);
			}
			// the look control of a mob resets the pitch to 0 every tick: keep the aircraft's own (the weapons aim along it)
			this.setXRot(aiPitch);
			brain.think(level, crew);
			this.throttle = brain.throttle();
			Vec3 backGoal = brain.reverseGoal();
			if (backGoal != null) {
				this.speed = 0.0;
				this.setYRot(Mth.approachDegrees(this.getYRot(), brain.yaw(), 2.0F));
				creep(backGoal, 0.12);
				aiPitch = 0.0F;
				return;
			}
			flightStep(brain.yaw(), brain.pitch(), brain.brake(), true);
			aiPitch = this.getXRot();
			this.setYRot(Mth.wrapDegrees(this.getYRot()));
			return;
		}
		super.travel(input);
	}

	/** Rolls the aircraft slowly to {@code goal} on the ground without turning it: backing into a stall, or a pilot's pushback. */
	private void creep(Vec3 goal, double step) {
		double dx = goal.x - this.getX();
		double dz = goal.z - this.getZ();
		double len = Math.hypot(dx, dz);
		double k = len > step ? step / len : 1.0;
		Vec3 motion = new Vec3(dx * k, -0.08, dz * k);
		this.move(MoverType.SELF, motion);
		this.setDeltaMovement(Vec3.ZERO);
		this.resetFallDistance();
	}

	/**
	 * One tick of the flight model, the same for a human pilot (on their client) and for a soldier (on the server): the nose
	 * turns towards {@code wantedYaw} / {@code wantedPitch} at the turn rate, the speed follows the throttle.
	 *
	 * @param serverFlown true when the server flies it: crashes are then handled here instead of being reported by a client
	 */
	protected void flightStep(float wantedYaw, float wantedPitch, boolean brake, boolean serverFlown) {
		boolean ground = this.onGround();
		float rate = (float) (ground ? 3.0 : 2.0 + 3.0 * Math.min(1.0, speed / 1.2)) * agility();
		if (ground && brake && !serverFlown && speed < 0.06 && throttle < 0.05F) {
			// standing on the ground with the brake held (S): roll slowly backwards, to back out of or into a hangar
			Vec3 back = Vec3.directionFromRotation(0.0F, this.getYRot()).scale(-0.1);
			speed = 0.0;
			this.setDeltaMovement(back.x, -0.08, back.z);
			this.move(MoverType.SELF, this.getDeltaMovement());
			this.setDeltaMovement(Vec3.ZERO);
			this.resetFallDistance();
			return;
		}
		float yaw = this.getYRot();
		float dYaw = Mth.clamp(Mth.wrapDegrees(wantedYaw - yaw), -rate, rate);
		if (ground && speed < 0.05) {
			dYaw = 0.0F;
		}
		float pitch = this.getXRot();
		float pitchLimit = Math.min(60.0F, maxPitch());
		float pitchWanted = Mth.clamp(wantedPitch, -pitchLimit, pitchLimit);
		if (ground) {
			// on the runway the nose can only come up once rotation speed is reached
			pitchWanted = speed >= takeoffSpeed() ? Math.min(0.0F, pitchWanted) : 0.0F;
		}
		float dPitch = Mth.clamp(pitchWanted - pitch, -rate, rate);
		if (!ground && speed < stallSpeed()) {
			// stall: the nose drops
			dPitch = Math.max(dPitch, 2.0F);
		}
		yaw += dYaw;
		pitch = Mth.clamp(pitch + dPitch, -maxPitch(), maxPitch());
		this.setYRot(yaw);
		this.setXRot(pitch);
		this.yBodyRot = this.yHeadRot = yaw;

		// speed: thrust, drag and gravity along the flight path
		double target = throttle * maxSpeed();
		speed += (target - speed) * (target > speed ? 0.025 : 0.012);
		speed += Math.sin(pitch * Mth.DEG_TO_RAD) * 0.03;
		if (ground) {
			if (throttle < 0.05F) {
				speed *= brake ? 0.88 : 0.97;
			}
			BlockPos below = BlockPos.containing(this.getX(), this.getY() - 0.2, this.getZ());
			if (throttle > 0.5F && this.level().getBlockState(below).is(ModBlocks.CATAPULT) && speed < takeoffSpeed() + 0.3) {
				// steam catapult
				speed = takeoffSpeed() + 0.35;
				throttle = Math.max(throttle, 0.8F);
				for (int i = 0; i < 20; i++) {
					this.level().addParticle(ParticleTypes.CLOUD, this.getX() + (this.random.nextDouble() - 0.5) * 3, this.getY() + 0.2,
						this.getZ() + (this.random.nextDouble() - 0.5) * 3, 0, 0.1, 0);
				}
				this.level().playLocalSound(this.getX(), this.getY(), this.getZ(), SoundEvents.PISTON_EXTEND, SoundSource.NEUTRAL, 2.0F, 0.5F, false);
			}
		}
		speed = Mth.clamp(speed, 0.0, maxSpeed() * 1.25);

		Vec3 dir = Vec3.directionFromRotation(pitch, yaw);
		Vec3 motion = dir.scale(speed);
		if (ground && pitch >= 0.0F) {
			motion = new Vec3(motion.x, -0.08, motion.z);
		} else if (!ground && speed < stallSpeed()) {
			motion = motion.add(0, -(stallSpeed() - speed) * 1.6 - 0.04, 0);
		}
		double vyBefore = lastVy;
		this.setDeltaMovement(motion);
		this.move(MoverType.SELF, motion);
		Vec3 actual = this.getDeltaMovement();
		lastVy = motion.y;

		if (!crashed && (serverFlown || this.level().isClientSide())) {
			boolean wall = this.horizontalCollision && speed > 0.6 && !this.minorHorizontalCollision;
			boolean hardLanding = this.onGround() && !ground && (vyBefore < -0.65 || pitch > 25.0F && speed > 0.6);
			if (wall || hardLanding) {
				crashed = true;
				if (serverFlown) {
					if (this.level() instanceof ServerLevel level) {
						crash(level);
						return;
					}
				} else if (clientCrashReporter != null) {
					clientCrashReporter.run();
				}
			}
		}
		if (this.horizontalCollision) {
			speed *= 0.3;
		}
		this.resetFallDistance();
		this.setDeltaMovement(actual);
	}

	@Override
	public boolean causeFallDamage(double fallDistance, float damageModifier, DamageSource damageSource) {
		if (unmanned() && fallDistance > 10.0 && this.level() instanceof ServerLevel level) {
			crash(level);
		}
		return false;
	}

	/** Server: crash, explode, throw the pilot out. */
	public void crash(ServerLevel level) {
		if (this.isRemoved()) {
			return;
		}
		Vec3 p = this.position();
		this.ejectPassengers();
		this.discard();
		level.explode(this, p.x, p.y + 1.0, p.z, 4.0F, true, Level.ExplosionInteraction.TNT);
		level.sendParticles(ParticleTypes.EXPLOSION_EMITTER, p.x, p.y + 1, p.z, 2, 1.5, 0.5, 1.5, 0);
		level.sendParticles(ParticleTypes.LARGE_SMOKE, p.x, p.y + 1, p.z, 40, 2.0, 1.0, 2.0, 0.05);
	}

	// ------------------------------------------------------------------ weapons (server)

	/**
	 * The pilot of a radar plane (spy plane, strike fighter) copies a marked target onto the target memory, like the
	 * satellite terminal does. {@code entityId} is the marked contact (-1 for a point); {@code point} its last known
	 * position (y may be NaN).
	 */
	public void designate(net.minecraft.server.level.ServerPlayer pilot, int entityId, Vec3 point) {
		if (!(this.level() instanceof ServerLevel level) || pilot != this.getControllingPassenger()) {
			return;
		}
		Entity e = entityId >= 0 ? level.getEntity(entityId) : null;
		Vec3 aim = point;
		boolean flying = false;
		if (e != null && e.isAlive() && e != this && e.getRootVehicle() != this) {
			aim = e.position();
			flying = de.militarymod.block.SamSiteBlockEntity.isAircraft(e);
		}
		if (!Double.isFinite(aim.x) || !Double.isFinite(aim.z) || !level.getWorldBorder().isWithinBounds(aim.x, aim.z)) {
			return;
		}
		int x = Mth.floor(aim.x);
		int z = Mth.floor(aim.z);
		int y;
		if (flying || !Double.isFinite(aim.y)) {
			y = level.hasChunk(x >> 4, z >> 4) ? level.getHeight(net.minecraft.world.level.levelgen.Heightmap.Types.MOTION_BLOCKING, x, z) : level.getSeaLevel();
		} else {
			y = Mth.floor(aim.y);
		}
		de.militarymod.item.TargetMemoryItem.storeAndSay(pilot, new BlockPos(x, y, z));
	}

	public void control(Player pilot, int action) {
		if (!(this.level() instanceof ServerLevel level) || pilot != this.getControllingPassenger()) {
			return;
		}
		switch (action) {
			case ModNetworking.JET_CANNON -> fireCannon(level, pilot);
			case ModNetworking.JET_SECONDARY -> fireSecondary(level, pilot);
			case ModNetworking.JET_SWITCH -> {
				int w = nextWeapon(weapon());
				this.entityData.set(DATA_WEAPON, w);
				pilot.sendOverlayMessage(Component.translatable("message.militarymod.jet_weapon." + w).withStyle(ChatFormatting.YELLOW));
				this.playSound(SoundEvents.LEVER_CLICK, 0.8F, 1.4F);
			}
			case ModNetworking.JET_CRASH -> crash(level);
			case ModNetworking.JET_FLARES -> {
				if (flareCooldown <= 0) {
					flareCooldown = Flares.COOLDOWN;
					Flares.release(level, this, 0.65F);
				}
			}
			default -> {
			}
		}
	}

	/** Server: the jet's velocity, estimated from the positions the pilot's client reports. */
	protected Vec3 serverVelocity() {
		return serverVelocity;
	}

	private Vec3 nose() {
		return this.position().add(0, 0.8, 0).add(this.getLookAngle().scale(3.8));
	}

	protected void fireCannon(ServerLevel level, Player pilot) {
		if (cannonCooldown > 0) {
			return;
		}
		cannonCooldown = 2;
		if (!pilot.getAbilities().instabuild && AmmoHelper.take(pilot, ModItems.BULLET_50BMG, 1) < 1) {
			pilot.sendOverlayMessage(Component.translatable("message.militarymod.no_ammo", ModItems.BULLET_50BMG.getDefaultInstance().getHoverName()).withStyle(ChatFormatting.RED));
			cannonCooldown = 10;
			return;
		}
		shootCannon(level, pilot, 0.8, 1.0F);
	}

	/**
	 * One 20 mm round along the nose. {@code spreadDeg} is the scatter of the shots; a soldier at the controls never hits
	 * somebody of the pilot's own side that happens to be in the line of fire.
	 */
	private void shootCannon(ServerLevel level, LivingEntity shooter, double spreadDeg, float damageFactor) {
		Vec3 from = nose();
		Vec3 dir = this.getLookAngle();
		double spread = Math.toRadians(spreadDeg);
		dir = dir.add(this.random.nextGaussian() * spread, this.random.nextGaussian() * spread, this.random.nextGaussian() * spread).normalize();
		Vec3 to = from.add(dir.scale(CANNON_RANGE));
		BlockHitResult blockHit = level.clip(new ClipContext(from, to, ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, this));
		if (blockHit.getType() != HitResult.Type.MISS) {
			to = blockHit.getLocation();
		}
		boolean soldier = shooter instanceof SoldierEntity;
		EntityHitResult entityHit = ProjectileUtil.getEntityHitResult(level, this, from, to, new AABB(from, to).inflate(1.0),
			e -> e != this && e != shooter && e.isPickable() && !e.isSpectator() && !(soldier && de.militarymod.team.Teams.isFriend(de.militarymod.team.Teams.of(shooter), e)), 0.3F);
		Vec3 end = to;
		if (entityHit != null) {
			end = entityHit.getLocation();
			Entity target = entityHit.getEntity();
			Hits.clearPause(target);
			target.hurtServer(level, ModDamageTypes.bullet(level, shooter), CANNON_DAMAGE * damageFactor);
		} else if (blockHit.getType() == HitResult.Type.BLOCK) {
			level.sendParticles(ParticleTypes.EXPLOSION, end.x, end.y, end.z, 1, 0, 0, 0, 0);
		}
		double len = end.distanceTo(from);
		for (double d = 2.0; d < len; d += 4.0) {
			Vec3 p = from.add(dir.scale(d));
			level.sendParticles(ParticleTypes.ELECTRIC_SPARK, true, false, p.x, p.y, p.z, 1, 0, 0, 0, 0);
		}
		level.sendParticles(ParticleTypes.FLAME, from.x, from.y, from.z, 2, 0.05, 0.05, 0.05, 0.01);
		level.playSound(null, from.x, from.y, from.z, SoundEvents.GENERIC_EXPLODE, SoundSource.PLAYERS, 0.5F, 2.0F);
		level.playSound(null, from.x, from.y, from.z, SoundEvents.FIREWORK_ROCKET_BLAST, SoundSource.PLAYERS, 1.5F, 0.8F);
	}

	protected void fireSecondary(ServerLevel level, Player pilot) {
		if (secondaryCooldown > 0) {
			return;
		}
		secondaryCooldown = 8;
		if (weapon() == WEAPON_ROCKETS) {
			if (rockets() <= 0) {
				pilot.sendOverlayMessage(Component.translatable("message.militarymod.jet_empty.0").withStyle(ChatFormatting.RED));
				return;
			}
			launchRocket(level, pilot);
		} else {
			if (bombs() <= 0) {
				pilot.sendOverlayMessage(Component.translatable("message.militarymod.jet_empty.1").withStyle(ChatFormatting.RED));
				return;
			}
			if (this.onGround() || groundBelow(2)) {
				// released on the runway it would go off right under the jet
				pilot.sendOverlayMessage(Component.translatable("message.militarymod.jet_bomb_ground").withStyle(ChatFormatting.RED));
				return;
			}
			releaseBomb(level, pilot);
			pilot.sendOverlayMessage(Component.translatable("message.militarymod.jet_bomb_away", bombs(), maxBombs()).withStyle(ChatFormatting.YELLOW));
		}
	}

	private void launchRocket(ServerLevel level, LivingEntity shooter) {
		this.entityData.set(DATA_ROCKETS, rockets() - 1);
		Vec3 dir = this.getLookAngle();
		Vec3 side = new Vec3(rockets() % 2 == 0 ? 1.6 : -1.6, 0, 0).yRot(-this.getYRot() * Mth.DEG_TO_RAD);
		Vec3 pos = this.position().add(0, 0.5, 0).add(dir.scale(2.5)).add(side);
		ExplosiveProjectile rocket = ExplosiveProjectile.create(ModEntities.ROCKET, level, ExplosiveProjectile.Kind.ROCKET, shooter, pos);
		rocket.setDeltaMovement(dir.scale(serverVelocity.length() + 3.0));
		level.addFreshEntity(rocket);
		level.playSound(null, pos.x, pos.y, pos.z, SoundEvents.FIREWORK_ROCKET_LAUNCH, SoundSource.PLAYERS, 2.0F, 0.6F);
		level.sendParticles(ParticleTypes.LARGE_SMOKE, pos.x, pos.y, pos.z, 6, 0.2, 0.2, 0.2, 0.02);
	}

	private void releaseBomb(ServerLevel level, LivingEntity shooter) {
		this.entityData.set(DATA_BOMBS, bombs() - 1);
		Vec3 pos = this.position().add(0, BOMB_DROP_Y, 0);
		ExplosiveProjectile bomb = ExplosiveProjectile.create(ModEntities.AIRCRAFT_BOMB, level, ExplosiveProjectile.Kind.BOMB, shooter, pos);
		bomb.setDeltaMovement(serverVelocity.add(0, BOMB_DROP_VY, 0));
		level.addFreshEntity(bomb);
		level.playSound(null, pos.x, pos.y, pos.z, SoundEvents.PISTON_CONTRACT, SoundSource.PLAYERS, 1.5F, 0.5F);
		level.playSound(null, pos.x, pos.y, pos.z, SoundEvents.FIREWORK_ROCKET_LAUNCH, SoundSource.PLAYERS, 1.0F, 0.4F);
	}

	// ------------------------------------------------------------------ weapons of a soldier at the controls (see AirPilot)

	/** Whether the aircraft has a gun for its AI pilot to shoot with. */
	public boolean aiHasCannon() {
		return true;
	}

	/** Air-to-ground stores left (rockets and bombs): when they are gone an assault is over. */
	public int aiOrdnance() {
		return rockets() + bombs();
	}

	/** Bombs a soldier at the controls can still drop. */
	public int aiBombsLeft() {
		return bombs();
	}

	/** Burst of cannon fire from an AI pilot: unlimited ammunition, but less accurate and weaker than a player's gun. */
	public boolean aiFireCannon(ServerLevel level, SoldierEntity pilot) {
		if (cannonCooldown > 0 || !aiHasCannon()) {
			return false;
		}
		cannonCooldown = 2;
		shootCannon(level, pilot, 1.5, 0.8F);
		return true;
	}

	/** AI pilot: fires one unguided rocket (if any is left). */
	public boolean aiRocket(ServerLevel level, SoldierEntity pilot) {
		if (secondaryCooldown > 0 || rockets() <= 0) {
			return false;
		}
		secondaryCooldown = 10;
		launchRocket(level, pilot);
		return true;
	}

	/** AI pilot: drops one bomb (if any is left) while flying over its target. */
	public boolean aiBomb(ServerLevel level, SoldierEntity pilot) {
		if (secondaryCooldown > 0 || bombs() <= 0 || this.onGround() || groundBelow(2)) {
			return false;
		}
		secondaryCooldown = 14;
		releaseBomb(level, pilot);
		return true;
	}

	/** AI pilot: fires a cruise missile at a point or creature (only the strike fighter has them). */
	public boolean aiMissile(ServerLevel level, SoldierEntity pilot, Vec3 point, int entityId) {
		return false;
	}

	/** AI pilot: fires a guided air-to-air missile at an aircraft in front of the nose, once the seeker has a lock (only the air superiority fighter has them). */
	public boolean aiAirMissile(ServerLevel level, SoldierEntity pilot, LivingEntity target) {
		return false;
	}

	/** Air-to-air missiles left for an AI pilot. */
	public int aiAirMissilesLeft() {
		return 0;
	}

	/** AI pilot: releases decoy flares when a missile is homing in. */
	public void aiFlares(ServerLevel level) {
		if (flareCooldown <= 0) {
			flareCooldown = Flares.COOLDOWN;
			Flares.release(level, this, 0.65F);
		}
	}

	// ------------------------------------------------------------------ ticking

	@Override
	public void tick() {
		Vec3 before = this.getDeltaMovement();
		super.tick();
		this.yBodyRot = this.yHeadRot = this.getYRot();
		if (this.level() instanceof ServerLevel level) {
			if (cannonCooldown > 0) {
				cannonCooldown--;
			}
			if (secondaryCooldown > 0) {
				secondaryCooldown--;
			}
			if (flareCooldown > 0) {
				flareCooldown--;
			}
			if (launchTimer > 0 && --launchTimer == 0) {
				this.entityData.set(DATA_LAUNCH, 0.0F);
			}
			Vec3 pos = this.position();
			if (lastServerPos != null) {
				serverVelocity = serverVelocity.scale(0.5).add(pos.subtract(lastServerPos).scale(0.5));
			}
			lastServerPos = pos;
			if (unmanned()) {
				// unmanned jet (pilot bailed out): crash when it hits something hard
				boolean hit = this.horizontalCollision && before.horizontalDistance() > 0.6 || this.onGround() && prevServerVy < -0.7;
				prevServerVy = before.y;
				if (hit) {
					crash(level);
				}
			}
		} else {
			rollO = roll;
			double dx = this.getX() - this.xo;
			double dy = this.getY() - this.yo;
			double dz = this.getZ() - this.zo;
			clientSpeed = Math.sqrt(dx * dx + dy * dy + dz * dz);
			float turn = Mth.wrapDegrees(this.getYRot() - this.yRotO);
			roll += (Mth.clamp(-turn * 9.0F, -65.0F, 65.0F) - roll) * 0.2F;
			if (this.tickCount % 5 == 0) {
				gearDown = groundBelow(4);
			}
			if (clientSpeed > 0.05 && !soundPlaying && clientSoundStarter != null) {
				soundPlaying = true;
				clientSoundStarter.accept(this);
			}
			if (clientSpeed > 0.25) {
				Vec3 back = this.position().add(0, 0.75, 0).subtract(this.getLookAngle().scale(3.4));
				Vec3 right = new Vec3(0.3, 0, 0).yRot(-this.getYRot() * Mth.DEG_TO_RAD);
				this.level().addParticle(ParticleTypes.SMOKE, back.x + right.x, back.y, back.z + right.z, 0, 0, 0);
				this.level().addParticle(ParticleTypes.SMOKE, back.x - right.x, back.y, back.z - right.z, 0, 0, 0);
				if (leavesContrails() && clientSpeed > 1.6 && this.getY() > 120) {
					Vec3 tip = new Vec3(2.2, 0, 0).yRot(-this.getYRot() * Mth.DEG_TO_RAD);
					this.level().addParticle(ParticleTypes.CLOUD, back.x + tip.x, back.y, back.z + tip.z, 0, 0, 0);
					this.level().addParticle(ParticleTypes.CLOUD, back.x - tip.x, back.y, back.z - tip.z, 0, 0, 0);
				}
			}
		}
	}

	// ------------------------------------------------------------------ misc behaviour

	@Override
	public boolean hurtServer(ServerLevel level, DamageSource source, float damage) {
		if (source.is(ModDamageTypes.BULLET)) {
			damage *= bulletFactor();
		}
		return super.hurtServer(level, source, damage);
	}

	@Override
	public void die(DamageSource source) {
		super.die(source);
		if (this.level() instanceof ServerLevel) {
			this.ejectPassengers();
			this.level().explode(this, this.getX(), this.getY() + 1.0, this.getZ(), 3.5F, true, Level.ExplosionInteraction.NONE);
		}
	}

	@Override
	protected void addAdditionalSaveData(ValueOutput output) {
		super.addAdditionalSaveData(output);
		output.putInt("Rockets", rockets());
		output.putInt("Bombs", bombs());
		output.putInt("Weapon", weapon());
		if (home != null) {
			output.store("Home", Vec3.CODEC, home);
			output.putFloat("HomeYaw", homeYaw);
		}
		if (baseStall >= 0 && baseOrigin != null) {
			output.putLong("BaseOrigin", baseOrigin.asLong());
			output.putInt("BaseFacing", baseFacing.get2DDataValue());
			output.putInt("BaseStall", baseStall);
		}
		if (strip != null) {
			output.store("Strip", Vec3.CODEC, strip);
			output.putFloat("StripYaw", stripYaw);
			output.putFloat("StripHalf", stripHalf);
		}
	}

	@Override
	protected void readAdditionalSaveData(ValueInput input) {
		super.readAdditionalSaveData(input);
		this.entityData.set(DATA_ROCKETS, input.getIntOr("Rockets", 0));
		this.entityData.set(DATA_BOMBS, input.getIntOr("Bombs", 0));
		this.entityData.set(DATA_WEAPON, input.getIntOr("Weapon", WEAPON_ROCKETS));
		home = input.read("Home", Vec3.CODEC).orElse(null);
		homeYaw = input.getFloatOr("HomeYaw", this.getYRot());
		strip = input.read("Strip", Vec3.CODEC).orElse(null);
		stripYaw = input.getFloatOr("StripYaw", homeYaw);
		stripHalf = input.getFloatOr("StripHalf", 8.0F);
		baseStall = input.getIntOr("BaseStall", -1);
		baseOrigin = baseStall >= 0 ? BlockPos.of(input.getLongOr("BaseOrigin", 0L)) : null;
		baseFacing = Direction.from2DDataValue(input.getIntOr("BaseFacing", 0));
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
	public boolean shouldRenderAtSqrDistance(double distance) {
		return distance < 384.0 * 384.0;
	}

	@Override
	protected SoundEvent getHurtSound(DamageSource source) {
		return SoundEvents.ANVIL_PLACE;
	}

	@Override
	protected SoundEvent getDeathSound() {
		return SoundEvents.GENERIC_EXPLODE.value();
	}

	@Override
	protected float getSoundVolume() {
		return 0.6F;
	}
}
