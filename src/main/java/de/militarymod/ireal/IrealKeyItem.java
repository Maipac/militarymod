package de.militarymod.ireal;

import java.util.function.Consumer;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.component.TooltipDisplay;
import net.minecraft.world.level.Level;

/** Right-click: travel to the Ireal arena, or (inside Ireal) back home. Not used up. */
public class IrealKeyItem extends Item {
	public IrealKeyItem(Item.Properties properties) {
		super(properties.stacksTo(1));
	}

	@Override
	public InteractionResult use(Level level, Player player, InteractionHand hand) {
		ItemStack stack = player.getItemInHand(hand);
		if (player instanceof ServerPlayer serverPlayer) {
			Ireal.travel(serverPlayer);
		}
		player.getCooldowns().addCooldown(stack, 100);
		return InteractionResult.SUCCESS;
	}

	@Override
	public void appendHoverText(ItemStack stack, Item.TooltipContext context, TooltipDisplay display, Consumer<Component> builder, TooltipFlag flag) {
		builder.accept(Component.translatable("tooltip.militarymod.ireal_key1").withStyle(ChatFormatting.LIGHT_PURPLE));
		builder.accept(Component.translatable("tooltip.militarymod.ireal_key2").withStyle(ChatFormatting.DARK_GRAY));
	}
}
