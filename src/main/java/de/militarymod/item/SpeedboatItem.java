package de.militarymod.item;

import de.militarymod.entity.ModEntities;
import java.util.function.Consumer;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.BoatItem;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.component.TooltipDisplay;

/** The speedboat as an item: right-click on water puts it in, like any boat. */
public class SpeedboatItem extends BoatItem {
	public SpeedboatItem(Item.Properties properties) {
		super(ModEntities.SPEEDBOAT, properties.stacksTo(1));
	}

	@Override
	public void appendHoverText(ItemStack stack, Item.TooltipContext context, TooltipDisplay display, Consumer<Component> builder, TooltipFlag flag) {
		ModTooltips.add(builder, ModTooltips.brief("speedboat"), out -> {
			out.accept(Component.translatable("tooltip.militarymod.speedboat.1").withStyle(ChatFormatting.GRAY));
			out.accept(Component.translatable("tooltip.militarymod.speedboat.2").withStyle(ChatFormatting.GRAY));
			out.accept(Component.translatable("tooltip.militarymod.speedboat.3").withStyle(ChatFormatting.DARK_GRAY));
		});
	}
}
