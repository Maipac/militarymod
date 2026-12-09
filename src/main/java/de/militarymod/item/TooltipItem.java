package de.militarymod.item;

import java.util.function.Consumer;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.component.TooltipDisplay;

/** Plain item with a few hint lines ({@code tooltip.militarymod.<key>1}, {@code ...2}, ...). */
public class TooltipItem extends Item {
	private final String key;
	private final int lines;

	public TooltipItem(Properties properties, String key, int lines) {
		super(properties);
		this.key = key;
		this.lines = lines;
	}

	@Override
	public void appendHoverText(ItemStack stack, Item.TooltipContext context, TooltipDisplay display, Consumer<Component> builder, TooltipFlag flag) {
		for (int i = 1; i <= lines; i++) {
			builder.accept(Component.translatable("tooltip.militarymod." + key + i).withStyle(i == lines ? ChatFormatting.DARK_GRAY : ChatFormatting.GRAY));
		}
	}
}
