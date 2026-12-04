package de.militarymod.entity;

import de.militarymod.item.AmmoHelper;
import de.militarymod.item.ModItems;
import net.minecraft.ChatFormatting;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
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
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;
import org.jspecify.annotations.Nullable;

/** Drivable main battle tank. W/S drive, A/D turn the hull, the turret follows the driver's view. */
public class TankEntity extends Mob {
	public static final int FIRE_COOLDOWN = 60;
	private static final net.minecraft.network.syncher.EntityDataAccessor<Integer> DATA_COOLDOWN =
		net.minecraft.network.syncher.SynchedEntityData.defineId(TankEntity.class, net.minecraft.network.syncher.EntityDataSerializers.INT);
	private int fireCooldown;
	private int engineSoundTimer;

	public TankEntity(EntityType<? extends TankEntity> type, Level level) {
		super(type, level);
		this.setPersistenceRequired();
	}

	@Override
	protected void defineSynchedData(net.minecraft.network.syncher.SynchedEntityData.Builder builder) {
		super.defineSynchedData(builder);
		builder.define(DATA_COOLDOWN, 0);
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
		float yaw = gunner.getYRot();
		float pitch = Mth.clamp(gunner.getXRot(), -25.0F, 10.0F);
		Vec3 dir = Vec3.directionFromRotation(pitch, yaw);
		Vec3 turretPivot = this.position().add(0, 1.55, 0);
		Vec3 muzzle = turretPivot.add(dir.scale(3.4));

		ExplosiveProjectile shell = ExplosiveProjectile.create(ModEntities.TANK_SHELL, server, ExplosiveProjectile.Kind.TANK_SHELL, gunner, muzzle);
		shell.setDeltaMovement(dir.scale(4.0));
		server.addFreshEntity(shell);

		server.playSound(null, muzzle.x, muzzle.y, muzzle.z, SoundEvents.GENERIC_EXPLODE, SoundSource.PLAYERS, 2.5F, 0.6F);
		server.sendParticles(ParticleTypes.EXPLOSION, muzzle.x, muzzle.y, muzzle.z, 1, 0, 0, 0, 0);
		server.sendParticles(ParticleTypes.LARGE_SMOKE, muzzle.x, muzzle.y, muzzle.z, 12, 0.3, 0.3, 0.3, 0.05);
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
