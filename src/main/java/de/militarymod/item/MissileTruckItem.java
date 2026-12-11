package de.militarymod.item;

import de.militarymod.entity.ModEntities;
import de.militarymod.entity.MissileTruckEntity;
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

public class MissileTruckItem extends Item {
	public MissileTruckItem(Item.Properties properties) {
		super(properties.stacksTo(1));
	}

	@Override
	public InteractionResult useOn(UseOnContext context) {
		if (!(context.getLevel() instanceof ServerLevel level)) {
			return InteractionResult.SUCCESS;
		}
		BlockPos pos = context.getClickedPos().relative(context.getClickedFace());
		MissileTruckEntity tank = ModEntities.MISSILE_TRUCK.create(level, EntitySpawnReason.SPAWN_ITEM_USE);
		if (tank == null) {
			return InteractionResult.FAIL;
		}
		float yaw = context.getPlayer() != null ? context.getPlayer().getYRot() : 0.0F;
		tank.snapTo(pos.getX() + 0.5, pos.getY(), pos.getZ() + 0.5, yaw, 0.0F);
		tank.setYBodyRot(yaw);
		tank.setYHeadRot(yaw);
		if (!level.noCollision(tank, tank.getBoundingBox())) {
			if (context.getPlayer() != null) {
				context.getPlayer().sendOverlayMessage(Component.translatable("message.militarymod.no_space").withStyle(ChatFormatting.RED));
			}
			return InteractionResult.FAIL;
		}
		level.addFreshEntity(tank);
		context.getItemInHand().consume(1, context.getPlayer());
		return InteractionResult.SUCCESS;
	}

	@Override
	public void appendHoverText(ItemStack stack, Item.TooltipContext context, TooltipDisplay display, Consumer<Component> builder, TooltipFlag flag) {
		ModTooltips.add(builder, ModTooltips.brief("truck"), out -> {
			out.accept(Component.translatable("tooltip.militarymod.truck_hint1").withStyle(ChatFormatting.GRAY));
			out.accept(Component.translatable("tooltip.militarymod.truck_hint2").withStyle(ChatFormatting.GRAY));
			out.accept(Component.translatable("tooltip.militarymod.truck_hint4").withStyle(ChatFormatting.GRAY));
			out.accept(Component.translatable("tooltip.militarymod.truck_hint3").withStyle(ChatFormatting.DARK_GRAY));
		});
	}
}
