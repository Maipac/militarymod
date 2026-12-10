package de.militarymod.item;

import de.militarymod.entity.AttackHelicopterEntity;
import de.militarymod.entity.ModEntities;
import java.util.function.Consumer;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.component.TooltipDisplay;
import net.minecraft.world.item.context.UseOnContext;

/** Puts the attack helicopter on the ground, nose in the direction the player is looking. */
public class HelicopterItem extends Item {
	private static final int TOOLTIP_LINES = 5;

	public HelicopterItem(Item.Properties properties) {
		super(properties.stacksTo(1));
	}

	@Override
	public InteractionResult useOn(UseOnContext context) {
		if (!(context.getLevel() instanceof ServerLevel level)) {
			return InteractionResult.SUCCESS;
		}
		BlockPos pos = context.getClickedPos().relative(context.getClickedFace());
		AttackHelicopterEntity heli = ModEntities.ATTACK_HELICOPTER.create(level, EntitySpawnReason.SPAWN_ITEM_USE);
		if (heli == null) {
			return InteractionResult.FAIL;
		}
		float yaw = context.getPlayer() != null ? context.getPlayer().getYRot() : 0.0F;
		heli.snapTo(pos.getX() + 0.5, pos.getY(), pos.getZ() + 0.5, yaw, 0.0F);
		heli.setYBodyRot(yaw);
		heli.setYHeadRot(yaw);
		if (!level.noCollision(heli, heli.getBoundingBox())) {
			if (context.getPlayer() != null) {
				context.getPlayer().sendOverlayMessage(Component.translatable("message.militarymod.no_space").withStyle(ChatFormatting.RED));
			}
			return InteractionResult.FAIL;
		}
		level.addFreshEntity(heli);
		context.getItemInHand().consume(1, context.getPlayer());
		return InteractionResult.SUCCESS;
	}

	@Override
	public void appendHoverText(ItemStack stack, Item.TooltipContext context, TooltipDisplay display, Consumer<Component> builder, TooltipFlag flag) {
		for (int i = 1; i <= TOOLTIP_LINES; i++) {
			builder.accept(Component.translatable("tooltip.militarymod.attack_helicopter_hint" + i)
				.withStyle(i == TOOLTIP_LINES ? ChatFormatting.DARK_GRAY : ChatFormatting.GRAY));
		}
	}
}
