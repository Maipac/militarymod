package de.militarymod.entity;

import de.militarymod.item.ModItems;
import de.militarymod.item.TargetMemoryItem;
import de.militarymod.team.Team;
import de.militarymod.team.Teams;
import java.util.ArrayList;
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
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Mth;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ai.control.LookControl;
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
 * Field artillery: a light mortar and a heavy howitzer. Hand them a target with the target designator (the
 * target a satellite, spy plane or drone marked), load shells and give the fire command: the gun lays itself
 * on the target and lobs the shell over, see {@link ArtilleryFire}.
 */
public class ArtilleryPieceEntity extends Mob {
	public enum Type {
		MORTAR(30.0F, 6, 24.0, 170.0, 60, 5.0F, 3.0F, 0.45, 1.5, 65.0F),
		HOWITZER(90.0F, 4, 64.0, 420.0, 140, 2.5F, 1.5F, 0.95, 3.1, 40.0F);

		public final float health;
		public final int capacity;
		public final double minRange;
		public final double maxRange;
		public final int reload;
		final float yawSpeed;
		final float elevSpeed;
		/** Height of the barrel pivot above the ground and the barrel length, in blocks. */
		final double pivot;
		final double barrel;
		final float restElevation;

		Type(float health, int capacity, double minRange, double maxRange, int reload, float yawSpeed, float elevSpeed, double pivot, double barrel, float restElevation) {
			this.health = health;
			this.capacity = capacity;
			this.minRange = minRange;
			this.maxRange = maxRange;
			this.reload = reload;
			this.yawSpeed = yawSpeed;
			this.elevSpeed = elevSpeed;
			this.pivot = pivot;
			this.barrel = barrel;
			this.restElevation = restElevation;
		}

		public String key() {
			return name().toLowerCase(java.util.Locale.ROOT);
		}

		public Item item() {
			return this == MORTAR ? ModItems.MORTAR : ModItems.HOWITZER;
		}
	}

	/** What a gun can load. */
	public enum Shell {
		MORTAR_HE(Type.MORTAR), MORTAR_SMOKE(Type.MORTAR), HOWITZER_HE(Type.HOWITZER);

		public final Type gun;

		Shell(Type gun) {
			this.gun = gun;
		}

		public Item item() {
			return switch (this) {
				case MORTAR_HE -> ModItems.MORTAR_SHELL;
				case MORTAR_SMOKE -> ModItems.SMOKE_MORTAR_SHELL;
				case HOWITZER_HE -> ModItems.HOWITZER_SHELL;
			};
		}

		public EntityType<ExplosiveProjectile> entity() {
			return switch (this) {
				case MORTAR_HE -> ModEntities.MORTAR_SHELL;
				case MORTAR_SMOKE -> ModEntities.SMOKE_MORTAR_SHELL;
				case HOWITZER_HE -> ModEntities.HOWITZER_SHELL;
			};
		}

		public ExplosiveProjectile.Kind kind() {
			return switch (this) {
				case MORTAR_HE -> ExplosiveProjectile.Kind.MORTAR;
				case MORTAR_SMOKE -> ExplosiveProjectile.Kind.SMOKE_MORTAR;
				case HOWITZER_HE -> ExplosiveProjectile.Kind.HOWITZER;
			};
		}

		public static @Nullable Shell of(ItemStack stack) {
			for (Shell s : values()) {
				if (stack.is(s.item())) {
					return s;
				}
			}
			return null;
		}
	}

	private static final EntityDataAccessor<Float> DATA_AIM_YAW = SynchedEntityData.defineId(ArtilleryPieceEntity.class, EntityDataSerializers.FLOAT);
	private static final EntityDataAccessor<Float> DATA_ELEVATION = SynchedEntityData.defineId(ArtilleryPieceEntity.class, EntityDataSerializers.FLOAT);
	private static final EntityDataAccessor<Integer> DATA_RECOIL = SynchedEntityData.defineId(ArtilleryPieceEntity.class, EntityDataSerializers.INT);
	private static final EntityDataAccessor<Integer> DATA_LOADED = SynchedEntityData.defineId(ArtilleryPieceEntity.class, EntityDataSerializers.INT);
	public static final int RECOIL_TICKS = 10;
	/** The gun waits this long for the barrel to settle on the target before it drops the fire order. */
	private static final int FIRE_TIMEOUT = 300;

	private @Nullable UUID owner;
	private @Nullable BlockPos target;
	private final List<Shell> magazine = new ArrayList<>();
	private int cooldown;
	private int fireTimeout;
	private boolean firePending;

	public ArtilleryPieceEntity(EntityType<? extends ArtilleryPieceEntity> type, Level level) {
		super(type, level);
		this.setPersistenceRequired();
		// the barrel is set by the gun itself, vanilla must not level it out
		this.lookControl = new LookControl(this) {
			@Override
			protected boolean resetXRotOnTick() {
				return false;
			}
		};
	}

	public Type type() {
		return this.getType() == ModEntities.HOWITZER ? Type.HOWITZER : Type.MORTAR;
	}

	public static AttributeSupplier.Builder createAttributes(Type type) {
		return Mob.createMobAttributes()
			.add(Attributes.MAX_HEALTH, type.health)
			.add(Attributes.ARMOR, 4.0)
			.add(Attributes.MOVEMENT_SPEED, 0.0)
			.add(Attributes.KNOCKBACK_RESISTANCE, 1.0)
			.add(Attributes.EXPLOSION_KNOCKBACK_RESISTANCE, 1.0);
	}

	@Override
	protected void defineSynchedData(SynchedEntityData.Builder builder) {
		super.defineSynchedData(builder);
		builder.define(DATA_AIM_YAW, 0.0F);
		builder.define(DATA_ELEVATION, 60.0F);
		builder.define(DATA_RECOIL, 0);
		builder.define(DATA_LOADED, 0);
	}

	// ------------------------------------------------------------------ state

	public @Nullable UUID owner() {
		return owner;
	}

	public void setOwner(@Nullable UUID owner) {
		this.owner = owner;
	}

	/** The team of whoever set the gun up. */
	public @Nullable Team team() {
		return owner != null && this.level().getServer() != null ? Teams.ofPlayer(this.level().getServer(), owner) : null;
	}

	public @Nullable BlockPos target() {
		return target;
	}

	public int loaded() {
		return this.entityData.get(DATA_LOADED);
	}

	/** World yaw the barrel points to. */
	public float aimYaw() {
		return this.entityData.get(DATA_AIM_YAW);
	}

	/** Barrel elevation above the horizon in degrees. */
	public float elevation() {
		return this.entityData.get(DATA_ELEVATION);
	}

	/** 0 .. {@link #RECOIL_TICKS}: how far into the recoil the barrel is. */
	public int recoil() {
		return this.entityData.get(DATA_RECOIL);
	}

	public void setAimYaw(float yaw) {
		this.entityData.set(DATA_AIM_YAW, yaw);
	}

	private boolean canUse(Player player) {
		return owner == null || owner.equals(player.getUUID()) || Teams.isFriend(team(), player);
	}

	/** Horizontal distance from the gun to the target in blocks. */
	private double rangeTo(BlockPos pos) {
		return Math.sqrt(Vec3.atCenterOf(pos).subtract(this.position()).multiply(1, 0, 1).lengthSqr());
	}

	// ------------------------------------------------------------------ interaction

	@Override
	protected InteractionResult mobInteract(Player player, InteractionHand hand) {
		if (!(this.level() instanceof ServerLevel)) {
			return InteractionResult.SUCCESS;
		}
		if (!canUse(player)) {
			player.sendOverlayMessage(Component.translatable("message.militarymod.artillery_not_yours").withStyle(ChatFormatting.RED));
			return InteractionResult.SUCCESS;
		}
		ItemStack held = player.getItemInHand(hand);
		Shell shell = Shell.of(held);
		// a new target on the target memory the player carries is taken over first (that click does nothing else)
		boolean taken = takeFromMemory(player);
		if (shell != null) {
			load(player, held, shell);
		} else if (held.is(Items.IRON_BLOCK) && this.getHealth() < this.getMaxHealth()) {
			this.heal(this.getMaxHealth() * 0.4F);
			held.consume(1, player);
			this.playSound(SoundEvents.ANVIL_USE, 0.8F, 1.2F);
		} else if (held.isEmpty() && player.isSecondaryUseActive()) {
			packUp(player);
		} else if (taken) {
			// the confirmation of the new target stays on the screen
		} else if (held.isEmpty()) {
			requestFire(player);
		} else {
			status(player);
		}
		return InteractionResult.SUCCESS;
	}

	/** The target memory last offered to this piece, so that every stored target is taken over once. */
	private @Nullable BlockPos offeredTarget;

	/** Takes the target of the target memory the player carries, once per new target. True when it was offered now. */
	private boolean takeFromMemory(Player player) {
		BlockPos stored = TargetMemoryItem.target(player);
		if (stored == null || stored.equals(offeredTarget) || player.isSecondaryUseActive()) {
			return false;
		}
		offeredTarget = stored.immutable();
		setTargetFrom(player, stored);
		return true;
	}

	private void setTargetFrom(Player player, @Nullable BlockPos marked) {
		if (marked == null) {
			player.sendOverlayMessage(Component.translatable("message.militarymod.artillery_designator_empty").withStyle(ChatFormatting.RED));
			return;
		}
		double range = rangeTo(marked);
		Type type = type();
		if (range < type.minRange) {
			player.sendOverlayMessage(Component.translatable("message.militarymod.artillery_too_close", (int) range, (int) type.minRange).withStyle(ChatFormatting.RED));
			return;
		}
		if (range > type.maxRange) {
			player.sendOverlayMessage(Component.translatable("message.militarymod.artillery_too_far", (int) range, (int) type.maxRange).withStyle(ChatFormatting.RED));
			return;
		}
		target = marked.immutable();
		this.playSound(SoundEvents.NOTE_BLOCK_PLING.value(), 0.8F, 1.6F);
		player.sendOverlayMessage(Component.translatable("message.militarymod.artillery_target_set", this.getName(), marked.getX(), marked.getY(), marked.getZ(),
			(int) range, ArtilleryFire.flightTicks(range, type) / 20).withStyle(ChatFormatting.GREEN));
	}

	private void load(Player player, ItemStack held, Shell shell) {
		if (shell.gun != type()) {
			player.sendOverlayMessage(Component.translatable("message.militarymod.artillery_wrong_shell", this.getName(), held.getHoverName()).withStyle(ChatFormatting.RED));
			return;
		}
		int room = type().capacity - magazine.size();
		if (room <= 0) {
			player.sendOverlayMessage(Component.translatable("message.militarymod.artillery_full", this.getName()).withStyle(ChatFormatting.RED));
			return;
		}
		int n = Math.min(room, held.getCount());
		for (int i = 0; i < n; i++) {
			magazine.add(shell);
		}
		held.consume(n, player);
		this.entityData.set(DATA_LOADED, magazine.size());
		this.playSound(SoundEvents.IRON_TRAPDOOR_CLOSE, 1.0F, 0.7F);
		status(player);
	}

	private void packUp(Player player) {
		if (this.getHealth() < this.getMaxHealth() * 0.5F) {
			player.sendOverlayMessage(Component.translatable("message.militarymod.artillery_too_damaged").withStyle(ChatFormatting.RED));
			return;
		}
		give(player, new ItemStack(type().item()));
		for (Shell s : magazine) {
			give(player, new ItemStack(s.item()));
		}
		magazine.clear();
		this.discard();
	}

	private static void give(Player player, ItemStack stack) {
		if (!player.getInventory().add(stack) && player.level() instanceof ServerLevel level) {
			player.spawnAtLocation(level, stack);
		}
	}

	/** Shows the state of the gun above the hotbar. */
	private void status(Player player) {
		Component targetText = target == null ? Component.translatable("message.militarymod.artillery_no_target_short")
			: Component.literal(target.getX() + " " + target.getY() + " " + target.getZ() + " (" + (int) rangeTo(target) + " m)");
		Component state = cooldown > 0 ? Component.translatable("message.militarymod.artillery_reloading", (cooldown + 19) / 20)
			: Component.translatable("message.militarymod.artillery_ready");
		player.sendOverlayMessage(Component.translatable("message.militarymod.artillery_status", this.getName(), magazine.size(), type().capacity, targetText, state)
			.withStyle(ChatFormatting.YELLOW));
	}

	/** Fire order: the gun swings onto the target first and shoots as soon as it is laid and reloaded. */
	public void requestFire(@Nullable Player player) {
		if (target == null) {
			if (player != null) {
				player.sendOverlayMessage(Component.translatable("message.militarymod.artillery_no_target", this.getName()).withStyle(ChatFormatting.RED));
			}
			return;
		}
		if (magazine.isEmpty()) {
			if (player != null) {
				player.sendOverlayMessage(Component.translatable("message.militarymod.artillery_empty", this.getName()).withStyle(ChatFormatting.RED));
			}
			return;
		}
		firePending = true;
		fireTimeout = FIRE_TIMEOUT;
		if (player != null) {
			player.sendOverlayMessage(Component.translatable("message.militarymod.artillery_laying", this.getName()).withStyle(ChatFormatting.GOLD));
		}
	}

	// ------------------------------------------------------------------ aiming and firing

	private float desiredYaw() {
		Vec3 d = Vec3.atCenterOf(target).subtract(this.position());
		return (float) (Mth.atan2(-d.x, d.z) * Mth.RAD_TO_DEG);
	}

	private float desiredElevation() {
		return target == null ? type().restElevation : ArtilleryFire.elevationFor(this.position().add(0, type().pivot, 0), impactPoint(target), type());
	}

	private static Vec3 impactPoint(BlockPos pos) {
		return new Vec3(pos.getX() + 0.5, pos.getY() + 1.0, pos.getZ() + 0.5);
	}

	private static float approach(float current, float wanted, float step) {
		return current + Mth.clamp(Mth.wrapDegrees(wanted - current), -step, step);
	}

	private boolean laidOnTarget() {
		return target != null && Math.abs(Mth.wrapDegrees(desiredYaw() - aimYaw())) < 1.0F && Math.abs(desiredElevation() - elevation()) < 1.0F;
	}

	@Override
	public void tick() {
		super.tick();
		if (this.level().isClientSide()) {
			return;
		}
		if (cooldown > 0) {
			cooldown--;
		}
		int recoil = recoil();
		if (recoil > 0) {
			this.entityData.set(DATA_RECOIL, recoil - 1);
		}
		if (target != null) {
			float yaw = approach(aimYaw(), desiredYaw(), type().yawSpeed);
			float elev = approach(elevation(), desiredElevation(), type().elevSpeed);
			if (yaw != aimYaw()) {
				this.entityData.set(DATA_AIM_YAW, yaw);
			}
			if (elev != elevation()) {
				this.entityData.set(DATA_ELEVATION, elev);
			}
		}
		if (firePending) {
			if (target == null || magazine.isEmpty() || --fireTimeout <= 0) {
				firePending = false;
			} else if (cooldown <= 0 && laidOnTarget()) {
				fire();
			}
		}
	}

	private void fire() {
		if (!(this.level() instanceof ServerLevel level) || target == null || magazine.isEmpty()) {
			return;
		}
		firePending = false;
		Shell shell = magazine.removeFirst();
		this.entityData.set(DATA_LOADED, magazine.size());
		Type type = type();
		cooldown = type.reload;
		this.entityData.set(DATA_RECOIL, RECOIL_TICKS);

		Vec3 dir = Vec3.directionFromRotation(-elevation(), aimYaw());
		Vec3 muzzle = this.position().add(0, type.pivot, 0).add(dir.scale(type.barrel));
		ArtilleryFire.launch(level, muzzle, impactPoint(target), shell, owner, type);

		boolean heavy = type == Type.HOWITZER;
		SoundEvent bang = SoundEvents.GENERIC_EXPLODE.value();
		level.playSound(null, muzzle.x, muzzle.y, muzzle.z, bang, SoundSource.PLAYERS, heavy ? 5.0F : 2.5F, heavy ? 0.5F : 1.1F);
		level.playSound(null, muzzle.x, muzzle.y, muzzle.z, SoundEvents.FIREWORK_ROCKET_BLAST, SoundSource.PLAYERS, heavy ? 4.0F : 2.0F, heavy ? 0.5F : 0.8F);
		level.sendParticles(ParticleTypes.EXPLOSION, muzzle.x, muzzle.y, muzzle.z, 1, 0, 0, 0, 0);
		level.sendParticles(ParticleTypes.LARGE_SMOKE, muzzle.x, muzzle.y, muzzle.z, heavy ? 30 : 14, 0.3, 0.3, 0.3, 0.06);
		level.sendParticles(ParticleTypes.CAMPFIRE_COSY_SMOKE, muzzle.x, muzzle.y, muzzle.z, heavy ? 8 : 4, 0.2, 0.2, 0.2, 0.02);
		Player gunner = owner == null ? null : level.getPlayerByUUID(owner);
		if (gunner != null) {
			gunner.sendOverlayMessage(Component.translatable("message.militarymod.artillery_fired", this.getName(), magazine.size()).withStyle(ChatFormatting.GOLD));
		}
	}

	// ------------------------------------------------------------------ misc behaviour

	@Override
	public boolean hurtServer(ServerLevel level, DamageSource source, float damage) {
		if (source.is(de.militarymod.ModDamageTypes.BULLET)) {
			damage *= 0.3F;
		}
		return super.hurtServer(level, source, damage);
	}

	@Override
	public void die(DamageSource source) {
		super.die(source);
		if (this.level() instanceof ServerLevel level) {
			// loaded shells cook off
			float power = Math.min(1.5F + magazine.size() * 0.5F, 5.0F);
			level.explode(this, this.getX(), this.getY() + 0.8, this.getZ(), power, true, Level.ExplosionInteraction.NONE);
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
		if (target != null) {
			output.store("Target", BlockPos.CODEC, target);
		}
		output.putFloat("AimYaw", aimYaw());
		output.putFloat("Elevation", elevation());
		output.putInt("Cooldown", cooldown);
		output.putInt("Loaded", magazine.size());
		for (int i = 0; i < magazine.size(); i++) {
			output.putInt("Shell" + i, magazine.get(i).ordinal());
		}
	}

	@Override
	protected void readAdditionalSaveData(ValueInput input) {
		super.readAdditionalSaveData(input);
		owner = input.read("Owner", UUIDUtil.CODEC).orElse(null);
		target = input.read("Target", BlockPos.CODEC).orElse(null);
		this.entityData.set(DATA_AIM_YAW, input.getFloatOr("AimYaw", this.getYRot()));
		this.entityData.set(DATA_ELEVATION, input.getFloatOr("Elevation", type().restElevation));
		cooldown = input.getIntOr("Cooldown", 0);
		magazine.clear();
		int n = Math.min(input.getIntOr("Loaded", 0), type().capacity);
		Shell[] shells = Shell.values();
		for (int i = 0; i < n; i++) {
			int o = input.getIntOr("Shell" + i, -1);
			if (o >= 0 && o < shells.length && shells[o].gun == type()) {
				magazine.add(shells[o]);
			}
		}
		this.entityData.set(DATA_LOADED, magazine.size());
		// command hook: /data merge entity @s {Fire:1b} gives the fire order (command blocks, map makers)
		if (input.getBooleanOr("Fire", false)) {
			requestFire(null);
		}
	}
}
