package de.militarymod.item;

import java.util.function.Consumer;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.component.TooltipDisplay;
import net.minecraft.world.level.block.Block;

/** Block item with a few hint lines ({@code tooltip.militarymod.<key>1}, {@code ...2}, ...). */
public class TooltipBlockItem extends BlockItem {
	private final String key;
	private final int lines;

	public TooltipBlockItem(Block block, Properties properties, String key, int lines) {
		super(block, properties);
		this.key = key;
		this.lines = lines;
	}

	@Override
	public void appendHoverText(ItemStack stack, Item.TooltipContext context, TooltipDisplay display, Consumer<Component> builder, TooltipFlag flag) {
		ModTooltips.add(builder, ModTooltips.brief(key), out -> ModTooltips.numbered(out, key, lines));
	}
}
