package de.militarymod.item;

import de.militarymod.entity.GunshipEntity;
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

/** Places the gunship, nose in the direction the player is looking. */
public class GunshipItem extends Item {
	public GunshipItem(Item.Properties properties) {
		super(properties.stacksTo(1));
	}

	@Override
	public InteractionResult useOn(UseOnContext context) {
		if (!(context.getLevel() instanceof ServerLevel level)) {
			return InteractionResult.SUCCESS;
		}
		BlockPos pos = context.getClickedPos().relative(context.getClickedFace());
		GunshipEntity ship = ModEntities.GUNSHIP.create(level, EntitySpawnReason.SPAWN_ITEM_USE);
		if (ship == null) {
			return InteractionResult.FAIL;
		}
		float yaw = context.getPlayer() != null ? context.getPlayer().getYRot() : 0.0F;
		ship.snapTo(pos.getX() + 0.5, pos.getY(), pos.getZ() + 0.5, yaw, 0.0F);
		ship.setYBodyRot(yaw);
		ship.setYHeadRot(yaw);
		if (!level.noCollision(ship, ship.getBoundingBox())) {
			if (context.getPlayer() != null) {
				context.getPlayer().sendOverlayMessage(Component.translatable("message.militarymod.no_space").withStyle(ChatFormatting.RED));
			}
			return InteractionResult.FAIL;
		}
		level.addFreshEntity(ship);
		context.getItemInHand().consume(1, context.getPlayer());
		return InteractionResult.SUCCESS;
	}

	@Override
	public void appendHoverText(ItemStack stack, Item.TooltipContext context, TooltipDisplay display, Consumer<Component> builder, TooltipFlag flag) {
		for (int i = 1; i <= 5; i++) {
			builder.accept(Component.translatable("tooltip.militarymod.gunship_hint" + i).withStyle(i == 5 ? ChatFormatting.DARK_GRAY : ChatFormatting.GRAY));
		}
	}
}
