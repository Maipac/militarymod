package de.militarymod.entity;

import de.militarymod.item.ModItems;
import de.militarymod.item.TargetMemoryItem;
import java.util.UUID;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Mth;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;
import net.minecraft.world.phys.Vec3;
import org.jspecify.annotations.Nullable;

/**
 * Mobile artillery: a tracked howitzer that drives to its firing position, lays its barrel on a target the designator
 * marked and shells it from there ({@link ArtilleryFire}). It fires only while it stands still; left click gives the
 * fire order, right-clicking it with a marked target designator hands over the target.
 */
public class SelfPropelledHowitzerEntity extends ConvoyVehicleEntity {
	public static final int CAPACITY = 6;
	public static final double MIN_RANGE = 48.0;
	public static final double MAX_RANGE = 380.0;
	public static final int RELOAD = 130;
	private static final double PIVOT_HEIGHT = 2.1;
	private static final double BARREL = 3.4;
	private static final int FIRE_TIMEOUT = 400;

	private @Nullable BlockPos target;
	private int cooldown;
	private int fireTimeout;
	private boolean firePending;
	/** The soldier who drives laid the gun himself (he is on an assault). */
	private boolean soldierLaid;

	public SelfPropelledHowitzerEntity(EntityType<? extends SelfPropelledHowitzerEntity> type, Level level) {
		super(type, level);
	}

	public static AttributeSupplier.Builder createAttributes() {
		return attributes(180.0, 7.0, 0.2, 1.1);
	}

	@Override
	public Item packItem() {
		return ModItems.SELF_PROPELLED_HOWITZER;
	}

	@Override
	public String key() {
		return "howitzer";
	}

	@Override
	public int seatCount() {
		return 1;
	}

	@Override
	public Vec3 seatOffset(int seat) {
		return new Vec3(0.0, 1.0, 1.25);
	}

	@Override
	protected Vec3 exhaustOffset() {
		return new Vec3(0.8, 1.2, -2.0);
	}

	@Override
	public boolean usesPrimary(int seat) {
		return true;
	}

	public @Nullable BlockPos target() {
		return target;
	}

	@Override
	public Component statusLine() {
		Component state = reload() > 0 ? Component.translatable("hud.militarymod.convoy.howitzer_reload", (reload() + 19) / 20)
			: Component.translatable("hud.militarymod.convoy.howitzer_ready");
		Component aim = target == null ? Component.translatable("message.militarymod.artillery_no_target_short")
			: Component.literal(target.getX() + " " + target.getZ() + " (" + (int) rangeTo(target) + " m)");
		return Component.translatable("hud.militarymod.convoy.howitzer", ammo(), CAPACITY, aim, state, (int) this.getHealth(), (int) this.getMaxHealth());
	}

	// ------------------------------------------------------------------ interaction

	@Override
	protected @Nullable InteractionResult interactWithItem(Player player, ItemStack held) {
		if (held.is(ModItems.HOWITZER_SHELL)) {
			return load(player, held, CAPACITY);
		}
		// a new target on the target memory the player carries is taken over (that click does nothing else)
		BlockPos stored = TargetMemoryItem.target(player);
		if (stored != null && !stored.equals(offeredTarget) && !player.isSecondaryUseActive()) {
			offeredTarget = stored.immutable();
			setTargetFrom(player, stored);
			return InteractionResult.SUCCESS;
		}
		return null;
	}

	/** The target memory last offered to this vehicle, so that every stored target is taken over once. */
	private @Nullable BlockPos offeredTarget;

	@Override
	protected void refund(Player player) {
		if (ammo() > 0) {
			give(player, new ItemStack(ModItems.HOWITZER_SHELL, ammo()));
			setAmmo(0);
		}
	}

	private void setTargetFrom(Player player, @Nullable BlockPos marked) {
		if (marked == null) {
			player.sendOverlayMessage(Component.translatable("message.militarymod.artillery_designator_empty").withStyle(ChatFormatting.RED));
			return;
		}
		double range = rangeTo(marked);
		if (range < MIN_RANGE) {
			player.sendOverlayMessage(Component.translatable("message.militarymod.artillery_too_close", (int) range, (int) MIN_RANGE).withStyle(ChatFormatting.RED));
			return;
		}
		if (range > MAX_RANGE) {
			player.sendOverlayMessage(Component.translatable("message.militarymod.artillery_too_far", (int) range, (int) MAX_RANGE).withStyle(ChatFormatting.RED));
			return;
		}
		target = marked.immutable();
		this.playSound(SoundEvents.NOTE_BLOCK_PLING.value(), 0.8F, 1.6F);
		player.sendOverlayMessage(Component.translatable("message.militarymod.artillery_target_set", this.getName(), marked.getX(), marked.getY(), marked.getZ(),
			(int) range, ArtilleryFire.flightTicks(range, ArtilleryPieceEntity.Type.HOWITZER) / 20).withStyle(ChatFormatting.GREEN));
	}

	/** Horizontal distance from the vehicle to the target in blocks. */
	private double rangeTo(BlockPos pos) {
		return Math.sqrt(Vec3.atCenterOf(pos).subtract(this.position()).multiply(1, 0, 1).lengthSqr());
	}

	// ------------------------------------------------------------------ fire control

	/** Left click: fire order. The target memory in the driver's inventory supplies the target. */
	@Override
	protected void onPrimary(ServerPlayer player, int seat) {
		// a freshly stored target on the target memory wins over the one the vehicle already has
		BlockPos marked = TargetMemoryItem.target(player);
		if (marked != null && !marked.equals(target)) {
			offeredTarget = marked.immutable();
			setTargetFrom(player, marked);
		}
		if (target == null) {
			player.sendOverlayMessage(Component.translatable("message.militarymod.artillery_no_target", this.getName()).withStyle(ChatFormatting.RED));
			return;
		}
		if (ammo() <= 0) {
			player.sendOverlayMessage(Component.translatable("message.militarymod.artillery_empty", this.getName()).withStyle(ChatFormatting.RED));
			return;
		}
		firePending = true;
		fireTimeout = FIRE_TIMEOUT;
		player.sendOverlayMessage(Component.translatable(standing() ? "message.militarymod.artillery_laying" : "message.militarymod.convoy_stop_to_fire", this.getName())
			.withStyle(ChatFormatting.GOLD));
	}

	private float desiredYaw() {
		Vec3 d = Vec3.atCenterOf(target).subtract(this.position());
		return (float) (Mth.atan2(-d.x, d.z) * Mth.RAD_TO_DEG);
	}

	private Vec3 pivot() {
		return this.position().add(0, PIVOT_HEIGHT, 0);
	}

	private static Vec3 impactPoint(BlockPos pos) {
		return new Vec3(pos.getX() + 0.5, pos.getY() + 1.0, pos.getZ() + 0.5);
	}

	private float desiredElevation() {
		return ArtilleryFire.elevationFor(pivot(), impactPoint(target), ArtilleryPieceEntity.Type.HOWITZER);
	}

	private static float approach(float current, float wanted, float step) {
		return Mth.wrapDegrees(current + Mth.clamp(Mth.wrapDegrees(wanted - current), -step, step));
	}

	private boolean laidOnTarget() {
		return Math.abs(Mth.wrapDegrees(desiredYaw() - aimYaw())) < 1.0F && Math.abs(desiredElevation() - aimPitch()) < 1.0F;
	}

	@Override
	public double standoff() {
		return 200.0;
	}

	/** On an assault a soldier crew shells the objective for as long as there are shells and it is in range. */
	private void soldierGunnery(ServerLevel level) {
		SoldierEntity gunner = npcDriver();
		BlockPos objective = gunner != null && gunner.order() == SoldierEntity.Order.ASSAULT ? gunner.anchor() : null;
		if (objective != null && ammo() > 0) {
			double range = rangeTo(objective);
			Player owner = gunner.ownerPlayer();
			if (range >= MIN_RANGE && range <= MAX_RANGE && (owner == null || owner.distanceToSqr(Vec3.atCenterOf(objective)) > 24.0 * 24.0)) {
				target = objective;
				firePending = true;
				fireTimeout = FIRE_TIMEOUT;
				soldierLaid = true;
			}
		} else if (soldierLaid) {
			target = null;
			firePending = false;
			soldierLaid = false;
		}
	}

	@Override
	protected void serverTick(ServerLevel level) {
		if (cooldown > 0) {
			cooldown--;
		}
		setCooldown(cooldown);
		if (this.tickCount % 10 == 0) {
			soldierGunnery(level);
		}
		if (target != null && standing()) {
			setAim(approach(aimYaw(), desiredYaw(), 2.8F), approach(aimPitch(), desiredElevation(), 1.6F));
		} else {
			// on the road the barrel lies along the hull
			setAim(approach(aimYaw(), this.getYRot(), 4.0F), approach(aimPitch(), 6.0F, 2.0F));
		}
		if (firePending) {
			if (target == null || ammo() <= 0 || --fireTimeout <= 0) {
				firePending = false;
			} else if (cooldown <= 0 && standing() && laidOnTarget()) {
				fire(level);
			}
		}
	}

	private void fire(ServerLevel level) {
		firePending = false;
		setAmmo(ammo() - 1);
		cooldown = RELOAD;
		kick();
		Vec3 dir = Vec3.directionFromRotation(-aimPitch(), aimYaw());
		Vec3 muzzle = pivot().add(dir.scale(BARREL));
		UUID shooter = owner != null ? owner : this.getFirstPassenger() != null ? this.getFirstPassenger().getUUID() : null;
		ArtilleryFire.launch(level, muzzle, impactPoint(target), ArtilleryPieceEntity.Shell.HOWITZER_HE, shooter, ArtilleryPieceEntity.Type.HOWITZER);
		level.playSound(null, muzzle.x, muzzle.y, muzzle.z, SoundEvents.GENERIC_EXPLODE.value(), SoundSource.PLAYERS, 5.0F, 0.5F);
		level.playSound(null, muzzle.x, muzzle.y, muzzle.z, SoundEvents.FIREWORK_ROCKET_BLAST, SoundSource.PLAYERS, 4.0F, 0.5F);
		level.sendParticles(ParticleTypes.EXPLOSION, muzzle.x, muzzle.y, muzzle.z, 1, 0, 0, 0, 0);
		level.sendParticles(ParticleTypes.LARGE_SMOKE, muzzle.x, muzzle.y, muzzle.z, 30, 0.3, 0.3, 0.3, 0.06);
		level.sendParticles(ParticleTypes.CAMPFIRE_COSY_SMOKE, muzzle.x, muzzle.y, muzzle.z, 8, 0.2, 0.2, 0.2, 0.02);
		if (this.getControllingPassenger() instanceof Player gunner) {
			gunner.sendOverlayMessage(Component.translatable("message.militarymod.artillery_fired", this.getName(), ammo()).withStyle(ChatFormatting.GOLD));
		}
	}

	// ------------------------------------------------------------------ persistence

	@Override
	protected void addAdditionalSaveData(ValueOutput output) {
		super.addAdditionalSaveData(output);
		if (target != null) {
			output.store("Target", BlockPos.CODEC, target);
		}
		output.putInt("Cooldown", cooldown);
	}

	@Override
	protected void readAdditionalSaveData(ValueInput input) {
		super.readAdditionalSaveData(input);
		target = input.read("Target", BlockPos.CODEC).orElse(null);
		cooldown = input.getIntOr("Cooldown", 0);
	}
}
