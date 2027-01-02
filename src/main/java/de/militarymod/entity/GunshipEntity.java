package de.militarymod.entity;

import de.militarymod.Hits;
import de.militarymod.ModDamageTypes;
import de.militarymod.block.RadarStationBlockEntity;
import de.militarymod.item.ModItems;
import de.militarymod.network.ModNetworking;
import java.util.List;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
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
import net.minecraft.world.entity.ai.control.LookControl;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.player.Input;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.projectile.ProjectileUtil;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.EntityHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import org.jspecify.annotations.Nullable;

/**
 * Heavy gunship, an airborne fire-support platform with five stations: pilot, 25 mm Gatling, 40 mm Bofors,
 * 105 mm howitzer and a fire-control station with radar and rockets. All side guns point to the left; the
 * autopilot flies a left-hand orbit around a point so the guns stay on target, which lets a single player
 * switch from the cockpit to the guns.
 *
 * <p>Unlike the fighter jet the gunship is simulated on the server only: crew members can change seats while it
 * keeps flying, and the pilot's keys arrive through the vanilla player input packet.
 */
public class GunshipEntity extends Mob {
	public static final int SEATS = 5;
	public static final int SEAT_PILOT = 0;
	public static final int SEAT_GATLING = 1;
	public static final int SEAT_BOFORS = 2;
	public static final int SEAT_HOWITZER = 3;
	public static final int SEAT_COMMAND = 4;

	public static final double MAX_SPEED = 1.4;
	public static final double TAKEOFF_SPEED = 0.5;
	public static final double STALL_SPEED = 0.34;
	public static final float CRUISE_THROTTLE = 0.6F;
	public static final double ORBIT_RADIUS = 44.0;
	private static final double ORBIT_MIN_HEIGHT = 30.0;
	private static final double AUTOPILOT_MIN_HEIGHT = 10.0;

	public static final int MAX_GATLING = 1000;
	public static final int MAX_BOFORS = 120;
	public static final int MAX_HOWITZER = 40;
	public static final int MAX_ROCKETS = 16;
	public static final int GATLING_ROUNDS_PER_ITEM = 4;
	/** Ticks between shots per seat. */
	private static final int[] COOLDOWN = {0, 1, 8, 70, 14};
	private static final float GATLING_DAMAGE = 6.0F;
	private static final double GATLING_RANGE = 260.0;

	/** Point the renderer pitches and rolls the model around (+X left, +Y up, +Z forward). */
	public static final Vec3 MODEL_PIVOT = new Vec3(0.0, 2.4, 0.0);
	/**
	 * Eye of every station at level flight. The weapon stations look through sensor cameras hung below the left
	 * side of the hull (fire control: the sensor ball under the nose), so the aircraft stays out of the picture
	 * when they aim down at the ground.
	 */
	private static final Vec3[] SEAT_EYES = {
		new Vec3(0.5, 4.1, 10.75),   // pilot, in the cockpit
		new Vec3(2.6, 0.3, 7.1),     // Gatling camera, below its gun
		new Vec3(2.6, 0.3, -4.25),   // Bofors camera
		new Vec3(2.6, 0.3, -8.0),    // 105 mm camera
		new Vec3(2.0, 0.0, 9.5),     // fire control: sensor ball under the nose
	};
	/** Barrel tips of the guns and the front of the left rocket pod (mirrored to the right pod when aiming right). */
	private static final Vec3[] MUZZLES = {
		Vec3.ZERO,
		new Vec3(3.8, 2.05, 7.1),    // 25 mm Gatling
		new Vec3(4.3, 2.25, -4.25),  // 40 mm Bofors
		new Vec3(5.3, 2.25, -8.0),   // 105 mm howitzer
		new Vec3(11.25, 3.75, 2.6),  // rocket pod
	};

	private static final EntityDataAccessor<Integer> DATA_SEAT_0 = SynchedEntityData.defineId(GunshipEntity.class, EntityDataSerializers.INT);
	private static final EntityDataAccessor<Integer> DATA_SEAT_1 = SynchedEntityData.defineId(GunshipEntity.class, EntityDataSerializers.INT);
	private static final EntityDataAccessor<Integer> DATA_SEAT_2 = SynchedEntityData.defineId(GunshipEntity.class, EntityDataSerializers.INT);
	private static final EntityDataAccessor<Integer> DATA_SEAT_3 = SynchedEntityData.defineId(GunshipEntity.class, EntityDataSerializers.INT);
	private static final EntityDataAccessor<Integer> DATA_SEAT_4 = SynchedEntityData.defineId(GunshipEntity.class, EntityDataSerializers.INT);
	private static final EntityDataAccessor<Integer> DATA_GATLING = SynchedEntityData.defineId(GunshipEntity.class, EntityDataSerializers.INT);
	private static final EntityDataAccessor<Integer> DATA_BOFORS = SynchedEntityData.defineId(GunshipEntity.class, EntityDataSerializers.INT);
	private static final EntityDataAccessor<Integer> DATA_HOWITZER = SynchedEntityData.defineId(GunshipEntity.class, EntityDataSerializers.INT);
	private static final EntityDataAccessor<Integer> DATA_ROCKETS = SynchedEntityData.defineId(GunshipEntity.class, EntityDataSerializers.INT);
	private static final EntityDataAccessor<Boolean> DATA_AUTOPILOT = SynchedEntityData.defineId(GunshipEntity.class, EntityDataSerializers.BOOLEAN);
	private static final EntityDataAccessor<Float> DATA_THROTTLE = SynchedEntityData.defineId(GunshipEntity.class, EntityDataSerializers.FLOAT);
	private static final EntityDataAccessor<Float> DATA_SPEED = SynchedEntityData.defineId(GunshipEntity.class, EntityDataSerializers.FLOAT);
	private static final EntityDataAccessor<Float> DATA_ROLL = SynchedEntityData.defineId(GunshipEntity.class, EntityDataSerializers.FLOAT);
	private static final EntityDataAccessor<Float> DATA_ORBIT_X = SynchedEntityData.defineId(GunshipEntity.class, EntityDataSerializers.FLOAT);
	private static final EntityDataAccessor<Float> DATA_ORBIT_Z = SynchedEntityData.defineId(GunshipEntity.class, EntityDataSerializers.FLOAT);
	private static final EntityDataAccessor<Float> DATA_ORBIT_Y = SynchedEntityData.defineId(GunshipEntity.class, EntityDataSerializers.FLOAT);
	@SuppressWarnings("unchecked")
	private static final EntityDataAccessor<Integer>[] DATA_SEAT = new EntityDataAccessor[] {DATA_SEAT_0, DATA_SEAT_1, DATA_SEAT_2, DATA_SEAT_3, DATA_SEAT_4};

	/** Set by the client: starts the engine sound for a gunship. */
	public static java.util.function.@Nullable Consumer<GunshipEntity> clientSoundStarter;

	// server flight state
	private float throttle;
	private double speed;
	private double lastVy;
	private int preferredSeat = -1;
	private final int[] cooldowns = new int[SEATS];
	private int flareCooldown;
	private int messageCooldown;

	// client visuals
	public float rollO;
	public float rollC;
	public float propAngle;
	public float propAngleO;
	public boolean gearDown = true;
	public boolean soundPlaying;

	public GunshipEntity(EntityType<? extends GunshipEntity> type, Level level) {
		super(type, level);
		this.setPersistenceRequired();
		// the vanilla look control levels a mob's pitch every tick, which would keep the nose from ever coming up
		this.lookControl = new LookControl(this) {
			@Override
			protected boolean resetXRotOnTick() {
				return false;
			}
		};
	}

	public static AttributeSupplier.Builder createAttributes() {
		return Mob.createMobAttributes()
			.add(Attributes.MAX_HEALTH, 220.0)
			.add(Attributes.ARMOR, 8.0)
			.add(Attributes.MOVEMENT_SPEED, 0.1)
			.add(Attributes.KNOCKBACK_RESISTANCE, 1.0)
			.add(Attributes.EXPLOSION_KNOCKBACK_RESISTANCE, 1.0)
			.add(Attributes.STEP_HEIGHT, 1.1)
			.add(Attributes.CAMERA_DISTANCE, 32.0);
	}

	@Override
	protected void defineSynchedData(SynchedEntityData.Builder builder) {
		super.defineSynchedData(builder);
		for (EntityDataAccessor<Integer> seat : DATA_SEAT) {
			builder.define(seat, -1);
		}
		builder.define(DATA_GATLING, 0);
		builder.define(DATA_BOFORS, 0);
		builder.define(DATA_HOWITZER, 0);
		builder.define(DATA_ROCKETS, 0);
		builder.define(DATA_AUTOPILOT, false);
		builder.define(DATA_THROTTLE, 0.0F);
		builder.define(DATA_SPEED, 0.0F);
		builder.define(DATA_ROLL, 0.0F);
		builder.define(DATA_ORBIT_X, 0.0F);
		builder.define(DATA_ORBIT_Z, 0.0F);
		builder.define(DATA_ORBIT_Y, 0.0F);
	}

	// ------------------------------------------------------------------ synced state

	public boolean autopilot() {
		return this.entityData.get(DATA_AUTOPILOT);
	}

	public float shownThrottle() {
		return this.entityData.get(DATA_THROTTLE);
	}

	public float shownSpeed() {
		return this.entityData.get(DATA_SPEED);
	}

	public float roll() {
		return this.entityData.get(DATA_ROLL);
	}

	public Vec3 orbitCenter() {
		return new Vec3(this.entityData.get(DATA_ORBIT_X), this.entityData.get(DATA_ORBIT_Y), this.entityData.get(DATA_ORBIT_Z));
	}

	/** Ammunition of the weapon at a seat (Gatling rounds, Bofors shells, 105 mm shells, rockets); -1 for the pilot. */
	public int ammo(int seat) {
		EntityDataAccessor<Integer> data = ammoData(seat);
		return data == null ? -1 : this.entityData.get(data);
	}

	public static int maxAmmo(int seat) {
		return switch (seat) {
			case SEAT_GATLING -> MAX_GATLING;
			case SEAT_BOFORS -> MAX_BOFORS;
			case SEAT_HOWITZER -> MAX_HOWITZER;
			case SEAT_COMMAND -> MAX_ROCKETS;
			default -> 0;
		};
	}

	private static @Nullable EntityDataAccessor<Integer> ammoData(int seat) {
		return switch (seat) {
			case SEAT_GATLING -> DATA_GATLING;
			case SEAT_BOFORS -> DATA_BOFORS;
			case SEAT_HOWITZER -> DATA_HOWITZER;
			case SEAT_COMMAND -> DATA_ROCKETS;
			default -> null;
		};
	}

	/** Remaining cooldown of a seat's weapon, for the HUD's reload bar (server value, approximated on the client). */
	public static int cooldownTicks(int seat) {
		return seat >= 0 && seat < SEATS ? COOLDOWN[seat] : 0;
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
		boolean airborne = !this.onGround() && !groundBelow(4);
		if (this.getPassengers().isEmpty()) {
			// nobody left on board: the autopilot is switched off and the gunship glides down
			this.entityData.set(DATA_AUTOPILOT, false);
		} else if (seat == SEAT_PILOT && airborne && !autopilot()) {
			engageAutopilot(null);
		}
		if (passenger instanceof Player p && airborne) {
			// bail out with a parachute
			p.addEffect(new MobEffectInstance(MobEffects.SLOW_FALLING, 600, 0));
			p.setDeltaMovement(p.getDeltaMovement().add(0, 0.6, 0));
			p.needsSync = true;
			this.playSound(SoundEvents.FIREWORK_ROCKET_LAUNCH, 2.0F, 0.6F);
		}
	}

	/** Server: move a crew member to the next free station. */
	private void switchSeat(ServerPlayer player) {
		int current = seatOf(player);
		if (current < 0) {
			return;
		}
		for (int k = 1; k < SEATS; k++) {
			int next = (current + k) % SEATS;
			if (occupant(next) == null) {
				this.entityData.set(DATA_SEAT[current], -1);
				this.entityData.set(DATA_SEAT[next], player.getId());
				if (current == SEAT_PILOT && !autopilot() && airborne()) {
					engageAutopilot(null);
					player.sendSystemMessage(Component.translatable("message.militarymod.gunship_autopilot_took_over").withStyle(ChatFormatting.AQUA));
				}
				player.sendOverlayMessage(Component.translatable("message.militarymod.gunship_seat",
					Component.translatable("gunship.militarymod.seat." + next)).withStyle(ChatFormatting.YELLOW));
				this.playSound(SoundEvents.ARMOR_EQUIP_IRON.value(), 0.6F, 1.0F);
				return;
			}
		}
		player.sendOverlayMessage(Component.translatable("message.militarymod.gunship_no_seat").withStyle(ChatFormatting.RED));
	}

	@Override
	public @Nullable LivingEntity getControllingPassenger() {
		// the server flies the gunship, no client controls it directly
		return null;
	}

	@Override
	protected Vec3 getPassengerAttachmentPoint(Entity passenger, EntityDimensions dimensions, float scale) {
		int seat = seatOf(passenger);
		if (seat < 0) {
			seat = Mth.clamp(this.getPassengers().indexOf(passenger), 0, SEATS - 1);
		}
		// keep every crew member's eye at the same spot inside the model however it is pitched and rolled
		Vec3 eye = SEAT_EYES[seat].subtract(MODEL_PIVOT)
			.zRot(roll() * Mth.DEG_TO_RAD)
			.xRot(-this.getXRot() * Mth.DEG_TO_RAD)
			.add(MODEL_PIVOT);
		double eyeAboveSeat = passenger.getEyeHeight() - passenger.getVehicleAttachmentPoint(this).y;
		return eye.subtract(0.0, eyeAboveSeat, 0.0).yRot(-this.getYRot() * Mth.DEG_TO_RAD);
	}

	/** A point given in the gunship's frame (+X left, +Y up, +Z forward), pitched, rolled and turned into the world. */
	public Vec3 toWorld(Vec3 local) {
		Vec3 rotated = local.subtract(MODEL_PIVOT)
			.zRot(roll() * Mth.DEG_TO_RAD)
			.xRot(-this.getXRot() * Mth.DEG_TO_RAD)
			.add(MODEL_PIVOT);
		return this.position().add(rotated.yRot(-this.getYRot() * Mth.DEG_TO_RAD));
	}

	@Override
	public Vec3 getDismountLocationForPassenger(LivingEntity passenger) {
		// out of the crew door on the right side
		Vec3 side = new Vec3(-4.2, 0, 4.0).yRot(-this.getYRot() * Mth.DEG_TO_RAD);
		return this.position().add(side);
	}

	@Override
	public boolean isFlyingVehicle() {
		return true;
	}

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
		int seat = ammoSeatFor(held);
		if (seat > 0) {
			if (!this.level().isClientSide()) {
				EntityDataAccessor<Integer> data = ammoData(seat);
				int per = seat == SEAT_GATLING ? GATLING_ROUNDS_PER_ITEM : 1;
				int room = (maxAmmo(seat) - this.entityData.get(data)) / per;
				int taken = Math.min(held.getCount(), room);
				if (taken > 0) {
					this.entityData.set(data, this.entityData.get(data) + taken * per);
					if (!player.getAbilities().instabuild) {
						held.shrink(taken);
					}
					this.playSound(SoundEvents.IRON_DOOR_CLOSE, 1.0F, 1.2F);
				}
				player.sendOverlayMessage(Component.translatable("message.militarymod.gunship_stores", ammo(SEAT_GATLING), ammo(SEAT_BOFORS),
					ammo(SEAT_HOWITZER), ammo(SEAT_COMMAND)).withStyle(ChatFormatting.GREEN));
			}
			return InteractionResult.SUCCESS;
		}
		if (held.is(Items.IRON_BLOCK) && this.getHealth() < this.getMaxHealth()) {
			if (!this.level().isClientSide()) {
				this.heal(25.0F);
				held.consume(1, player);
				this.playSound(SoundEvents.ANVIL_USE, 0.8F, 1.0F);
			}
			return InteractionResult.SUCCESS;
		}
		if (player.isSecondaryUseActive() && held.isEmpty() && this.getPassengers().isEmpty()) {
			if (this.level() instanceof ServerLevel level) {
				if (this.getHealth() >= this.getMaxHealth() * 0.5F) {
					give(player, level, new ItemStack(ModItems.GUNSHIP));
					give(player, level, ModItems.BULLET_50BMG, ammo(SEAT_GATLING) / GATLING_ROUNDS_PER_ITEM);
					give(player, level, ModItems.BOFORS_SHELL, ammo(SEAT_BOFORS));
					give(player, level, ModItems.HOWITZER_SHELL, ammo(SEAT_HOWITZER));
					give(player, level, ModItems.ROCKET, ammo(SEAT_COMMAND));
					this.discard();
				} else {
					player.sendOverlayMessage(Component.translatable("message.militarymod.tank_too_damaged").withStyle(ChatFormatting.RED));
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
					player.sendOverlayMessage(Component.translatable("message.militarymod.gunship_seat",
						Component.translatable("gunship.militarymod.seat." + seatNow)).withStyle(ChatFormatting.YELLOW));
				}
			}
			return InteractionResult.SUCCESS;
		}
		return super.mobInteract(player, hand);
	}

	private static int ammoSeatFor(ItemStack stack) {
		if (stack.is(ModItems.BULLET_50BMG)) {
			return SEAT_GATLING;
		}
		if (stack.is(ModItems.BOFORS_SHELL)) {
			return SEAT_BOFORS;
		}
		if (stack.is(ModItems.HOWITZER_SHELL)) {
			return SEAT_HOWITZER;
		}
		if (stack.is(ModItems.ROCKET)) {
			return SEAT_COMMAND;
		}
		return -1;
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

	// ------------------------------------------------------------------ autopilot

	/** Server: start orbiting {@code center} (null: a point {@link #ORBIT_RADIUS} to the left, so the orbit starts right away). */
	public void engageAutopilot(@Nullable Vec3 center) {
		if (center == null) {
			float yaw = this.getYRot() * Mth.DEG_TO_RAD;
			Vec3 left = new Vec3(Mth.cos(yaw), 0.0, Mth.sin(yaw));
			center = this.position().add(left.scale(ORBIT_RADIUS));
		}
		double ground = surfaceAt(center.x, center.z);
		double altitude = Math.max(this.getY(), ground + ORBIT_MIN_HEIGHT);
		this.entityData.set(DATA_ORBIT_X, (float) center.x);
		this.entityData.set(DATA_ORBIT_Z, (float) center.z);
		this.entityData.set(DATA_ORBIT_Y, (float) altitude);
		this.entityData.set(DATA_AUTOPILOT, true);
	}

	private double surfaceAt(double x, double z) {
		int bx = Mth.floor(x);
		int bz = Mth.floor(z);
		if (!this.level().hasChunk(bx >> 4, bz >> 4)) {
			return this.level().getSeaLevel();
		}
		return this.level().getHeight(Heightmap.Types.MOTION_BLOCKING, bx, bz);
	}

	private void toggleAutopilot(ServerPlayer player) {
		int seat = seatOf(player);
		if (seat != SEAT_PILOT && seat != SEAT_COMMAND) {
			return;
		}
		if (autopilot()) {
			if (occupant(SEAT_PILOT) == null) {
				player.sendOverlayMessage(Component.translatable("message.militarymod.gunship_need_pilot").withStyle(ChatFormatting.RED));
				return;
			}
			this.entityData.set(DATA_AUTOPILOT, false);
			player.sendOverlayMessage(Component.translatable("message.militarymod.gunship_autopilot_off").withStyle(ChatFormatting.YELLOW));
		} else {
			if (this.onGround() || this.getY() - surfaceAt(this.getX(), this.getZ()) < AUTOPILOT_MIN_HEIGHT) {
				player.sendOverlayMessage(Component.translatable("message.militarymod.gunship_autopilot_low", (int) AUTOPILOT_MIN_HEIGHT).withStyle(ChatFormatting.RED));
				return;
			}
			engageAutopilot(null);
			player.sendOverlayMessage(Component.translatable("message.militarymod.gunship_autopilot_on").withStyle(ChatFormatting.AQUA));
		}
		this.playSound(SoundEvents.NOTE_BLOCK_CHIME.value(), 0.8F, autopilot() ? 1.6F : 0.9F);
	}

	/** Server: the fire-control officer (or pilot) picked a new orbit centre on the radar. */
	public void setOrbit(ServerPlayer player, double x, double z) {
		int seat = seatOf(player);
		if (seat != SEAT_PILOT && seat != SEAT_COMMAND) {
			return;
		}
		if (this.onGround() || this.getY() - surfaceAt(this.getX(), this.getZ()) < AUTOPILOT_MIN_HEIGHT) {
			player.sendOverlayMessage(Component.translatable("message.militarymod.gunship_autopilot_low", (int) AUTOPILOT_MIN_HEIGHT).withStyle(ChatFormatting.RED));
			return;
		}
		engageAutopilot(new Vec3(x, 0.0, z));
		player.sendOverlayMessage(Component.translatable("message.militarymod.gunship_orbit_set", (int) x, (int) z).withStyle(ChatFormatting.AQUA));
		this.playSound(SoundEvents.NOTE_BLOCK_CHIME.value(), 0.8F, 1.6F);
	}

	// ------------------------------------------------------------------ flight (server)

	@Override
	public void travel(Vec3 input) {
		if (!(this.level() instanceof ServerLevel level)) {
			return;
		}
		boolean ground = this.onGround();
		ServerPlayer pilot = occupant(SEAT_PILOT) instanceof ServerPlayer p ? p : null;
		boolean auto = autopilot() && !ground;
		float yaw = this.getYRot();
		float pitch = this.getXRot();
		float wantedYaw = yaw;
		float wantedPitch;
		float yawRate;
		if (auto) {
			throttle += (CRUISE_THROTTLE - throttle) * 0.05F;
			double ox = this.entityData.get(DATA_ORBIT_X);
			double oz = this.entityData.get(DATA_ORBIT_Z);
			double dx = this.getX() - ox;
			double dz = this.getZ() - oz;
			double d = Math.sqrt(dx * dx + dz * dz);
			float tangent = yaw;
			if (d > 1.0E-3) {
				// left-hand orbit: the centre must lie on the left, whose direction is (cos yaw, sin yaw)
				tangent = (float) (Mth.atan2(-dz / d, -dx / d) * Mth.RAD_TO_DEG);
			}
			wantedYaw = tangent - (float) Mth.clamp((d - ORBIT_RADIUS) * 1.2, -60.0, 75.0);
			double altitude = this.entityData.get(DATA_ORBIT_Y);
			double floor = surfaceAt(this.getX(), this.getZ()) + 18.0;
			wantedPitch = this.getY() < floor ? -12.0F : (float) Mth.clamp((this.getY() - altitude) * 1.5, -12.0, 12.0);
			yawRate = 1.8F;
		} else if (pilot != null) {
			Input keys = pilot.getLastClientInput();
			if (keys.forward()) {
				throttle = Math.min(1.0F, throttle + 0.03F);
			} else if (keys.backward()) {
				throttle = Math.max(0.0F, throttle - 0.03F);
			}
			wantedYaw = pilot.getYRot();
			wantedPitch = Mth.clamp(pilot.getXRot(), -25.0F, 25.0F);
			yawRate = ground ? 1.5F : 1.0F + 0.6F * (float) Math.min(1.0, speed / 0.9);
		} else {
			// nobody at the controls: engines idle, the gunship glides down
			throttle = Math.max(0.0F, throttle - 0.01F);
			wantedPitch = ground ? 0.0F : 8.0F;
			yawRate = 0.5F;
		}
		if (ground) {
			wantedPitch = speed >= TAKEOFF_SPEED ? Math.min(0.0F, wantedPitch) : 0.0F;
			if (speed < 0.03) {
				wantedYaw = yaw;
			}
		}
		float dYaw = Mth.clamp(Mth.wrapDegrees(wantedYaw - yaw), -yawRate, yawRate);
		float dPitch = Mth.clamp(wantedPitch - pitch, -0.8F, 0.8F);
		if (!ground && speed < STALL_SPEED) {
			dPitch = Math.max(dPitch, 1.2F);
		}
		yaw += dYaw;
		pitch = Mth.clamp(pitch + dPitch, -30.0F, 30.0F);
		this.setYRot(yaw);
		this.setXRot(pitch);
		this.yBodyRot = this.yHeadRot = yaw;
		float roll = roll();
		roll += (Mth.clamp(-dYaw * 22.0F, -32.0F, 32.0F) - roll) * 0.08F;
		this.entityData.set(DATA_ROLL, ground ? roll * 0.8F : roll);

		double target = throttle * MAX_SPEED;
		speed += (target - speed) * (target > speed ? 0.025 : 0.012);
		// four turboprops: climbing costs little speed, diving gains more
		speed += Math.sin(pitch * Mth.DEG_TO_RAD) * (pitch < 0.0F ? 0.008 : 0.02);
		if (ground && throttle < 0.05F) {
			speed *= 0.95;
		}
		speed = Mth.clamp(speed, 0.0, MAX_SPEED * 1.2);

		Vec3 motion = Vec3.directionFromRotation(pitch, yaw).scale(speed);
		if (ground && pitch >= 0.0F) {
			motion = new Vec3(motion.x, -0.08, motion.z);
		} else if (!ground && speed < STALL_SPEED) {
			motion = motion.add(0, -(STALL_SPEED - speed) * 1.5 - 0.03, 0);
		}
		double vyBefore = lastVy;
		this.setDeltaMovement(motion);
		this.move(MoverType.SELF, motion);
		lastVy = motion.y;

		boolean wall = this.horizontalCollision && !this.minorHorizontalCollision && speed > 0.45;
		boolean hardLanding = this.onGround() && !ground && (vyBefore < -0.5 || pitch > 15.0F && speed > 0.5);
		boolean ditched = this.isInWater() && speed > 0.3;
		if (wall || hardLanding || ditched) {
			crash(level);
			return;
		}
		if (this.horizontalCollision) {
			speed *= 0.3;
		}
		this.resetFallDistance();
		this.entityData.set(DATA_THROTTLE, throttle);
		this.entityData.set(DATA_SPEED, (float) speed);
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
		level.explode(this, p.x, p.y + 1.5, p.z, 6.0F, true, Level.ExplosionInteraction.TNT);
		level.sendParticles(ParticleTypes.EXPLOSION_EMITTER, p.x, p.y + 1.5, p.z, 4, 3.0, 1.0, 3.0, 0);
		level.sendParticles(ParticleTypes.LARGE_SMOKE, p.x, p.y + 1.5, p.z, 80, 4.0, 2.0, 4.0, 0.06);
	}

	// ------------------------------------------------------------------ crew actions (server)

	public void control(ServerPlayer player, int action) {
		if (!(this.level() instanceof ServerLevel level) || player.getVehicle() != this) {
			return;
		}
		switch (action) {
			case ModNetworking.GUNSHIP_SEAT -> switchSeat(player);
			case ModNetworking.GUNSHIP_AUTOPILOT -> toggleAutopilot(player);
			case ModNetworking.GUNSHIP_RADAR -> {
				int seat = seatOf(player);
				if (seat == SEAT_PILOT || seat == SEAT_COMMAND) {
					sendRadar(level, player);
				}
			}
			case ModNetworking.GUNSHIP_FLARES -> {
				if (flareCooldown <= 0) {
					flareCooldown = Flares.COOLDOWN;
					// a big, slow target: flares work less well than on a jet
					Flares.release(level, this, 0.5F);
				}
			}
			default -> {
			}
		}
	}

	public void sendRadar(ServerLevel level, ServerPlayer player) {
		List<ModNetworking.RadarContact> contacts = RadarStationBlockEntity.scanAround(level, this.position(), this, player);
		float odx = Float.NaN;
		float odz = Float.NaN;
		if (autopilot()) {
			odx = (float) (this.entityData.get(DATA_ORBIT_X) - this.getX());
			odz = (float) (this.entityData.get(DATA_ORBIT_Z) - this.getZ());
		}
		ServerPlayNetworking.send(player, new ModNetworking.RadarDataPayload(this.blockPosition(), contacts, this.getId(), odx, odz, (float) ORBIT_RADIUS));
	}

	/** Whether a look direction is inside the gun's field of fire: the side guns only cover the left side. */
	public boolean inFieldOfFire(int seat, float lookYaw, float lookPitch) {
		float rel = Mth.wrapDegrees(lookYaw - this.getYRot());
		if (seat == SEAT_COMMAND) {
			return Math.abs(rel) <= 150.0F && lookPitch > -15.0F;
		}
		return rel <= -12.0F && rel >= -168.0F && lookPitch > -10.0F;
	}

	/**
	 * Server: a gunner pulls the trigger. {@code target} is the point the gunner's crosshair rests on; the shot
	 * leaves from the muzzle at the gunship's current position and is aimed at that point (with the shell's drop
	 * compensated), so it lands where the gunner sees it.
	 */
	public void fire(ServerPlayer player, float yaw, float pitch, @Nullable Vec3 target) {
		if (!(this.level() instanceof ServerLevel level) || player.getVehicle() != this) {
			return;
		}
		int seat = seatOf(player);
		if (seat <= SEAT_PILOT || cooldowns[seat] > 0) {
			return;
		}
		Vec3 eye = player.getEyePosition();
		Vec3 look = Vec3.directionFromRotation(pitch, yaw);
		Vec3 barrel = MUZZLES[seat];
		if (seat == SEAT_COMMAND && Mth.wrapDegrees(yaw - this.getYRot()) > 0.0F) {
			barrel = new Vec3(-barrel.x, barrel.y, barrel.z); // aiming to the right: the right pod fires
		}
		Vec3 muzzle = toWorld(barrel);
		if (target != null && (!Double.isFinite(target.x) || !Double.isFinite(target.y) || !Double.isFinite(target.z)
			|| target.distanceToSqr(eye) > 500.0 * 500.0 || target.distanceToSqr(eye) < 6.0 * 6.0)) {
			target = null;
		}
		Vec3 aim = target != null ? target.subtract(muzzle).normalize() : look;
		float aimYaw = (float) (Mth.atan2(aim.z, aim.x) * Mth.RAD_TO_DEG) - 90.0F;
		float aimPitch = (float) -(Mth.atan2(aim.y, aim.horizontalDistance()) * Mth.RAD_TO_DEG);
		if (!inFieldOfFire(seat, aimYaw, aimPitch)) {
			if (messageCooldown <= 0) {
				messageCooldown = 20;
				player.sendOverlayMessage(Component.translatable("message.militarymod.gunship_out_of_arc").withStyle(ChatFormatting.RED));
			}
			return;
		}
		EntityDataAccessor<Integer> data = ammoData(seat);
		boolean creative = player.getAbilities().instabuild;
		if (!creative && this.entityData.get(data) <= 0) {
			cooldowns[seat] = 10;
			player.sendOverlayMessage(Component.translatable("message.militarymod.gunship_empty." + seat).withStyle(ChatFormatting.RED));
			return;
		}
		if (!creative) {
			this.entityData.set(data, this.entityData.get(data) - 1);
		}
		cooldowns[seat] = COOLDOWN[seat];
		switch (seat) {
			case SEAT_GATLING -> fireGatling(level, player, muzzle, aim);
			case SEAT_BOFORS -> fireShell(level, player, ModEntities.BOFORS_SHELL, ExplosiveProjectile.Kind.BOFORS, muzzle, aim, target, 6.0, 0.4);
			case SEAT_HOWITZER -> fireShell(level, player, ModEntities.HOWITZER_SHELL, ExplosiveProjectile.Kind.HOWITZER, muzzle, aim, target, 5.0, 0.2);
			case SEAT_COMMAND -> fireShell(level, player, ModEntities.ROCKET, ExplosiveProjectile.Kind.ROCKET, muzzle, aim, target, 3.5, 0.3);
			default -> {
			}
		}
	}

	/**
	 * Direction to launch a shell from {@code from} so that it passes through {@code target}: simulates the flight
	 * with the projectile's gravity and drag and shifts the aim point by the miss until it converges.
	 */
	static Vec3 ballisticAim(Vec3 from, Vec3 target, double speed, double gravity, double drag) {
		Vec3 aimPoint = target;
		for (int iteration = 0; iteration < 5; iteration++) {
			Vec3 pos = from;
			Vec3 vel = aimPoint.subtract(from).normalize().scale(speed);
			Vec3 closest = from;
			double best = Double.MAX_VALUE;
			for (int t = 0; t < 300; t++) {
				// same order as ThrowableProjectile.tick: gravity, drag, then move
				vel = vel.add(0.0, -gravity, 0.0).scale(drag);
				pos = pos.add(vel);
				double d = pos.distanceToSqr(target);
				if (d > best) {
					break;
				}
				best = d;
				closest = pos;
			}
			Vec3 miss = target.subtract(closest);
			if (miss.lengthSqr() < 0.01) {
				break;
			}
			aimPoint = aimPoint.add(miss);
		}
		return aimPoint.subtract(from).normalize();
	}

	private void fireGatling(ServerLevel level, ServerPlayer player, Vec3 from, Vec3 look) {
		double spread = Math.toRadians(0.5);
		Vec3 dir = look.add(this.random.nextGaussian() * spread, this.random.nextGaussian() * spread, this.random.nextGaussian() * spread).normalize();
		Vec3 to = from.add(dir.scale(GATLING_RANGE));
		BlockHitResult blockHit = level.clip(new ClipContext(from, to, ClipContext.Block.COLLIDER, ClipContext.Fluid.ANY, this));
		if (blockHit.getType() != HitResult.Type.MISS) {
			to = blockHit.getLocation();
		}
		EntityHitResult entityHit = ProjectileUtil.getEntityHitResult(level, this, from, to, new AABB(from, to).inflate(1.0),
			e -> e.getRootVehicle() != this && e.isPickable() && !e.isSpectator(), 0.3F);
		Vec3 end = to;
		if (entityHit != null) {
			end = entityHit.getLocation();
			Entity target = entityHit.getEntity();
			Hits.clearPause(target);
			target.hurtServer(level, ModDamageTypes.bullet(level, player), GATLING_DAMAGE);
		}
		if (entityHit != null || blockHit.getType() != HitResult.Type.MISS) {
			level.sendParticles(ParticleTypes.EXPLOSION, end.x, end.y, end.z, 1, 0.1, 0.1, 0.1, 0);
			level.sendParticles(ParticleTypes.LARGE_SMOKE, end.x, end.y, end.z, 2, 0.2, 0.2, 0.2, 0.01);
		}
		double len = end.distanceTo(from);
		for (double d = 1.0; d < len; d += 5.0) {
			Vec3 p = from.add(dir.scale(d));
			level.sendParticles(ParticleTypes.ELECTRIC_SPARK, true, false, p.x, p.y, p.z, 1, 0, 0, 0, 0);
		}
		level.sendParticles(ParticleTypes.FLAME, from.x, from.y, from.z, 1, 0.05, 0.05, 0.05, 0.01);
		if (this.tickCount % 2 == 0) {
			level.playSound(null, from.x, from.y, from.z, SoundEvents.FIREWORK_ROCKET_BLAST, SoundSource.PLAYERS, 1.2F, 1.9F);
		}
		if (this.tickCount % 4 == 0) {
			level.playSound(null, end.x, end.y, end.z, SoundEvents.GENERIC_EXPLODE, SoundSource.PLAYERS, 0.4F, 1.8F);
		}
	}

	private void fireShell(ServerLevel level, ServerPlayer player, EntityType<ExplosiveProjectile> type, ExplosiveProjectile.Kind kind,
		Vec3 from, Vec3 aim, @Nullable Vec3 target, double velocity, double spreadDeg) {
		Vec3 look = target != null ? ballisticAim(from, target, velocity, kind.gravity, ExplosiveProjectile.SHELL_DRAG) : aim;
		double spread = Math.toRadians(spreadDeg);
		Vec3 dir = look.add(this.random.nextGaussian() * spread, this.random.nextGaussian() * spread, this.random.nextGaussian() * spread).normalize();
		ExplosiveProjectile shell = ExplosiveProjectile.create(type, level, kind, player, from);
		shell.setDeltaMovement(dir.scale(velocity));
		level.addFreshEntity(shell);
		switch (kind) {
			case BOFORS -> {
				level.playSound(null, from.x, from.y, from.z, SoundEvents.GENERIC_EXPLODE, SoundSource.PLAYERS, 1.2F, 1.6F);
				level.sendParticles(ParticleTypes.FLAME, from.x, from.y, from.z, 4, 0.1, 0.1, 0.1, 0.02);
				level.sendParticles(ParticleTypes.SMOKE, from.x, from.y, from.z, 6, 0.2, 0.2, 0.2, 0.02);
			}
			case HOWITZER -> {
				level.playSound(null, from.x, from.y, from.z, SoundEvents.GENERIC_EXPLODE, SoundSource.PLAYERS, 3.0F, 0.6F);
				level.playSound(null, from.x, from.y, from.z, SoundEvents.DRAGON_FIREBALL_EXPLODE, SoundSource.PLAYERS, 1.5F, 0.5F);
				level.sendParticles(ParticleTypes.EXPLOSION, from.x, from.y, from.z, 2, 0.3, 0.3, 0.3, 0);
				level.sendParticles(ParticleTypes.LARGE_SMOKE, from.x, from.y, from.z, 20, 0.6, 0.6, 0.6, 0.05);
			}
			default -> {
				level.playSound(null, from.x, from.y, from.z, SoundEvents.FIREWORK_ROCKET_LAUNCH, SoundSource.PLAYERS, 2.0F, 0.6F);
				level.sendParticles(ParticleTypes.LARGE_SMOKE, from.x, from.y, from.z, 6, 0.2, 0.2, 0.2, 0.02);
			}
		}
	}

	// ------------------------------------------------------------------ ticking

	@Override
	public void tick() {
		super.tick();
		this.yBodyRot = this.yHeadRot = this.getYRot();
		if (this.level() instanceof ServerLevel) {
			for (int i = 0; i < SEATS; i++) {
				if (cooldowns[i] > 0) {
					cooldowns[i]--;
				}
			}
			if (messageCooldown > 0) {
				messageCooldown--;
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
			propAngleO = propAngle;
			boolean running = shownThrottle() > 0.01F || !this.onGround();
			propAngle += running ? 0.9F + shownThrottle() * 0.6F : 0.0F;
			if (this.tickCount % 5 == 0) {
				gearDown = groundBelow(6);
			}
			double moved = this.position().subtract(this.xo, this.yo, this.zo).length();
			if (running && !soundPlaying && clientSoundStarter != null) {
				soundPlaying = true;
				clientSoundStarter.accept(this);
			}
			if (moved > 0.3 && this.tickCount % 2 == 0) {
				float yaw = this.getYRot() * Mth.DEG_TO_RAD;
				Vec3 left = new Vec3(Mth.cos(yaw), 0.0, Mth.sin(yaw));
				Vec3 back = this.position().add(0, 3.6, 0).subtract(this.getLookAngle().scale(1.5));
				for (double off : new double[] {4.5, 9.0, -4.5, -9.0}) {
					Vec3 e = back.add(left.scale(off));
					this.level().addParticle(ParticleTypes.SMOKE, e.x, e.y, e.z, 0, 0, 0);
				}
			}
		}
	}

	// ------------------------------------------------------------------ misc behaviour

	@Override
	public boolean hurtServer(ServerLevel level, DamageSource source, float damage) {
		if (source.is(ModDamageTypes.BULLET)) {
			damage *= 0.3F;
		}
		if (source.getEntity() != null && source.getEntity().getRootVehicle() == this) {
			return false; // the crew cannot shoot their own aircraft
		}
		return super.hurtServer(level, source, damage);
	}

	@Override
	public void die(DamageSource source) {
		super.die(source);
		if (this.level() instanceof ServerLevel) {
			this.ejectPassengers();
			this.level().explode(this, this.getX(), this.getY() + 1.5, this.getZ(), 5.0F, true, Level.ExplosionInteraction.NONE);
		}
	}

	@Override
	protected void addAdditionalSaveData(ValueOutput output) {
		super.addAdditionalSaveData(output);
		output.putInt("Gatling", ammo(SEAT_GATLING));
		output.putInt("Bofors", ammo(SEAT_BOFORS));
		output.putInt("Howitzer", ammo(SEAT_HOWITZER));
		output.putInt("Rockets", ammo(SEAT_COMMAND));
		output.putBoolean("Autopilot", autopilot());
		output.putFloat("OrbitX", this.entityData.get(DATA_ORBIT_X));
		output.putFloat("OrbitZ", this.entityData.get(DATA_ORBIT_Z));
		output.putFloat("OrbitY", this.entityData.get(DATA_ORBIT_Y));
		output.putFloat("Throttle", throttle);
		output.putDouble("Speed", speed);
	}

	@Override
	protected void readAdditionalSaveData(ValueInput input) {
		super.readAdditionalSaveData(input);
		this.entityData.set(DATA_GATLING, input.getIntOr("Gatling", 0));
		this.entityData.set(DATA_BOFORS, input.getIntOr("Bofors", 0));
		this.entityData.set(DATA_HOWITZER, input.getIntOr("Howitzer", 0));
		this.entityData.set(DATA_ROCKETS, input.getIntOr("Rockets", 0));
		this.entityData.set(DATA_AUTOPILOT, input.getBooleanOr("Autopilot", false));
		this.entityData.set(DATA_ORBIT_X, input.getFloatOr("OrbitX", 0.0F));
		this.entityData.set(DATA_ORBIT_Z, input.getFloatOr("OrbitZ", 0.0F));
		this.entityData.set(DATA_ORBIT_Y, input.getFloatOr("OrbitY", 0.0F));
		throttle = input.getFloatOr("Throttle", 0.0F);
		speed = input.getDoubleOr("Speed", 0.0);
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
		return distance < 512.0 * 512.0;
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
