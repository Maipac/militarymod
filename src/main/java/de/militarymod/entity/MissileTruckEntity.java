package de.militarymod.entity;

import de.militarymod.ModComponents;
import de.militarymod.item.ModItems;
import de.militarymod.missile.MissileStrikes;
import de.militarymod.missile.MissileType;
import de.militarymod.network.ModNetworking;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.minecraft.ChatFormatting;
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
import net.minecraft.world.level.Level;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;
import net.minecraft.world.phys.Vec3;
import org.jspecify.annotations.Nullable;

/**
 * Mobile missile launcher (transporter erector launcher): carries two cruise or ballistic missiles,
 * drives like the tank, stops, raises its launch rail and fires at the target entered in its fire control.
 */
public class MissileTruckEntity extends Mob {
	public static final int ERECT_TICKS = 40;
	public static final int SLOTS = 2;
	/** Pivot of the launch rail in model space (blocks): height above ground and distance behind the centre. */
	public static final double PIVOT_Y = 1.0;
	public static final double PIVOT_Z = 2.125;
	public static final double SLOT_X = 0.55;
	private static final int LAUNCH_INTERVAL = 15;

	@SuppressWarnings("unchecked")
	private static final EntityDataAccessor<Integer>[] DATA_SLOTS = new EntityDataAccessor[] {
		SynchedEntityData.defineId(MissileTruckEntity.class, EntityDataSerializers.INT),
		SynchedEntityData.defineId(MissileTruckEntity.class, EntityDataSerializers.INT)
	};
	private static final EntityDataAccessor<Integer> DATA_ERECT = SynchedEntityData.defineId(MissileTruckEntity.class, EntityDataSerializers.INT);

	private final @Nullable Vec3[] pendingAims = new Vec3[SLOTS];
	private int launchTimer;
	private int lowerDelay;
	private boolean hasTarget;
	private int targetX;
	private int targetZ;
	private int engineSoundTimer;

	public MissileTruckEntity(EntityType<? extends MissileTruckEntity> type, Level level) {
		super(type, level);
		this.setPersistenceRequired();
	}

	public static AttributeSupplier.Builder createAttributes() {
		return Mob.createMobAttributes()
			.add(Attributes.MAX_HEALTH, 120.0)
			.add(Attributes.ARMOR, 6.0)
			.add(Attributes.ARMOR_TOUGHNESS, 2.0)
			.add(Attributes.MOVEMENT_SPEED, 0.26)
			.add(Attributes.KNOCKBACK_RESISTANCE, 1.0)
			.add(Attributes.EXPLOSION_KNOCKBACK_RESISTANCE, 1.0)
			.add(Attributes.STEP_HEIGHT, 1.1)
			.add(Attributes.SAFE_FALL_DISTANCE, 8.0);
	}

	@Override
	protected void defineSynchedData(SynchedEntityData.Builder builder) {
		super.defineSynchedData(builder);
		for (EntityDataAccessor<Integer> slot : DATA_SLOTS) {
			builder.define(slot, MissileType.NONE.ordinal());
		}
		builder.define(DATA_ERECT, 0);
	}

	public MissileType slot(int i) {
		return MissileType.byId(this.entityData.get(DATA_SLOTS[i]));
	}

	private void setSlot(int i, MissileType type) {
		this.entityData.set(DATA_SLOTS[i], type.ordinal());
	}

	/** 0 = rail lowered, {@link #ERECT_TICKS} = vertical. */
	public int erect() {
		return this.entityData.get(DATA_ERECT);
	}

	private boolean busy() {
		return erect() > 0 || pendingAims[0] != null || pendingAims[1] != null;
	}

	// ------------------------------------------------------------------ interaction

	@Override
	protected InteractionResult mobInteract(Player player, InteractionHand hand) {
		ItemStack held = player.getItemInHand(hand);
		boolean client = this.level().isClientSide();
		if (held.is(net.minecraft.world.item.Items.IRON_BLOCK) && this.getHealth() < this.getMaxHealth()) {
			if (!client) {
				this.heal(30.0F);
				held.consume(1, player);
				this.playSound(SoundEvents.ANVIL_USE, 0.8F, 1.2F);
			}
			return InteractionResult.SUCCESS;
		}
		MissileType type = MissileType.fromStack(held);
		if (type != MissileType.NONE) {
			if (!client) {
				if (!type.tactical()) {
					player.sendOverlayMessage(Component.translatable("message.militarymod.needs_icbm_complex").withStyle(ChatFormatting.RED));
				} else if (busy()) {
					player.sendOverlayMessage(Component.translatable("message.militarymod.truck_busy").withStyle(ChatFormatting.RED));
				} else {
					for (int i = 0; i < SLOTS; i++) {
						if (slot(i) == MissileType.NONE) {
							setSlot(i, type);
							held.consume(1, player);
							this.playSound(SoundEvents.PISTON_EXTEND, 1.0F, 0.7F);
							this.playSound(SoundEvents.IRON_DOOR_CLOSE, 1.0F, 0.6F);
							return InteractionResult.SUCCESS;
						}
					}
					player.sendOverlayMessage(Component.translatable("message.militarymod.truck_full").withStyle(ChatFormatting.RED));
				}
			}
			return InteractionResult.SUCCESS;
		}
		if (held.is(ModItems.TARGET_DESIGNATOR) && held.has(ModComponents.TARGET)) {
			if (!client) {
				var t = held.get(ModComponents.TARGET);
				setTarget(t.getX(), t.getZ());
				player.sendOverlayMessage(Component.translatable("message.militarymod.target_transferred", t.getX(), t.getZ()).withStyle(ChatFormatting.GREEN));
				openConsole((ServerPlayer) player);
			}
			return InteractionResult.SUCCESS;
		}
		if (player.isSecondaryUseActive() && held.isEmpty() && this.getPassengers().isEmpty()) {
			if (!client) {
				packUp(player);
			}
			return InteractionResult.SUCCESS;
		}
		if (this.getPassengers().isEmpty() && !player.isSecondaryUseActive()) {
			if (!client) {
				player.startRiding(this);
			}
			return InteractionResult.SUCCESS;
		}
		return super.mobInteract(player, hand);
	}

	private void packUp(Player player) {
		if (busy()) {
			player.sendOverlayMessage(Component.translatable("message.militarymod.truck_busy").withStyle(ChatFormatting.RED));
			return;
		}
		if (this.getHealth() < this.getMaxHealth() * 0.5F) {
			player.sendOverlayMessage(Component.translatable("message.militarymod.tank_too_damaged").withStyle(ChatFormatting.RED));
			return;
		}
		give(player, new ItemStack(ModItems.MISSILE_TRUCK));
		for (int i = 0; i < SLOTS; i++) {
			if (slot(i) != MissileType.NONE) {
				give(player, new ItemStack(slot(i).item()));
				setSlot(i, MissileType.NONE);
			}
		}
		this.discard();
	}

	private void give(Player player, ItemStack stack) {
		if (!player.getInventory().add(stack)) {
			player.spawnAtLocation((ServerLevel) this.level(), stack);
		}
	}

	private void setTarget(int x, int z) {
		hasTarget = true;
		targetX = x;
		targetZ = z;
	}

	// ------------------------------------------------------------------ fire control

	public void openConsole(ServerPlayer player) {
		int cruise = 0;
		int ballistic = 0;
		for (int i = 0; i < SLOTS; i++) {
			if (slot(i) == MissileType.CRUISE) cruise++;
			if (slot(i) == MissileType.BALLISTIC) ballistic++;
		}
		int tx = hasTarget ? targetX : this.getBlockX();
		int tz = hasTarget ? targetZ : this.getBlockZ();
		if (!hasTarget) {
			for (ItemStack s : player.getInventory().getNonEquipmentItems()) {
				if (s.is(ModItems.TARGET_DESIGNATOR) && s.has(ModComponents.TARGET)) {
					tx = s.get(ModComponents.TARGET).getX();
					tz = s.get(ModComponents.TARGET).getZ();
					break;
				}
			}
		}
		ServerPlayNetworking.send(player, new ModNetworking.OpenConsolePayload(this.blockPosition(), ModNetworking.MODE_TRUCK, this.getId(),
			tx, tz, 1, cruise, ballistic, 0, 0));
	}

	public void handleConsole(ServerPlayer player, int x, int z, int action) {
		if (player.distanceToSqr(this) > 100.0) {
			return;
		}
		setTarget(x, z);
		if (action == de.militarymod.block.CommandCenterBlock.ACTION_SAVE) {
			player.sendOverlayMessage(Component.translatable("message.militarymod.target_saved", x, z).withStyle(ChatFormatting.GREEN));
			return;
		}
		if (busy()) {
			player.sendSystemMessage(Component.translatable("message.militarymod.truck_busy").withStyle(ChatFormatting.RED));
			return;
		}
		if (this.getDeltaMovement().horizontalDistanceSqr() > 0.003) {
			player.sendSystemMessage(Component.translatable("message.militarymod.truck_moving").withStyle(ChatFormatting.RED));
			return;
		}
		Vec3 target = new Vec3(x + 0.5, this.level().getMinY(), z + 0.5);
		double dist = Math.sqrt(Mth.square(target.x - this.getX()) + Mth.square(target.z - this.getZ()));
		int launched = 0;
		int outOfRange = 0;
		int maxFlight = 0;
		for (int i = 0; i < SLOTS; i++) {
			MissileType type = slot(i);
			if (type == MissileType.NONE) {
				continue;
			}
			if (dist < type.minRange || dist > type.maxRange) {
				outOfRange++;
				continue;
			}
			Vec3 aim = launched == 0 ? target
				: target.add((this.random.nextDouble() * 2 - 1) * 6, 0, (this.random.nextDouble() * 2 - 1) * 6);
			pendingAims[i] = aim;
			launched++;
			maxFlight = Math.max(maxFlight, type.flightSeconds(dist) + (ERECT_TICKS + launched * LAUNCH_INTERVAL) / 20);
			if (action == de.militarymod.block.CommandCenterBlock.ACTION_FIRE_ONE) {
				break;
			}
		}
		if (launched > 0) {
			launchTimer = 0;
			player.sendSystemMessage(Component.translatable("message.militarymod.missiles_launched", launched, x, z, maxFlight).withStyle(ChatFormatting.GOLD));
			this.playSound(SoundEvents.BEACON_ACTIVATE, 1.0F, 1.4F);
		} else if (outOfRange > 0) {
			player.sendSystemMessage(Component.translatable("message.militarymod.out_of_range", (int) dist).withStyle(ChatFormatting.RED));
		} else {
			player.sendSystemMessage(Component.translatable("message.militarymod.no_missiles").withStyle(ChatFormatting.RED));
		}
	}

	/** Transforms a point from the truck's model space (x right, y up, -z forward) into the world. */
	public Vec3 toWorld(double px, double py, double pz) {
		double a = Math.toRadians(180.0F - this.yBodyRot);
		double cos = Math.cos(a);
		double sin = Math.sin(a);
		return this.position().add(px * cos + pz * sin, py, -px * sin + pz * cos);
	}

	private void launchSlot(ServerLevel level, int i) {
		MissileType type = slot(i);
		Vec3 aim = pendingAims[i];
		pendingAims[i] = null;
		if (type == MissileType.NONE || aim == null) {
			return;
		}
		setSlot(i, MissileType.NONE);
		double sx = i == 0 ? -SLOT_X : SLOT_X;
		Vec3 base = toWorld(sx, PIVOT_Y, PIVOT_Z + 0.38);
		Vec3 start = base.add(0, 19.0 / 16.0 * 1.6 * type.renderScale, 0);
		level.addFreshEntity(LongRangeMissile.ascent(level, type, start, aim));
		level.playSound(null, base.x, base.y, base.z, SoundEvents.GENERIC_EXPLODE.value(), SoundSource.NEUTRAL, 3.0F, 0.5F);
		level.playSound(null, base.x, base.y, base.z, SoundEvents.FIREWORK_ROCKET_LAUNCH, SoundSource.NEUTRAL, 6.0F, 0.4F);
		level.sendParticles(ParticleTypes.CAMPFIRE_COSY_SMOKE, base.x, base.y, base.z, 30, 1.2, 0.2, 1.2, 0.05);
		level.sendParticles(ParticleTypes.FLAME, base.x, base.y, base.z, 20, 0.4, 0.1, 0.4, 0.12);
	}

	// ------------------------------------------------------------------ driving

	@Override
	public @Nullable LivingEntity getControllingPassenger() {
		return this.getFirstPassenger() instanceof Player p ? p : null;
	}

	@Override
	protected void tickRidden(Player controller, Vec3 riddenInput) {
		super.tickRidden(controller, riddenInput);
		if (erect() == 0) {
			float turn = -controller.xxa * 2.5F;
			if (controller.zza < 0) {
				turn = -turn;
			}
			this.setYRot(this.getYRot() + turn);
		}
		this.yRotO = this.yBodyRot = this.yHeadRot = this.getYRot();
		this.setXRot(0.0F);
	}

	@Override
	protected Vec3 getRiddenInput(Player controller, Vec3 selfInput) {
		if (erect() > 0) {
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
	protected Vec3 getPassengerAttachmentPoint(Entity passenger, EntityDimensions dimensions, float scale) {
		return new Vec3(0.0, 1.35, 1.9).yRot(-this.getYRot() * Mth.DEG_TO_RAD);
	}

	@Override
	public Vec3 getDismountLocationForPassenger(LivingEntity passenger) {
		Vec3 side = new Vec3(2.2, 0, 1.5).yRot(-this.getYRot() * Mth.DEG_TO_RAD);
		return this.position().add(side);
	}

	@Override
	public void tick() {
		super.tick();
		if (!(this.level() instanceof ServerLevel level)) {
			if (this.isVehicle() && this.getDeltaMovement().horizontalDistanceSqr() > 0.002) {
				Vec3 exhaust = toWorld(1.0, 2.2, -1.4);
				this.level().addParticle(ParticleTypes.SMOKE, exhaust.x, exhaust.y, exhaust.z, 0, 0.05, 0);
			}
			return;
		}
		boolean pending = pendingAims[0] != null || pendingAims[1] != null;
		int e = erect();
		if (pending) {
			lowerDelay = 30;
			if (e < ERECT_TICKS) {
				this.entityData.set(DATA_ERECT, e + 1);
				if (e % 8 == 0) {
					this.playSound(SoundEvents.PISTON_EXTEND, 0.8F, 0.5F);
				}
			} else if (--launchTimer <= 0) {
				for (int i = 0; i < SLOTS; i++) {
					if (pendingAims[i] != null) {
						launchSlot(level, i);
						launchTimer = LAUNCH_INTERVAL;
						break;
					}
				}
			}
		} else if (e > 0 && --lowerDelay <= 0) {
			this.entityData.set(DATA_ERECT, e - 1);
			if (e % 8 == 0) {
				this.playSound(SoundEvents.PISTON_CONTRACT, 0.8F, 0.5F);
			}
		}
		double speed = this.getDeltaMovement().horizontalDistance();
		if (this.isVehicle() && ++engineSoundTimer >= (speed > 0.05 ? 8 : 20)) {
			engineSoundTimer = 0;
			this.playSound(speed > 0.05 ? SoundEvents.MINECART_RIDING : SoundEvents.BEACON_AMBIENT, 0.5F, speed > 0.05 ? 0.6F : 0.5F);
		}
	}

	// ------------------------------------------------------------------ misc

	@Override
	public boolean hurtServer(ServerLevel level, DamageSource source, float damage) {
		if (source.is(de.militarymod.ModDamageTypes.BULLET)) {
			damage *= 0.2F;
		}
		return super.hurtServer(level, source, damage);
	}

	@Override
	public void die(DamageSource source) {
		super.die(source);
		if (this.level() instanceof ServerLevel level) {
			this.ejectPassengers();
			level.explode(this, this.getX(), this.getY() + 1.0, this.getZ(), 3.0F, true, Level.ExplosionInteraction.NONE);
			for (int i = 0; i < SLOTS; i++) {
				MissileType t = slot(i);
				if (t != MissileType.NONE) {
					// the warheads cook off
					MissileStrikes.scheduleBlast(level, this.position().add(0, 1.5, 0), t.power * 0.6F, 6 + i * 8);
					setSlot(i, MissileType.NONE);
				}
			}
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
	protected net.minecraft.sounds.SoundEvent getHurtSound(DamageSource source) {
		return SoundEvents.ANVIL_PLACE;
	}

	@Override
	protected net.minecraft.sounds.SoundEvent getDeathSound() {
		return SoundEvents.GENERIC_EXPLODE.value();
	}

	@Override
	protected float getSoundVolume() {
		return 0.6F;
	}

	@Override
	protected void addAdditionalSaveData(ValueOutput output) {
		super.addAdditionalSaveData(output);
		output.putInt("Slot0", slot(0).ordinal());
		output.putInt("Slot1", slot(1).ordinal());
		output.putBoolean("HasTarget", hasTarget);
		output.putInt("TargetX", targetX);
		output.putInt("TargetZ", targetZ);
	}

	@Override
	protected void readAdditionalSaveData(ValueInput input) {
		super.readAdditionalSaveData(input);
		setSlot(0, MissileType.byId(input.getIntOr("Slot0", 0)));
		setSlot(1, MissileType.byId(input.getIntOr("Slot1", 0)));
		hasTarget = input.getBooleanOr("HasTarget", false);
		targetX = input.getIntOr("TargetX", 0);
		targetZ = input.getIntOr("TargetZ", 0);
	}
}
