package de.militarymod.entity;

import de.militarymod.Hits;
import de.militarymod.ModDamageTypes;
import de.militarymod.item.AmmoHelper;
import de.militarymod.item.ModItems;
import java.util.List;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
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
import net.minecraft.world.entity.ai.control.LookControl;
import net.minecraft.world.entity.player.Input;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.projectile.ProjectileUtil;
import net.minecraft.world.item.Item;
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
 * Attack helicopter with two seats, the pilot in the rear cockpit and the gunner in the front one. It takes off
 * vertically, hovers, and flies in every direction: the mouse sets the heading, W/S fly forwards and backwards, A/D
 * sidestep, Space climbs and Ctrl descends. Without input it holds its position and altitude.
 *
 * <p>Weapons: a chin-mounted cannon (.50 BMG rounds from the shooter's inventory) that either seat can fire along its own
 * line of sight, rocket pods and guided missiles on the stub wings, and flares. Whoever sits in the helicopter can use
 * every weapon; the cannon and the pods share their reload times.
 *
 * <p>Like the gunship it is simulated on the server only, so the crew can change seats while it keeps flying. A crew
 * without a pilot gets a hover stabiliser: the helicopter holds still while the gunner works the weapons. Without any
 * crew the engine winds down and it settles to the ground in autorotation.
 */
public class AttackHelicopterEntity extends Mob {
	public static final int SEATS = 2;
	public static final int SEAT_PILOT = 0;
	public static final int SEAT_GUNNER = 1;

	public static final int MAX_ROCKETS = 16;
	public static final int MAX_MISSILES = 4;
	public static final int WEAPON_ROCKETS = 0;
	public static final int WEAPON_MISSILES = 1;

	/** Actions of the fire payload. */
	public static final int FIRE_GUN = 0;
	public static final int FIRE_SECONDARY = 1;
	/** Actions of the crew payload. */
	public static final int ACTION_SEAT = 1;
	public static final int ACTION_SWITCH = 2;
	public static final int ACTION_FLARES = 3;

	/** Top speed in blocks per tick (the HUD shows it times 72 as km/h). */
	public static final double MAX_SPEED = 1.1;
	private static final double CLIMB_SPEED = 0.42;
	private static final double DESCENT_SPEED = 0.36;
	/** Rotor speed (0 to 1) the helicopter needs before it lifts off. */
	public static final float LIFT_ROTOR = 0.85F;
	private static final float SPOOL_UP = 0.02F;
	private static final float SPOOL_DOWN = 0.012F;
	/** Ramming something faster than this destroys the helicopter. */
	private static final double CRASH_SPEED = 0.65;

	private static final int GUN_COOLDOWN = 3;
	private static final int SECONDARY_COOLDOWN = 7;
	private static final float GUN_DAMAGE = 5.5F;
	private static final double GUN_RANGE = 220.0;
	private static final double MISSILE_RANGE = 220.0;
	private static final double MISSILE_MIN_RANGE = 24.0;
	/** Cone around the line of sight in which a guided missile finds its target, in degrees. */
	private static final double MISSILE_CONE = 7.0;
	private static final double AIM_RANGE = 450.0;

	/** Point the renderer pitches and rolls the model around (+X left, +Y up, +Z forward). */
	public static final Vec3 MODEL_PIVOT = new Vec3(0.0, 1.2, 0.0);
	/** Eyes of the pilot (rear cockpit) and the gunner (front cockpit) at level flight, just above the canopy. */
	private static final Vec3[] SEAT_EYES = {
		new Vec3(0.0, 1.95, 0.1),
		new Vec3(0.0, 1.7, 1.65),
	};
	/** Muzzle of the chin cannon, and the front of the left rocket pod (mirrored to the right pod). */
	private static final Vec3 GUN_MUZZLE = new Vec3(0.0, 0.58, 3.45);
	private static final Vec3 POD_MUZZLE = new Vec3(1.65, 0.75, 1.95);
	/** How far each seat may traverse the cannon and the pods, relative to the nose: yaw both ways, pitch up and down. */
	private static final float[] MAX_YAW = {32.0F, 100.0F};
	private static final float MAX_PITCH_UP = 12.0F;
	private static final float MAX_PITCH_DOWN = 70.0F;

	private static final EntityDataAccessor<Integer> DATA_SEAT_0 = SynchedEntityData.defineId(AttackHelicopterEntity.class, EntityDataSerializers.INT);
	private static final EntityDataAccessor<Integer> DATA_SEAT_1 = SynchedEntityData.defineId(AttackHelicopterEntity.class, EntityDataSerializers.INT);
	private static final EntityDataAccessor<Integer> DATA_ROCKETS = SynchedEntityData.defineId(AttackHelicopterEntity.class, EntityDataSerializers.INT);
	private static final EntityDataAccessor<Integer> DATA_MISSILES = SynchedEntityData.defineId(AttackHelicopterEntity.class, EntityDataSerializers.INT);
	private static final EntityDataAccessor<Integer> DATA_WEAPON = SynchedEntityData.defineId(AttackHelicopterEntity.class, EntityDataSerializers.INT);
	private static final EntityDataAccessor<Float> DATA_ROTOR = SynchedEntityData.defineId(AttackHelicopterEntity.class, EntityDataSerializers.FLOAT);
	private static final EntityDataAccessor<Float> DATA_SPEED = SynchedEntityData.defineId(AttackHelicopterEntity.class, EntityDataSerializers.FLOAT);
	private static final EntityDataAccessor<Float> DATA_ROLL = SynchedEntityData.defineId(AttackHelicopterEntity.class, EntityDataSerializers.FLOAT);
	@SuppressWarnings("unchecked")
	private static final EntityDataAccessor<Integer>[] DATA_SEAT = new EntityDataAccessor[] {DATA_SEAT_0, DATA_SEAT_1};

	/** Set by the client: starts the rotor sound for a helicopter. */
	public static java.util.function.@Nullable Consumer<AttackHelicopterEntity> clientSoundStarter;

	// server state
	private int preferredSeat = -1;
	private int gunCooldown;
	private int secondaryCooldown;
	private int flareCooldown;
	private int launchGrace;
	private boolean rightPod;

	// client visuals
	public float rollO;
	public float rollC;
	public float rotorAngle;
	public float rotorAngleO;
	public boolean soundPlaying;

	public AttackHelicopterEntity(EntityType<? extends AttackHelicopterEntity> type, Level level) {
		super(type, level);
		this.setPersistenceRequired();
		this.setNoGravity(true);
		// the vanilla look control levels a mob's pitch every tick, which would keep the nose from ever tilting
		this.lookControl = new LookControl(this) {
			@Override
			protected boolean resetXRotOnTick() {
				return false;
			}
		};
	}

	public static AttributeSupplier.Builder createAttributes() {
		return Mob.createMobAttributes()
			.add(Attributes.MAX_HEALTH, 120.0)
			.add(Attributes.ARMOR, 6.0)
			.add(Attributes.MOVEMENT_SPEED, 0.1)
			.add(Attributes.KNOCKBACK_RESISTANCE, 1.0)
			.add(Attributes.EXPLOSION_KNOCKBACK_RESISTANCE, 1.0)
			.add(Attributes.STEP_HEIGHT, 0.6)
			.add(Attributes.CAMERA_DISTANCE, 14.0);
	}

	@Override
	protected void defineSynchedData(SynchedEntityData.Builder builder) {
		super.defineSynchedData(builder);
		for (EntityDataAccessor<Integer> seat : DATA_SEAT) {
			builder.define(seat, -1);
		}
		builder.define(DATA_ROCKETS, 0);
		builder.define(DATA_MISSILES, 0);
		builder.define(DATA_WEAPON, WEAPON_ROCKETS);
		builder.define(DATA_ROTOR, 0.0F);
		builder.define(DATA_SPEED, 0.0F);
		builder.define(DATA_ROLL, 0.0F);
	}

	// ------------------------------------------------------------------ synced state

	public int rockets() {
		return this.entityData.get(DATA_ROCKETS);
	}

	public int missiles() {
		return this.entityData.get(DATA_MISSILES);
	}

	/** The weapon the secondary button fires: {@link #WEAPON_ROCKETS} or {@link #WEAPON_MISSILES}. */
	public int weapon() {
		return this.entityData.get(DATA_WEAPON);
	}

	/** Rotor speed from 0 (stopped) to 1 (flight). */
	public float rotor() {
		return this.entityData.get(DATA_ROTOR);
	}

	public float shownSpeed() {
		return this.entityData.get(DATA_SPEED);
	}

	public float roll() {
		return this.entityData.get(DATA_ROLL);
	}

	/** Ticks the rocket pods and missile rails need between two shots, for the HUD's reload bar. */
	public static int secondaryCooldownTicks() {
		return SECONDARY_COOLDOWN;
	}

	/**
	 * What the helicopter carries. A carrier keeps this for every aircraft in its hangar (see
	 * {@link FighterJetEntity.Loadout}): rockets in {@code rockets}, guided missiles in {@code missiles}.
	 */
	public FighterJetEntity.Loadout loadout() {
		return new FighterJetEntity.Loadout(rockets(), 0, missiles(), weapon());
	}

	/** Puts a loadout on the pods and rails (limits apply, so an odd value from a save cannot overload it). */
	public void setLoadout(FighterJetEntity.Loadout loadout) {
		this.entityData.set(DATA_ROCKETS, Mth.clamp(loadout.rockets(), 0, MAX_ROCKETS));
		this.entityData.set(DATA_MISSILES, Mth.clamp(loadout.missiles(), 0, MAX_MISSILES));
		this.entityData.set(DATA_WEAPON, loadout.weapon() == WEAPON_MISSILES ? WEAPON_MISSILES : WEAPON_ROCKETS);
	}

	/** Server: the engine is already running (a launch from the carrier's deck), so the helicopter can lift off at once. */
	public void startEngine() {
		this.entityData.set(DATA_ROTOR, 1.0F);
	}

	/** Server: the helicopter's velocity in blocks per tick. */
	public Vec3 velocity() {
		return this.getDeltaMovement();
	}

	// ------------------------------------------------------------------ seats

	public int seatOf(Entity passenger) {
		int id = passenger.getId();
		for (int i = 0; i < SEATS; i++) {
			if (this.entityData.get(DATA_SEAT[i]) == id) {
				return i;
			}
		}
		return -1;
	}

	public @Nullable Entity occupant(int seat) {
		int id = this.entityData.get(DATA_SEAT[seat]);
		if (id < 0) {
			return null;
		}
		for (Entity e : this.getPassengers()) {
			if (e.getId() == id) {
				return e;
			}
		}
		return null;
	}

	/** The pilot, if there is one at the controls. */
	public @Nullable ServerPlayer pilot() {
		return occupant(SEAT_PILOT) instanceof ServerPlayer p ? p : null;
	}

	private int firstFreeSeat() {
		for (int i = 0; i < SEATS; i++) {
			if (occupant(i) == null) {
				return i;
			}
		}
		return -1;
	}

	@Override
	protected boolean canAddPassenger(Entity passenger) {
		return this.getPassengers().size() < SEATS;
	}

	@Override
	protected void addPassenger(Entity passenger) {
		super.addPassenger(passenger);
		if (!this.level().isClientSide()) {
			int seat = preferredSeat >= 0 && occupant(preferredSeat) == null ? preferredSeat : firstFreeSeat();
			preferredSeat = -1;
			if (seat >= 0) {
				this.entityData.set(DATA_SEAT[seat], passenger.getId());
			}
		}
	}

	@Override
	protected void removePassenger(Entity passenger) {
		int seat = seatOf(passenger);
		super.removePassenger(passenger);
		if (!(this.level() instanceof ServerLevel) || this.isRemoved()) {
			return;
		}
		if (seat >= 0) {
			this.entityData.set(DATA_SEAT[seat], -1);
		}
		if (passenger instanceof Player p && airborne()) {
			// bail out with a parachute
			p.addEffect(new MobEffectInstance(MobEffects.SLOW_FALLING, 600, 0));
			p.setDeltaMovement(p.getDeltaMovement().add(0, 0.5, 0));
			p.needsSync = true;
			this.playSound(SoundEvents.FIREWORK_ROCKET_LAUNCH, 2.0F, 0.6F);
		}
	}

	/** Server: move a crew member to the other seat, if it is free. */
	private void switchSeat(ServerPlayer player) {
		int current = seatOf(player);
		if (current < 0) {
			return;
		}
		int next = (current + 1) % SEATS;
		if (occupant(next) != null) {
			player.sendOverlayMessage(Component.translatable("message.militarymod.heli_no_seat").withStyle(ChatFormatting.RED));
			return;
		}
		this.entityData.set(DATA_SEAT[current], -1);
		this.entityData.set(DATA_SEAT[next], player.getId());
		player.sendOverlayMessage(Component.translatable("message.militarymod.heli_seat",
			Component.translatable("helicopter.militarymod.seat." + next)).withStyle(ChatFormatting.YELLOW));
		if (current == SEAT_PILOT && airborne()) {
			player.sendSystemMessage(Component.translatable("message.militarymod.heli_hover_took_over").withStyle(ChatFormatting.AQUA));
		}
		this.playSound(SoundEvents.ARMOR_EQUIP_IRON.value(), 0.6F, 1.0F);
	}

	@Override
	public @Nullable LivingEntity getControllingPassenger() {
		// the server flies the helicopter, no client controls it directly
		return null;
	}

	@Override
	protected Vec3 getPassengerAttachmentPoint(Entity passenger, EntityDimensions dimensions, float scale) {
		int seat = seatOf(passenger);
		if (seat < 0) {
			seat = Mth.clamp(this.getPassengers().indexOf(passenger), 0, SEATS - 1);
		}
		// keep every crew member's eye at the same spot above the canopy however the helicopter is pitched and rolled
		Vec3 eye = SEAT_EYES[seat].subtract(MODEL_PIVOT)
			.zRot(roll() * Mth.DEG_TO_RAD)
			.xRot(-this.getXRot() * Mth.DEG_TO_RAD)
			.add(MODEL_PIVOT);
		double eyeAboveSeat = passenger.getEyeHeight() - passenger.getVehicleAttachmentPoint(this).y;
		return eye.subtract(0.0, eyeAboveSeat, 0.0).yRot(-this.getYRot() * Mth.DEG_TO_RAD);
	}

	/** A point given in the helicopter's frame (+X left, +Y up, +Z forward), pitched, rolled and turned into the world. */
	public Vec3 toWorld(Vec3 local) {
		Vec3 rotated = local.subtract(MODEL_PIVOT)
			.zRot(roll() * Mth.DEG_TO_RAD)
			.xRot(-this.getXRot() * Mth.DEG_TO_RAD)
			.add(MODEL_PIVOT);
		return this.position().add(rotated.yRot(-this.getYRot() * Mth.DEG_TO_RAD));
	}

	@Override
	public Vec3 getDismountLocationForPassenger(LivingEntity passenger) {
		// out of the side door, well clear of the rotor mast
		double side = seatOf(passenger) == SEAT_GUNNER ? -2.3 : 2.3;
		Vec3 offset = new Vec3(side, 0, 0.4).yRot(-this.getYRot() * Mth.DEG_TO_RAD);
		return this.position().add(offset);
	}

	@Override
	public boolean isFlyingVehicle() {
		return true;
	}

	/** True when nothing solid is within four blocks below. */
	private boolean airborne() {
		return !this.onGround() && !groundBelow(4);
	}

	private boolean groundBelow(int blocks) {
		BlockPos p = this.blockPosition();
		for (int i = 0; i <= blocks; i++) {
			if (!this.level().getBlockState(p.below(i)).getCollisionShape(this.level(), p.below(i)).isEmpty()) {
				return true;
			}
		}
		return false;
	}

	// ------------------------------------------------------------------ interaction

	@Override
	protected InteractionResult mobInteract(Player player, InteractionHand hand) {
		ItemStack held = player.getItemInHand(hand);
		if (held.is(ModItems.ROCKET) || held.is(ModItems.GUIDED_MISSILE)) {
			if (!this.level().isClientSide()) {
				boolean rockets = held.is(ModItems.ROCKET);
				EntityDataAccessor<Integer> data = rockets ? DATA_ROCKETS : DATA_MISSILES;
				int cap = rockets ? MAX_ROCKETS : MAX_MISSILES;
				int taken = Math.min(held.getCount(), cap - this.entityData.get(data));
				if (taken > 0) {
					this.entityData.set(data, this.entityData.get(data) + taken);
					if (!player.getAbilities().instabuild) {
						held.shrink(taken);
					}
					this.playSound(SoundEvents.IRON_DOOR_CLOSE, 1.0F, 1.3F);
				}
				player.sendOverlayMessage(Component.translatable("message.militarymod.heli_stores", rockets(), MAX_ROCKETS, missiles(), MAX_MISSILES)
					.withStyle(ChatFormatting.GREEN));
			}
			return InteractionResult.SUCCESS;
		}
		if (held.is(Items.IRON_BLOCK) && this.getHealth() < this.getMaxHealth()) {
			if (!this.level().isClientSide()) {
				this.heal(25.0F);
				held.consume(1, player);
				this.playSound(SoundEvents.ANVIL_USE, 0.8F, 1.1F);
			}
			return InteractionResult.SUCCESS;
		}
		if (player.isSecondaryUseActive() && held.isEmpty() && this.getPassengers().isEmpty()) {
			if (this.level() instanceof ServerLevel level) {
				if (this.getHealth() >= this.getMaxHealth() * 0.5F) {
					give(player, level, new ItemStack(ModItems.ATTACK_HELICOPTER));
					give(player, level, ModItems.ROCKET, rockets());
					give(player, level, ModItems.GUIDED_MISSILE, missiles());
					this.discard();
				} else {
					player.sendOverlayMessage(Component.translatable("message.militarymod.heli_too_damaged").withStyle(ChatFormatting.RED));
				}
			}
			return InteractionResult.SUCCESS;
		}
		if (!player.isSecondaryUseActive() && this.getPassengers().size() < SEATS && !player.isPassenger()) {
			if (!this.level().isClientSide()) {
				preferredSeat = occupant(SEAT_PILOT) == null ? SEAT_PILOT : -1;
				player.startRiding(this);
				int seatNow = seatOf(player);
				if (seatNow >= 0) {
					player.sendOverlayMessage(Component.translatable("message.militarymod.heli_seat",
						Component.translatable("helicopter.militarymod.seat." + seatNow)).withStyle(ChatFormatting.YELLOW));
				}
			}
			return InteractionResult.SUCCESS;
		}
		return super.mobInteract(player, hand);
	}

	private static void give(Player player, ServerLevel level, Item item, int count) {
		while (count > 0) {
			int n = Math.min(count, item.getDefaultMaxStackSize());
			give(player, level, new ItemStack(item, n));
			count -= n;
		}
	}

	private static void give(Player player, ServerLevel level, ItemStack stack) {
		if (!stack.isEmpty() && !player.getInventory().add(stack)) {
			player.spawnAtLocation(level, stack);
		}
	}

	// ------------------------------------------------------------------ flight (server)

	@Override
	public void travel(Vec3 input) {
		if (!(this.level() instanceof ServerLevel level)) {
			return;
		}
		boolean ground = this.onGround();
		ServerPlayer pilot = pilot();
		boolean crewed = !this.getPassengers().isEmpty();

		// engine and rotor: it runs while somebody is on board, and winds down on the ground without a crew
		float rotor = rotor();
		if (crewed) {
			rotor = Math.min(1.0F, rotor + SPOOL_UP);
		} else if (ground) {
			rotor = Math.max(0.0F, rotor - SPOOL_DOWN);
		} else {
			rotor = Math.max(0.55F, rotor - SPOOL_DOWN); // autorotation
		}
		this.entityData.set(DATA_ROTOR, rotor);
		boolean lift = rotor >= LIFT_ROTOR;

		// heading: the pilot turns the helicopter towards where he looks
		float yaw = this.getYRot();
		float dYaw = 0.0F;
		Input keys = pilot != null ? pilot.getLastClientInput() : Input.EMPTY;
		if (pilot != null && lift) {
			float rate = ground ? 3.0F : 4.5F;
			dYaw = Mth.clamp(Mth.wrapDegrees(pilot.getYRot() - yaw), -rate, rate);
			yaw += dYaw;
		}
		this.setYRot(yaw);
		this.yBodyRot = this.yHeadRot = yaw;

		// the velocity we want in the helicopter's frame: x to the left, z forwards
		double forward = (keys.forward() ? 1.0 : 0.0) - (keys.backward() ? 0.45 : 0.0);
		double strafe = (keys.left() ? 1.0 : 0.0) - (keys.right() ? 1.0 : 0.0);
		Vec3 wanted = new Vec3(strafe * MAX_SPEED * 0.45, 0.0, forward * MAX_SPEED).yRot(-yaw * Mth.DEG_TO_RAD);
		if (!lift) {
			wanted = Vec3.ZERO;
		}
		Vec3 v = this.getDeltaMovement();
		boolean steering = forward != 0.0 || strafe != 0.0;
		double response = steering ? 0.06 : (crewed ? 0.05 : 0.02);
		double vx = v.x + (wanted.x - v.x) * response;
		double vz = v.z + (wanted.z - v.z) * response;

		// vertical: Space climbs, Ctrl descends, otherwise it holds its altitude
		double vyWanted;
		if (!crewed) {
			vyWanted = ground ? -0.05 : -0.2;
		} else if (!lift) {
			vyWanted = ground ? -0.05 : -0.3;
		} else if (keys.jump() && this.getY() < level.getMaxY() - 6) {
			vyWanted = CLIMB_SPEED;
		} else if (keys.sprint()) {
			vyWanted = -DESCENT_SPEED;
		} else {
			vyWanted = ground ? -0.05 : 0.0;
		}
		double vy = v.y + (vyWanted - v.y) * 0.12;

		Vec3 motion = new Vec3(vx, vy, vz);
		double speedBefore = Math.sqrt(vx * vx + vz * vz);
		this.setDeltaMovement(motion);
		this.move(MoverType.SELF, motion);
		Vec3 actual = this.getDeltaMovement();

		boolean wall = this.horizontalCollision && !this.minorHorizontalCollision && speedBefore > CRASH_SPEED;
		// a splash-down with the skids in the water is fine, the fuselage a block deep is not
		boolean ditched = this.isInWater() && this.getFluidHeight(net.minecraft.tags.FluidTags.WATER) > 1.0;
		if (wall || ditched) {
			crash(level);
			return;
		}
		this.resetFallDistance();
		this.setDeltaMovement(actual);

		// the fuselage leans into the flight direction and banks into turns and sidesteps
		Vec3 local = actual.yRot(yaw * Mth.DEG_TO_RAD);
		float wantedPitch = (float) Mth.clamp(local.z / MAX_SPEED * 16.0, -9.0, 18.0);
		this.setXRot(this.getXRot() + (wantedPitch - this.getXRot()) * 0.1F);
		float roll = roll();
		float wantedRoll = (float) Mth.clamp(local.x / MAX_SPEED * 24.0, -14.0, 14.0) + Mth.clamp(-dYaw * 3.0F, -12.0F, 12.0F);
		roll += (wantedRoll - roll) * 0.12F;
		this.entityData.set(DATA_ROLL, roll);
		this.entityData.set(DATA_SPEED, (float) Math.sqrt(actual.x * actual.x + actual.z * actual.z));
	}

	@Override
	public boolean causeFallDamage(double fallDistance, float damageModifier, DamageSource damageSource) {
		return false;
	}

	/** Server: crash, explode, throw the crew out. */
	public void crash(ServerLevel level) {
		if (this.isRemoved()) {
			return;
		}
		Vec3 p = this.position();
		this.ejectPassengers();
		this.discard();
		level.explode(this, p.x, p.y + 1.2, p.z, 4.5F, true, Level.ExplosionInteraction.TNT);
		level.sendParticles(ParticleTypes.EXPLOSION_EMITTER, p.x, p.y + 1.2, p.z, 3, 2.0, 0.8, 2.0, 0);
		level.sendParticles(ParticleTypes.LARGE_SMOKE, p.x, p.y + 1.2, p.z, 60, 3.0, 1.5, 3.0, 0.05);
	}

	// ------------------------------------------------------------------ crew actions (server)

	public void control(ServerPlayer player, int action) {
		if (!(this.level() instanceof ServerLevel level) || player.getVehicle() != this) {
			return;
		}
		switch (action) {
			case ACTION_SEAT -> switchSeat(player);
			case ACTION_SWITCH -> {
				int w = weapon() == WEAPON_ROCKETS ? WEAPON_MISSILES : WEAPON_ROCKETS;
				this.entityData.set(DATA_WEAPON, w);
				player.sendOverlayMessage(Component.translatable("message.militarymod.heli_weapon." + w).withStyle(ChatFormatting.YELLOW));
				this.playSound(SoundEvents.LEVER_CLICK, 0.8F, 1.4F);
			}
			case ACTION_FLARES -> {
				if (flareCooldown <= 0) {
					flareCooldown = Flares.COOLDOWN;
					// small and agile: flares work better than on the gunship
					Flares.release(level, this, 0.6F);
				}
			}
			default -> {
			}
		}
	}

	/**
	 * Server: a crew member pulls a trigger. {@code yaw} and {@code pitch} are his view, {@code target} the point his
	 * crosshair rests on (null for the sky), so the shot goes where he sees it even though his client shows the
	 * helicopter a few ticks behind the server. Both seats can fire both weapon groups; the weapons only traverse within
	 * the limits of {@link #MAX_YAW} and the pitch limits.
	 */
	public void fire(ServerPlayer player, int action, float yaw, float pitch, @Nullable Vec3 target) {
		if (!(this.level() instanceof ServerLevel level) || player.getVehicle() != this) {
			return;
		}
		int seat = seatOf(player);
		if (seat < 0) {
			return;
		}
		if (action == FIRE_GUN) {
			fireGun(level, player, seat, yaw, pitch, target);
		} else if (action == FIRE_SECONDARY) {
			if (weapon() == WEAPON_MISSILES) {
				fireMissile(level, player, seat, yaw, pitch, target);
			} else {
				fireRocket(level, player, seat, yaw, pitch, target);
			}
		}
	}

	/** The direction a weapon at {@code muzzle} fires when its operator looks along {@code yaw/pitch} at {@code target}. */
	private Vec3 aim(ServerPlayer player, int seat, Vec3 muzzle, float yaw, float pitch, @Nullable Vec3 target) {
		Vec3 eye = player.getEyePosition();
		if (target != null && (!Double.isFinite(target.x) || !Double.isFinite(target.y) || !Double.isFinite(target.z)
			|| target.distanceToSqr(eye) > AIM_RANGE * AIM_RANGE || target.distanceToSqr(muzzle) < 4.0)) {
			target = null;
		}
		Vec3 wanted = target != null ? target.subtract(muzzle).normalize() : Vec3.directionFromRotation(pitch, yaw);
		float aimYaw = (float) (Mth.atan2(wanted.z, wanted.x) * Mth.RAD_TO_DEG) - 90.0F;
		float aimPitch = (float) -(Mth.atan2(wanted.y, wanted.horizontalDistance()) * Mth.RAD_TO_DEG);
		float relative = Mth.clamp(Mth.wrapDegrees(aimYaw - this.getYRot()), -MAX_YAW[seat], MAX_YAW[seat]);
		float limitedPitch = Mth.clamp(aimPitch, -MAX_PITCH_UP, MAX_PITCH_DOWN);
		return Vec3.directionFromRotation(limitedPitch, this.getYRot() + relative);
	}

	private boolean useRound(ServerPlayer player) {
		return player.getAbilities().instabuild || AmmoHelper.take(player, ModItems.BULLET_50BMG, 1) >= 1;
	}

	private void fireGun(ServerLevel level, ServerPlayer player, int seat, float yaw, float pitch, @Nullable Vec3 target) {
		if (gunCooldown > 0) {
			return;
		}
		gunCooldown = GUN_COOLDOWN;
		if (!useRound(player)) {
			gunCooldown = 10;
			player.sendOverlayMessage(Component.translatable("message.militarymod.no_ammo", ModItems.BULLET_50BMG.getDefaultInstance().getHoverName())
				.withStyle(ChatFormatting.RED));
			return;
		}
		Vec3 from = toWorld(GUN_MUZZLE);
		Vec3 look = aim(player, seat, from, yaw, pitch, target);
		double spread = Math.toRadians(0.7);
		Vec3 dir = look.add(this.random.nextGaussian() * spread, this.random.nextGaussian() * spread, this.random.nextGaussian() * spread).normalize();
		Vec3 to = from.add(dir.scale(GUN_RANGE));
		BlockHitResult blockHit = level.clip(new ClipContext(from, to, ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, this));
		if (blockHit.getType() != HitResult.Type.MISS) {
			to = blockHit.getLocation();
		}
		EntityHitResult entityHit = ProjectileUtil.getEntityHitResult(level, this, from, to, new AABB(from, to).inflate(1.0),
			e -> e.getRootVehicle() != this && e.isPickable() && !e.isSpectator(), 0.3F);
		Vec3 end = to;
		if (entityHit != null) {
			end = entityHit.getLocation();
			Entity victim = entityHit.getEntity();
			Hits.clearPause(victim);
			victim.hurtServer(level, ModDamageTypes.bullet(level, player), GUN_DAMAGE);
		}
		if (entityHit != null || blockHit.getType() != HitResult.Type.MISS) {
			level.sendParticles(ParticleTypes.EXPLOSION, end.x, end.y, end.z, 1, 0.1, 0.1, 0.1, 0);
			level.sendParticles(ParticleTypes.LARGE_SMOKE, end.x, end.y, end.z, 2, 0.2, 0.2, 0.2, 0.01);
		}
		double len = end.distanceTo(from);
		for (double d = 1.5; d < len; d += 5.0) {
			Vec3 p = from.add(dir.scale(d));
			level.sendParticles(ParticleTypes.ELECTRIC_SPARK, true, false, p.x, p.y, p.z, 1, 0, 0, 0, 0);
		}
		level.sendParticles(ParticleTypes.FLAME, from.x, from.y, from.z, 1, 0.05, 0.05, 0.05, 0.01);
		if (this.tickCount % 2 == 0) {
			level.playSound(null, from.x, from.y, from.z, SoundEvents.FIREWORK_ROCKET_BLAST, SoundSource.PLAYERS, 1.2F, 1.7F);
		}
		if (this.tickCount % 4 == 0) {
			level.playSound(null, end.x, end.y, end.z, SoundEvents.GENERIC_EXPLODE, SoundSource.PLAYERS, 0.4F, 1.9F);
		}
	}

	/** Muzzle of the next pod: the two pods fire in turn. */
	private Vec3 nextPod() {
		rightPod = !rightPod;
		return toWorld(rightPod ? new Vec3(-POD_MUZZLE.x, POD_MUZZLE.y, POD_MUZZLE.z) : POD_MUZZLE);
	}

	private void fireRocket(ServerLevel level, ServerPlayer player, int seat, float yaw, float pitch, @Nullable Vec3 target) {
		if (secondaryCooldown > 0) {
			return;
		}
		secondaryCooldown = SECONDARY_COOLDOWN;
		if (!player.getAbilities().instabuild && rockets() <= 0) {
			player.sendOverlayMessage(Component.translatable("message.militarymod.heli_empty.0").withStyle(ChatFormatting.RED));
			secondaryCooldown = 12;
			return;
		}
		if (!player.getAbilities().instabuild) {
			this.entityData.set(DATA_ROCKETS, rockets() - 1);
		}
		Vec3 pos = nextPod();
		Vec3 dir = aim(player, seat, pos, yaw, pitch, target);
		double spread = Math.toRadians(0.9);
		dir = dir.add(this.random.nextGaussian() * spread, this.random.nextGaussian() * spread, this.random.nextGaussian() * spread).normalize();
		ExplosiveProjectile rocket = ExplosiveProjectile.create(ModEntities.ROCKET, level, ExplosiveProjectile.Kind.ROCKET, player, pos);
		rocket.setDeltaMovement(dir.scale(3.0).add(this.getDeltaMovement()));
		level.addFreshEntity(rocket);
		level.playSound(null, pos.x, pos.y, pos.z, SoundEvents.FIREWORK_ROCKET_LAUNCH, SoundSource.PLAYERS, 2.0F, 0.6F);
		level.sendParticles(ParticleTypes.LARGE_SMOKE, pos.x, pos.y, pos.z, 6, 0.2, 0.2, 0.2, 0.02);
	}

	private void fireMissile(ServerLevel level, ServerPlayer player, int seat, float yaw, float pitch, @Nullable Vec3 target) {
		if (secondaryCooldown > 0) {
			return;
		}
		secondaryCooldown = SECONDARY_COOLDOWN + 8;
		if (!player.getAbilities().instabuild && missiles() <= 0) {
			player.sendOverlayMessage(Component.translatable("message.militarymod.heli_empty.1").withStyle(ChatFormatting.RED));
			secondaryCooldown = 12;
			return;
		}
		Vec3 pos = nextPod();
		Vec3 dir = aim(player, seat, pos, yaw, pitch, target);
		Entity lock = findMissileTarget(level, player, pos, dir);
		if (!player.getAbilities().instabuild) {
			this.entityData.set(DATA_MISSILES, missiles() - 1);
		}
		ExplosiveProjectile missile = ExplosiveProjectile.create(ModEntities.GUIDED_MISSILE, level, ExplosiveProjectile.Kind.GUIDED_MISSILE, player, pos);
		// like the shoulder launcher: it climbs a little first and then homes in on the target
		missile.setDeltaMovement(dir.add(0, lock != null ? 0.3 : 0.0, 0).normalize().scale(1.6).add(this.getDeltaMovement().scale(0.5)));
		if (lock != null) {
			missile.setTarget(lock, 1.9);
		}
		level.addFreshEntity(missile);
		level.playSound(null, pos.x, pos.y, pos.z, SoundEvents.FIREWORK_ROCKET_LAUNCH, SoundSource.PLAYERS, 2.5F, 0.5F);
		level.playSound(null, pos.x, pos.y, pos.z, SoundEvents.GENERIC_EXPLODE, SoundSource.PLAYERS, 0.6F, 1.5F);
		level.sendParticles(ParticleTypes.LARGE_SMOKE, pos.x, pos.y, pos.z, 8, 0.25, 0.25, 0.25, 0.03);
		player.sendOverlayMessage(lock != null
			? Component.translatable("message.militarymod.heli_missile_locked", lock.getDisplayName(), missiles()).withStyle(ChatFormatting.RED)
			: Component.translatable("message.militarymod.heli_missile_unguided", missiles()).withStyle(ChatFormatting.YELLOW));
	}

	/** The creature or vehicle closest to the line of fire inside a narrow cone, in sight and not on board. */
	private @Nullable Entity findMissileTarget(ServerLevel level, ServerPlayer shooter, Vec3 from, Vec3 dir) {
		AABB box = new AABB(from, from.add(dir.scale(MISSILE_RANGE))).inflate(MISSILE_RANGE * Math.tan(Math.toRadians(MISSILE_CONE)) + 4.0);
		Entity best = null;
		double bestCos = Math.cos(Math.toRadians(MISSILE_CONE));
		List<Entity> candidates = level.getEntities(this, box, e -> e instanceof LivingEntity && e.isAlive() && !e.isSpectator()
			&& e.getRootVehicle() != this);
		for (Entity e : candidates) {
			Vec3 to = e.getBoundingBox().getCenter().subtract(from);
			double dist = to.length();
			if (dist > MISSILE_RANGE || dist < MISSILE_MIN_RANGE) {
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

	// ------------------------------------------------------------------ ticking

	@Override
	public void tick() {
		super.tick();
		this.yBodyRot = this.yHeadRot = this.getYRot();
		if (this.level() instanceof ServerLevel) {
			if (gunCooldown > 0) {
				gunCooldown--;
			}
			if (secondaryCooldown > 0) {
				secondaryCooldown--;
			}
			if (flareCooldown > 0) {
				flareCooldown--;
			}
			// release seats whose occupant is gone (died, disconnected)
			for (int i = 0; i < SEATS; i++) {
				if (this.entityData.get(DATA_SEAT[i]) >= 0 && occupant(i) == null) {
					this.entityData.set(DATA_SEAT[i], -1);
				}
			}
		} else {
			rollO = rollC;
			rollC = roll();
			rotorAngleO = rotorAngle;
			float rotor = rotor();
			rotorAngle += rotor * 48.0F;
			if (rotor > 0.05F && !soundPlaying && clientSoundStarter != null) {
				soundPlaying = true;
				clientSoundStarter.accept(this);
			}
			if (rotor > 0.7F) {
				downwash();
			}
		}
	}

	/** Client: the rotor blows dust and leaves off the ground when the helicopter is low. */
	private void downwash() {
		if (this.tickCount % 2 != 0) {
			return;
		}
		BlockPos p = this.blockPosition();
		for (int i = 0; i <= 8; i++) {
			BlockPos below = p.below(i);
			if (!this.level().getBlockState(below).getCollisionShape(this.level(), below).isEmpty()) {
				double y = below.getY() + 1.05;
				for (int k = 0; k < 3; k++) {
					double angle = this.random.nextDouble() * Math.PI * 2.0;
					double radius = 1.0 + this.random.nextDouble() * 4.0;
					this.level().addParticle(ParticleTypes.CLOUD, this.getX() + Math.cos(angle) * radius, y, this.getZ() + Math.sin(angle) * radius,
						Math.cos(angle) * 0.25, 0.02, Math.sin(angle) * 0.25);
				}
				return;
			}
		}
	}

	// ------------------------------------------------------------------ misc behaviour

	@Override
	public boolean hurtServer(ServerLevel level, DamageSource source, float damage) {
		if (source.is(ModDamageTypes.BULLET)) {
			damage *= 0.6F; // light armour: bullets still hurt, but less than missiles (the gunship takes 30 %)
		}
		if (source.getEntity() != null && source.getEntity().getRootVehicle() == this) {
			return false; // the crew cannot shoot their own helicopter
		}
		return super.hurtServer(level, source, damage);
	}

	@Override
	public void die(DamageSource source) {
		super.die(source);
		if (this.level() instanceof ServerLevel) {
			this.ejectPassengers();
			this.level().explode(this, this.getX(), this.getY() + 1.2, this.getZ(), 3.5F, true, Level.ExplosionInteraction.NONE);
		}
	}

	@Override
	protected void addAdditionalSaveData(ValueOutput output) {
		super.addAdditionalSaveData(output);
		output.putInt("Rockets", rockets());
		output.putInt("Missiles", missiles());
		output.putInt("Weapon", weapon());
	}

	@Override
	protected void readAdditionalSaveData(ValueInput input) {
		super.readAdditionalSaveData(input);
		this.entityData.set(DATA_ROCKETS, Mth.clamp(input.getIntOr("Rockets", 0), 0, MAX_ROCKETS));
		this.entityData.set(DATA_MISSILES, Mth.clamp(input.getIntOr("Missiles", 0), 0, MAX_MISSILES));
		this.entityData.set(DATA_WEAPON, input.getIntOr("Weapon", WEAPON_ROCKETS) == WEAPON_MISSILES ? WEAPON_MISSILES : WEAPON_ROCKETS);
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
