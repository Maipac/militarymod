package de.militarymod.item;

import de.militarymod.ModComponents;
import java.util.function.Consumer;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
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
 * Laser target designator: hold right-click to zoom, release to mark the block under the crosshair.
 * Use it on a command center to hand the target over.
 */
public class TargetDesignatorItem extends Item {
	public static final double RANGE = 1024.0;

	public TargetDesignatorItem(Properties properties) {
		super(properties);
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
	 * under the crosshair is marked too (and lights up for everybody for a while), as the reconnaissance jeep does.
	 */
	public static void markLook(Player player, ItemStack stack, boolean spot) {
		Level level = player.level();
		HitResult hit = player.pick(RANGE, 1.0F, false);
		BlockPos target;
		LivingEntity spotted = spot ? spotCreature(player, hit) : null;
		if (spotted != null) {
			target = spotted.blockPosition();
			spotted.addEffect(new MobEffectInstance(MobEffects.GLOWING, 200, 0, false, false));
		} else if (hit.getType() == HitResult.Type.BLOCK) {
			target = ((BlockHitResult) hit).getBlockPos();
		} else {
			// Beyond loaded terrain: project the look direction onto the ground as far as the range allows.
			Vec3 end = player.getEyePosition().add(player.getLookAngle().scale(RANGE));
			int x = Mth.floor(end.x);
			int z = Mth.floor(end.z);
			int y = level.hasChunk(x >> 4, z >> 4) ? level.getHeight(Heightmap.Types.MOTION_BLOCKING, x, z) : player.blockPosition().getY();
			target = new BlockPos(x, y, z);
		}
		stack.set(ModComponents.TARGET, target);
		int dist = (int) Math.sqrt(player.blockPosition().distSqr(target));
		player.sendOverlayMessage(Component.translatable("message.militarymod.target_marked", target.getX(), target.getY(), target.getZ(), dist).withStyle(ChatFormatting.GREEN));
		level.playSound(null, player.getX(), player.getY(), player.getZ(), SoundEvents.NOTE_BLOCK_PLING.value(), SoundSource.PLAYERS, 0.8F, 1.8F);
	}

	/** Marks with the designator the player carries; says so when there is none. */
	public static void mark(Player player, boolean spot) {
		ItemStack designator = find(player);
		if (designator == null) {
			player.sendOverlayMessage(Component.translatable("message.militarymod.convoy_no_designator").withStyle(ChatFormatting.RED));
			return;
		}
		markLook(player, designator, spot);
	}

	/** A living creature the crosshair points at, closer than whatever block is behind it. */
	private static @org.jspecify.annotations.Nullable LivingEntity spotCreature(Player player, HitResult blockHit) {
		Vec3 eye = player.getEyePosition();
		double range = Math.min(RANGE, 256.0);
		Vec3 end = eye.add(player.getLookAngle().scale(range));
		double blockDist = blockHit.getType() == HitResult.Type.MISS ? range * range : eye.distanceToSqr(blockHit.getLocation());
		EntityHitResult found = ProjectileUtil.getEntityHitResult(player, eye, end, new AABB(eye, end).inflate(1.0),
			e -> e instanceof LivingEntity && e.isAlive() && !e.isSpectator() && e.getRootVehicle() != player.getRootVehicle(), blockDist);
		return found != null && found.getEntity() instanceof LivingEntity living ? living : null;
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
			out -> out.accept(Component.translatable("tooltip.militarymod.designator.hint").withStyle(ChatFormatting.DARK_GRAY)));
	}
}
