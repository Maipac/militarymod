package de.militarymod.entity;

import de.militarymod.ModDamageTypes;
import de.militarymod.item.AmmoHelper;
import de.militarymod.item.ModItems;
import de.militarymod.team.Team;
import de.militarymod.team.Teams;
import java.util.List;
import java.util.UUID;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.UUIDUtil;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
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
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;
import net.minecraft.world.phys.Vec3;
import org.jspecify.annotations.Nullable;

/**
 * Base of the convoy vehicles: drivable ground vehicles that carry one job each (missile defence, air defence,
 * artillery, troop transport, radar, reconnaissance). The first passenger drives (W/S, A/D); every other seat is
 * a crew seat. Left click, right click and the mode key are passed on to {@link #onPrimary}, {@link #onSecondary}
 * and {@link #onMode} together with the seat of the player.
 *
 * <p>Local coordinates of a vehicle: x = left, y = up, z = forward.
 */
public abstract class ConvoyVehicleEntity extends Mob implements Crewed {
	public static final int ACTION_PRIMARY = 0;
	public static final int ACTION_SECONDARY = 1;
	public static final int ACTION_MODE = 2;
	/** Range limit of the roof machine gun and how far its tracer is drawn. */
	private static final double MG_RANGE = 90.0;
	private static final int MG_INTERVAL = 3;
	private static final float MG_DAMAGE = 5.0F;

	/** Loaded ammunition (interceptors, SAM missiles, shells). */
	protected static final EntityDataAccessor<Integer> DATA_AMMO = SynchedEntityData.defineId(ConvoyVehicleEntity.class, EntityDataSerializers.INT);
	/** Air-defence mode of the anti-air vehicle, deployment state of the radar vehicle. */
	protected static final EntityDataAccessor<Integer> DATA_MODE = SynchedEntityData.defineId(ConvoyVehicleEntity.class, EntityDataSerializers.INT);
	/** Remaining reload ticks, for the HUD. */
	protected static final EntityDataAccessor<Integer> DATA_COOLDOWN = SynchedEntityData.defineId(ConvoyVehicleEntity.class, EntityDataSerializers.INT);
	/** Entity the weapon is locked on, -1 for none. */
	protected static final EntityDataAccessor<Integer> DATA_TARGET = SynchedEntityData.defineId(ConvoyVehicleEntity.class, EntityDataSerializers.INT);
	/** Turret aim: absolute yaw, and the elevation above the horizon in degrees. */
	protected static final EntityDataAccessor<Float> DATA_AIM_YAW = SynchedEntityData.defineId(ConvoyVehicleEntity.class, EntityDataSerializers.FLOAT);
	protected static final EntityDataAccessor<Float> DATA_AIM_PITCH = SynchedEntityData.defineId(ConvoyVehicleEntity.class, EntityDataSerializers.FLOAT);
	protected static final EntityDataAccessor<Integer> DATA_RECOIL = SynchedEntityData.defineId(ConvoyVehicleEntity.class, EntityDataSerializers.INT);
	public static final int RECOIL_TICKS = 10;

	protected @Nullable UUID owner;
	protected int mgCooldown;
	private int engineSoundTimer;
	/** Autopilot of a vehicle on enemy patrol (soldiers ride in it); null for every vehicle that belongs to a player. */
	private @Nullable VehiclePatrol patrol;
	/** The wheel of a soldier who drives it for a player. */
	private final GroundDriver npcWheel = new GroundDriver();

	protected ConvoyVehicleEntity(EntityType<? extends ConvoyVehicleEntity> type, Level level) {
		super(type, level);
		this.setPersistenceRequired();
		this.moveControl = new VehiclePatrol.SteeringControl<>(this, patrolTurnRate());
	}

	protected static AttributeSupplier.Builder attributes(double health, double armor, double speed, double stepHeight) {
		return Mob.createMobAttributes()
			.add(Attributes.MAX_HEALTH, health)
			.add(Attributes.ARMOR, armor)
			.add(Attributes.ARMOR_TOUGHNESS, armor / 2.0)
			.add(Attributes.MOVEMENT_SPEED, speed)
			.add(Attributes.KNOCKBACK_RESISTANCE, 1.0)
			.add(Attributes.EXPLOSION_KNOCKBACK_RESISTANCE, 1.0)
			.add(Attributes.STEP_HEIGHT, stepHeight)
			.add(Attributes.SAFE_FALL_DISTANCE, 8.0);
	}

	@Override
	protected void defineSynchedData(SynchedEntityData.Builder builder) {
		super.defineSynchedData(builder);
		builder.define(DATA_AMMO, 0);
		builder.define(DATA_MODE, 0);
		builder.define(DATA_COOLDOWN, 0);
		builder.define(DATA_TARGET, -1);
		builder.define(DATA_AIM_YAW, 0.0F);
		builder.define(DATA_AIM_PITCH, 0.0F);
		builder.define(DATA_RECOIL, 0);
	}

	// ------------------------------------------------------------------ what a vehicle is

	/** The item the vehicle packs back into. */
	public abstract Item packItem();

	/** Translation key of the vehicle ("anti_air"), used for messages. */
	public abstract String key();

	public abstract int seatCount();

	/** Where a seat sits, in local coordinates (the passenger's vehicle attachment point is about 0.6 below its eyes). */
	public abstract Vec3 seatOffset(int seat);

	/** One line for the HUD of whoever sits in it. */
	public abstract Component statusLine();

	/** Seat that works the roof machine gun, -1 when there is none. */
	public int gunnerSeat() {
		return -1;
	}

	/** Whether left click does something in this seat (the client only sends it then). */
	public boolean usesPrimary(int seat) {
		return seat == gunnerSeat();
	}

	/** Whether right click does something in this seat; the client then keeps vanilla from also using the held item. */
	public boolean usesSecondary(int seat) {
		return false;
	}

	/** Whether the mode key does something. */
	public boolean usesMode() {
		return false;
	}

	/** Translation key of the line that tells the controls of the seat; the argument is the name of the mode key. */
	public String hintKey(int seat) {
		return "hud.militarymod.convoy.keys." + key() + (seat == 0 ? ".driver" : seat == gunnerSeat() ? ".gunner" : ".crew");
	}

	/** Muzzle of the roof machine gun in local coordinates. */
	protected Vec3 mgMuzzle() {
		return new Vec3(0.0, 2.0, 0.0);
	}

	/** Where the exhaust smoke comes out, in local coordinates. */
	protected Vec3 exhaustOffset() {
		return new Vec3(0.7, 1.0, -2.2);
	}

	/** How much of a bullet's damage gets through the armour. */
	protected float bulletFactor() {
		return 0.2F;
	}

	/** Half of a block per second of speed or so: whether the vehicle counts as standing. */
	public boolean standing() {
		return this.getDeltaMovement().horizontalDistanceSqr() < 0.0004;
	}

	// ------------------------------------------------------------------ state

	public @Nullable UUID owner() {
		return owner;
	}

	public void setOwner(@Nullable UUID owner) {
		this.owner = owner;
	}

	/** The team of whoever set the vehicle up. */
	public @Nullable Team team() {
		return owner != null && this.level().getServer() != null ? Teams.ofPlayer(this.level().getServer(), owner) : null;
	}

	public int ammo() {
		return this.entityData.get(DATA_AMMO);
	}

	protected void setAmmo(int ammo) {
		this.entityData.set(DATA_AMMO, ammo);
	}

	public int mode() {
		return this.entityData.get(DATA_MODE);
	}

	protected void setMode(int mode) {
		this.entityData.set(DATA_MODE, mode);
	}

	public int reload() {
		return this.entityData.get(DATA_COOLDOWN);
	}

	public int targetId() {
		return this.entityData.get(DATA_TARGET);
	}

	protected void setTargetId(int id) {
		if (targetId() != id) {
			this.entityData.set(DATA_TARGET, id);
		}
	}

	/** Absolute yaw the turret points to. */
	public float aimYaw() {
		return this.entityData.get(DATA_AIM_YAW);
	}

	/** Elevation of the weapon above the horizon in degrees. */
	public float aimPitch() {
		return this.entityData.get(DATA_AIM_PITCH);
	}

	protected void setAim(float yaw, float pitch) {
		if (aimYaw() != yaw) {
			this.entityData.set(DATA_AIM_YAW, yaw);
		}
		if (aimPitch() != pitch) {
			this.entityData.set(DATA_AIM_PITCH, pitch);
		}
	}

	public int recoil() {
		return this.entityData.get(DATA_RECOIL);
	}

	protected void kick() {
		this.entityData.set(DATA_RECOIL, RECOIL_TICKS);
	}

	/** Whether the vehicle is on the move and the radar mast etc. has to be stowed. */
	public boolean driven() {
		return this.getControllingPassenger() != null;
	}

	public int seatOf(Entity passenger) {
		return this.getPassengers().indexOf(passenger);
	}

	/** The player who sits in the given seat, or null. */
	public @Nullable Player occupant(int seat) {
		return seat >= 0 && seat < this.getPassengers().size() && this.getPassengers().get(seat) instanceof Player p ? p : null;
	}

	/** A point given in the vehicle's frame (x left, y up, z forward), turned into the world. */
	public Vec3 toWorld(Vec3 local) {
		return this.position().add(local.yRot(-this.getYRot() * Mth.DEG_TO_RAD));
	}

	protected boolean canUse(Player player) {
		return owner == null || owner.equals(player.getUUID()) || player.getAbilities().instabuild || Teams.isFriend(team(), player);
	}

	// ------------------------------------------------------------------ enemy patrol

	/** Sends the vehicle on patrol: it drives along the route (and back again) by itself, for as long as soldiers ride in it. */
	public void startPatrol(List<BlockPos> route, double speed) {
		if (route.isEmpty()) {
			return;
		}
		this.patrol = new VehiclePatrol(route, speed);
		this.getAttribute(Attributes.FOLLOW_RANGE).setBaseValue(48.0);
	}

	public boolean onPatrol() {
		return patrol != null;
	}

	/** Degrees per tick the autopilot steers (a driver keeps to the path better than the mouse-and-keys steering does). */
	float patrolTurnRate() {
		return turnRate() * 2.0F;
	}

	/** Enemy soldiers ride in the vehicle and the player is no friend of them: it is theirs. */
	private boolean hostileCrew(Player player) {
		if (player.getAbilities().instabuild) {
			return false;
		}
		for (Entity rider : this.getPassengers()) {
			if (rider instanceof SoldierEntity soldier && soldier.isAlive() && !Teams.isFriend(soldier.team(), player)) {
				return true;
			}
		}
		return false;
	}

	@Override
	protected void addPassenger(Entity passenger) {
		super.addPassenger(passenger);
		if (patrol != null && passenger instanceof Player player) {
			// a player climbs in: the vehicle is his
			if (owner == null) {
				owner = player.getUUID();
			}
			patrol = null;
			this.getNavigation().stop();
		}
	}

	// ------------------------------------------------------------------ soldiers as crew

	@Override
	public int crewSeats() {
		return seatCount();
	}

	@Override
	public boolean mayCommand(Player player) {
		return !hostileCrew(player) && canUse(player);
	}

	@Override
	public void crewJoined(Player player) {
		if (owner == null) {
			owner = player.getUUID();
		}
		patrol = null;
	}

	@Override
	public double halfLength() {
		return this.getBbWidth() / 2.0 + 1.0;
	}

	// ------------------------------------------------------------------ interaction

	@Override
	protected InteractionResult mobInteract(Player player, InteractionHand hand) {
		InteractionResult crew = Crews.interact(this, player, hand);
		if (crew != null) {
			return crew;
		}
		if (this.level().isClientSide()) {
			return InteractionResult.SUCCESS;
		}
		if (hostileCrew(player)) {
			player.sendOverlayMessage(Component.translatable("message.militarymod.convoy_enemy_crew").withStyle(ChatFormatting.RED));
			return InteractionResult.SUCCESS;
		}
		if (!canUse(player)) {
			player.sendOverlayMessage(Component.translatable("message.militarymod.convoy_not_yours").withStyle(ChatFormatting.RED));
			return InteractionResult.SUCCESS;
		}
		if (patrol != null && owner == null) {
			// whoever gets at an abandoned patrol vehicle first keeps it
			owner = player.getUUID();
			patrol = null;
		}
		ItemStack held = player.getItemInHand(hand);
		if (held.is(Items.IRON_BLOCK) && this.getHealth() < this.getMaxHealth()) {
			this.heal(this.getMaxHealth() * 0.25F);
			held.consume(1, player);
			this.playSound(SoundEvents.ANVIL_USE, 0.8F, 1.2F);
			return InteractionResult.SUCCESS;
		}
		InteractionResult handled = interactWithItem(player, held);
		if (handled != null) {
			return handled;
		}
		if (player.isSecondaryUseActive() && held.isEmpty()) {
			packUp(player);
			return InteractionResult.SUCCESS;
		}
		if (!player.isSecondaryUseActive()) {
			if (this.getPassengers().size() >= seatCount()) {
				player.sendOverlayMessage(Component.translatable("message.militarymod.convoy_full").withStyle(ChatFormatting.RED));
			} else if (player.startRiding(this)) {
				player.sendOverlayMessage(Component.translatable("message.militarymod.convoy_boarded", this.getName(),
					Component.translatable("message.militarymod.convoy_seat." + key() + "." + Math.min(seatOf(player), seatCount() - 1))).withStyle(ChatFormatting.GREEN));
			}
			return InteractionResult.SUCCESS;
		}
		return InteractionResult.SUCCESS;
	}

	/** Loading of ammunition and the like: return null when the held item is none of this vehicle's business. */
	protected @Nullable InteractionResult interactWithItem(Player player, ItemStack held) {
		return null;
	}

	/** Gives back what is loaded, before the vehicle packs up. */
	protected void refund(Player player) {}

	private void packUp(Player player) {
		if (!this.getPassengers().isEmpty()) {
			player.sendOverlayMessage(Component.translatable("message.militarymod.convoy_occupied").withStyle(ChatFormatting.RED));
			return;
		}
		if (this.getHealth() < this.getMaxHealth() * 0.5F) {
			player.sendOverlayMessage(Component.translatable("message.militarymod.tank_too_damaged").withStyle(ChatFormatting.RED));
			return;
		}
		give(player, new ItemStack(packItem()));
		refund(player);
		this.discard();
	}

	protected static void give(Player player, ItemStack stack) {
		if (!player.getInventory().add(stack) && player.level() instanceof ServerLevel level) {
			player.spawnAtLocation(level, stack);
		}
	}

	/** Loads items of one kind into the vehicle; returns the result for {@link #interactWithItem}. */
	protected InteractionResult load(Player player, ItemStack held, int capacity) {
		int room = capacity - ammo();
		if (room <= 0) {
			player.sendOverlayMessage(Component.translatable("message.militarymod.convoy_ammo_full", this.getName()).withStyle(ChatFormatting.RED));
			return InteractionResult.SUCCESS;
		}
		int n = Math.min(room, held.getCount());
		setAmmo(ammo() + n);
		held.consume(n, player);
		this.playSound(SoundEvents.IRON_DOOR_CLOSE, 1.0F, 0.9F);
		player.sendOverlayMessage(Component.translatable("message.militarymod.convoy_ammo", this.getName(), ammo(), capacity).withStyle(ChatFormatting.GREEN));
		return InteractionResult.SUCCESS;
	}

	/** Controls pressed by a player sitting in the vehicle (left click, right click, mode key). */
	public void control(ServerPlayer player, int action) {
		int seat = seatOf(player);
		if (seat < 0) {
			return;
		}
		switch (action) {
			case ACTION_PRIMARY -> {
				if (seat == gunnerSeat()) {
					fireMachineGun(player);
				} else {
					onPrimary(player, seat);
				}
			}
			case ACTION_SECONDARY -> onSecondary(player, seat);
			case ACTION_MODE -> onMode(player, seat);
			default -> {}
		}
	}

	protected void onPrimary(ServerPlayer player, int seat) {}

	protected void onSecondary(ServerPlayer player, int seat) {}

	protected void onMode(ServerPlayer player, int seat) {}

	// ------------------------------------------------------------------ machine gun

	private void fireMachineGun(ServerPlayer gunner) {
		if (!(this.level() instanceof ServerLevel level) || mgCooldown > 0) {
			return;
		}
		if (!gunner.getAbilities().instabuild && AmmoHelper.take(gunner, ModItems.BULLET_556, 1) < 1) {
			mgCooldown = 20;
			gunner.sendOverlayMessage(Component.translatable("message.militarymod.no_ammo", ModItems.BULLET_556.getDefaultInstance().getHoverName()).withStyle(ChatFormatting.RED));
			return;
		}
		mgCooldown = MG_INTERVAL;
		Vec3 muzzle = toWorld(mgMuzzle());
		VehicleGun.shoot(level, gunner, muzzle, gunner.getEyePosition(), gunner.getLookAngle(), MG_DAMAGE, MG_RANGE, 1.6F);
		kick();
	}

	/** The gun follows its gunner; without one it lies along the hull. */
	private void tickGunner() {
		if (gunnerSeat() < 0) {
			return;
		}
		Player gunner = occupant(gunnerSeat());
		if (gunner != null) {
			setAim(Mth.wrapDegrees(gunner.getYRot()), Mth.clamp(-gunner.getXRot(), -10.0F, 55.0F));
		} else {
			setAim(this.getYRot(), 0.0F);
		}
	}

	// ------------------------------------------------------------------ driving

	@Override
	public @Nullable LivingEntity getControllingPassenger() {
		return this.getFirstPassenger() instanceof Player p ? p : null;
	}

	@Override
	protected void tickRidden(Player controller, Vec3 riddenInput) {
		super.tickRidden(controller, riddenInput);
		if (canSteer()) {
			float turn = -controller.xxa * turnRate();
			if (controller.zza < 0) {
				turn = -turn; // reversing: steer like a vehicle
			}
			this.setYRot(this.getYRot() + turn);
		}
		this.yRotO = this.yBodyRot = this.yHeadRot = this.getYRot();
		this.setXRot(0.0F);
	}

	/** Degrees per tick at full steering. */
	protected float turnRate() {
		return 2.8F;
	}

	/** False while the vehicle is deployed (radar mast up, gun laid). */
	protected boolean canSteer() {
		return true;
	}

	@Override
	protected Vec3 getRiddenInput(Player controller, Vec3 selfInput) {
		if (!canSteer()) {
			return Vec3.ZERO;
		}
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
	protected boolean canAddPassenger(Entity passenger) {
		return this.getPassengers().size() < seatCount();
	}

	@Override
	protected Vec3 getPassengerAttachmentPoint(Entity passenger, EntityDimensions dimensions, float scale) {
		int seat = Mth.clamp(seatOf(passenger), 0, seatCount() - 1);
		return seatOffset(seat).yRot(-this.getYRot() * Mth.DEG_TO_RAD);
	}

	@Override
	public Vec3 getDismountLocationForPassenger(LivingEntity passenger) {
		double side = (seatOf(passenger) % 2 == 0 ? 1.0 : -1.0) * (this.getBbWidth() / 2.0 + 1.0);
		Vec3 offset = new Vec3(side, 0.0, 0.5).yRot(-this.getYRot() * Mth.DEG_TO_RAD);
		return this.position().add(offset);
	}

	// ------------------------------------------------------------------ tick

	@Override
	public void tick() {
		super.tick();
		if (this.level() instanceof ServerLevel level) {
			if (mgCooldown > 0) {
				mgCooldown--;
			}
			if (recoil() > 0) {
				this.entityData.set(DATA_RECOIL, recoil() - 1);
			}
			SoldierEntity chauffeur = patrol == null && canSteer() ? npcDriver() : null;
			if (patrol != null) {
				patrol.tick(level, this);
				if (this.isRemoved()) {
					return;
				}
			} else if (chauffeur != null) {
				this.getAttribute(Attributes.FOLLOW_RANGE).setBaseValue(48.0);
				npcWheel.tick(level, this, this, chauffeur, patrolTurnRate());
			} else {
				npcWheel.reset(this);
			}
			tickGunner();
			serverTick(level);
			double speed = this.getDeltaMovement().horizontalDistance();
			if (this.isVehicle() && ++engineSoundTimer >= (speed > 0.05 ? 8 : 24)) {
				engineSoundTimer = 0;
				this.playSound(speed > 0.05 ? SoundEvents.MINECART_RIDING : SoundEvents.BEACON_AMBIENT, 0.5F, speed > 0.05 ? 0.6F : 0.5F);
			}
		} else {
			if (this.isVehicle() && this.getDeltaMovement().horizontalDistanceSqr() > 0.002) {
				Vec3 exhaust = toWorld(exhaustOffset());
				this.level().addParticle(ParticleTypes.SMOKE, exhaust.x, exhaust.y, exhaust.z, 0, 0.05, 0);
			}
			clientTick();
		}
	}

	/** Server side, once per tick. */
	protected void serverTick(ServerLevel level) {}

	protected void clientTick() {}

	protected void setCooldown(int ticks) {
		if (reload() != ticks) {
			this.entityData.set(DATA_COOLDOWN, ticks);
		}
	}

	// ------------------------------------------------------------------ misc behaviour

	@Override
	public boolean hurtServer(ServerLevel level, DamageSource source, float damage) {
		if (source.is(ModDamageTypes.BULLET)) {
			damage *= bulletFactor();
		}
		boolean hurt = super.hurtServer(level, source, damage);
		if (hurt && source.getEntity() instanceof LivingEntity attacker) {
			for (Entity rider : this.getPassengers()) {
				if (rider instanceof SoldierEntity soldier) {
					soldier.provoke(level, attacker); // the crew answers fire
				}
			}
		}
		return hurt;
	}

	@Override
	public void die(DamageSource source) {
		super.die(source);
		if (this.level() instanceof ServerLevel level) {
			this.ejectPassengers();
			level.explode(this, this.getX(), this.getY() + 1.0, this.getZ(), 3.0F, true, Level.ExplosionInteraction.NONE);
			onDestroyed(level);
		}
	}

	/** Extra effects when the vehicle is destroyed (ammunition cooks off). */
	protected void onDestroyed(ServerLevel level) {
		if (ammo() > 0) {
			level.explode(this, this.getX(), this.getY() + 1.0, this.getZ(), Math.min(1.0F + ammo() * 0.25F, 4.0F), true, Level.ExplosionInteraction.NONE);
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

	@Override
	protected void addAdditionalSaveData(ValueOutput output) {
		super.addAdditionalSaveData(output);
		if (owner != null) {
			output.store("Owner", UUIDUtil.CODEC, owner);
		}
		output.putInt("Ammo", ammo());
		output.putInt("Mode", mode());
		if (patrol != null) {
			patrol.save(output);
		}
	}

	@Override
	protected void readAdditionalSaveData(ValueInput input) {
		super.readAdditionalSaveData(input);
		owner = input.read("Owner", UUIDUtil.CODEC).orElse(null);
		setAmmo(Math.max(0, input.getIntOr("Ammo", 0)));
		setMode(Math.max(0, input.getIntOr("Mode", 0)));
		patrol = VehiclePatrol.load(input);
		if (patrol != null) {
			this.getAttribute(Attributes.FOLLOW_RANGE).setBaseValue(48.0);
		}
	}
}
