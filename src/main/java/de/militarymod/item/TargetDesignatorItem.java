package de.militarymod.item;

import de.militarymod.ModComponents;
import java.util.function.Consumer;
import java.util.function.Supplier;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Mth;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.projectile.ProjectileUtil;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.ItemUseAnimation;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.component.TooltipDisplay;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.EntityHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;

/**
 * Laser target designator, a pure selector: hold right-click to zoom, release to mark the block under the crosshair.
 * The mark stays on the designator itself. Handing it on is a separate step (the transfer key) that copies it onto
 * the {@link TargetMemoryItem}, so a mark made by accident never reaches a firing platform.
 */
public class TargetDesignatorItem extends Item {
	public static final double RANGE = 1024.0;
	/** Name of the transfer key as the player set it; the client replaces this, a server never shows tooltips. */
	private static Supplier<Component> transferKeyName = () -> Component.literal("U");

	public TargetDesignatorItem(Properties properties) {
		super(properties);
	}

	public static void setTransferKeyName(Supplier<Component> supplier) {
		transferKeyName = supplier;
	}

	/** The target designator the player carries: in hand first, then anywhere in the inventory, then the offhand. */
	public static @org.jspecify.annotations.Nullable ItemStack find(Player player) {
		if (player.getMainHandItem().is(ModItems.TARGET_DESIGNATOR)) {
			return player.getMainHandItem();
		}
		for (ItemStack s : player.getInventory().getNonEquipmentItems()) {
			if (s.is(ModItems.TARGET_DESIGNATOR)) {
				return s;
			}
		}
		if (player.getOffhandItem().is(ModItems.TARGET_DESIGNATOR)) {
			return player.getOffhandItem();
		}
		return null;
	}

	@Override
	public InteractionResult use(Level level, Player player, InteractionHand hand) {
		player.startUsingItem(hand);
		level.playSound(player, player, SoundEvents.SPYGLASS_USE, SoundSource.PLAYERS, 1.0F, 1.2F);
		return InteractionResult.CONSUME;
	}

	@Override
	public int getUseDuration(ItemStack stack, LivingEntity entity) {
		return 72000;
	}

	@Override
	public ItemUseAnimation getUseAnimation(ItemStack stack) {
		return ItemUseAnimation.SPYGLASS;
	}

	@Override
	public boolean releaseUsing(ItemStack stack, Level level, LivingEntity entity, int remainingTicks) {
		if (level.isClientSide() || !(entity instanceof Player player)) {
			return true;
		}
		markLook(player, stack, false);
		return true;
	}

	/**
	 * Marks what the player's crosshair points at on the designator {@code stack}. With {@code spot} a living creature
	 * under the crosshair is marked too (and lights up for everybody for a while).
	 */
	public static void markLook(Player player, ItemStack stack, boolean spot) {
		BlockPos target = pickTarget(player, spot);
		stack.set(ModComponents.TARGET, target);
		int dist = (int) Math.sqrt(player.blockPosition().distSqr(target));
		player.sendOverlayMessage(Component.translatable("message.militarymod.target_marked", target.getX(), target.getY(), target.getZ(), dist).withStyle(ChatFormatting.GREEN));
		player.level().playSound(null, player.getX(), player.getY(), player.getZ(), SoundEvents.NOTE_BLOCK_PLING.value(), SoundSource.PLAYERS, 0.8F, 1.8F);
	}

	/** What the player's crosshair points at: a creature (with {@code spot}, it lights up), a block, or the ground at the end of the range. */
	public static BlockPos pickTarget(Player player, boolean spot) {
		Level level = player.level();
		HitResult hit = player.pick(RANGE, 1.0F, false);
		LivingEntity spotted = spot ? spotCreature(player, hit) : null;
		if (spotted != null) {
			spotted.addEffect(new MobEffectInstance(MobEffects.GLOWING, 200, 0, false, false));
			// a ship is marked where it floats, not at its keel
			return spotted instanceof de.militarymod.entity.ShipEntity ship ? BlockPos.containing(ship.position().add(0.0, de.militarymod.entity.ShipEntity.DRAFT, 0.0)) : spotted.blockPosition();
		}
		if (hit.getType() == HitResult.Type.BLOCK) {
			return ((BlockHitResult) hit).getBlockPos();
		}
		// Beyond loaded terrain: project the look direction onto the ground as far as the range allows.
		Vec3 end = player.getEyePosition().add(player.getLookAngle().scale(RANGE));
		int x = Mth.floor(end.x);
		int z = Mth.floor(end.z);
		int y = level.hasChunk(x >> 4, z >> 4) ? level.getHeight(Heightmap.Types.MOTION_BLOCKING, x, z) : player.blockPosition().getY();
		return new BlockPos(x, y, z);
	}

	/**
	 * The reconnaissance jeep marks what its driver looks at straight onto the target memory (creatures light up).
	 * Says so when the driver carries none.
	 */
	public static void mark(Player player, boolean spot) {
		if (!(player instanceof ServerPlayer sp)) {
			return;
		}
		if (!TargetMemoryItem.carries(sp)) {
			sp.sendOverlayMessage(TargetMemoryItem.missingMessage());
			return;
		}
		BlockPos target = pickTarget(sp, spot);
		TargetMemoryItem.storeAndSay(sp, target);
	}

	/** The transfer key: copies the mark of the designator the player carries onto the target memory. */
	public static void transferToMemory(ServerPlayer player) {
		ItemStack designator = find(player);
		BlockPos mark = designator == null ? null : designator.get(ModComponents.TARGET);
		if (designator == null) {
			player.sendOverlayMessage(Component.translatable("message.militarymod.designator_missing").withStyle(ChatFormatting.RED));
		} else if (mark == null) {
			player.sendOverlayMessage(Component.translatable("message.militarymod.designator_nothing").withStyle(ChatFormatting.RED));
		} else {
			TargetMemoryItem.storeAndSay(player, mark);
		}
	}

	/** A living creature the crosshair points at, closer than whatever block is behind it. */
	private static @org.jspecify.annotations.Nullable LivingEntity spotCreature(Player player, HitResult blockHit) {
		Vec3 eye = player.getEyePosition();
		double range = Math.min(RANGE, 256.0);
		Vec3 end = eye.add(player.getLookAngle().scale(range));
		double blockDist = blockHit.getType() == HitResult.Type.MISS ? range * range : eye.distanceToSqr(blockHit.getLocation());
		EntityHitResult found = ProjectileUtil.getEntityHitResult(player, eye, end, new AABB(eye, end).inflate(1.0),
			e -> (e instanceof LivingEntity || e instanceof de.militarymod.entity.ShipPart) && e.isAlive() && !e.isSpectator() && e.getRootVehicle() != player.getRootVehicle(), blockDist);
		// a box of a ship's hull stands for the ship
		return found != null && de.militarymod.entity.ShipPart.resolve(found.getEntity()) instanceof LivingEntity living ? living : null;
	}

	@Override
	public void appendHoverText(ItemStack stack, Item.TooltipContext context, TooltipDisplay display, Consumer<Component> builder, TooltipFlag flag) {
		BlockPos t = stack.get(ModComponents.TARGET);
		if (t != null) {
			builder.accept(Component.translatable("tooltip.militarymod.designator.target", t.getX(), t.getY(), t.getZ()).withStyle(ChatFormatting.GREEN));
		} else {
			builder.accept(Component.translatable("tooltip.militarymod.designator.none").withStyle(ChatFormatting.GRAY));
		}
		ModTooltips.add(builder, ModTooltips.brief("designator"),
			out -> out.accept(Component.translatable("tooltip.militarymod.designator.hint", transferKeyName.get()).withStyle(ChatFormatting.DARK_GRAY)));
	}
}
