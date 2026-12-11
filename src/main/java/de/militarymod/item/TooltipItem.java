package de.militarymod.item;

import java.util.function.Consumer;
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
		ModTooltips.add(builder, ModTooltips.brief(key), out -> ModTooltips.numbered(out, key, lines));
	}
}
