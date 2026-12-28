package de.militarymod.item;

import java.util.function.Consumer;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.component.TooltipDisplay;

/** Night vision goggles, alone or on the helmet: the tooltip shows whether they are on and which key switches them. */
public class NightVisionItem extends Item {
	private final String key;
	private final int lines;

	public NightVisionItem(Properties properties, String key, int lines) {
		super(properties);
		this.key = key;
		this.lines = lines;
	}

	@Override
	public void appendHoverText(ItemStack stack, Item.TooltipContext context, TooltipDisplay display, Consumer<Component> builder, TooltipFlag flag) {
		boolean on = ProtectiveGear.gogglesOn(stack);
		builder.accept(Component.translatable(on ? "tooltip.militarymod.night_vision_on" : "tooltip.militarymod.night_vision_off")
			.withStyle(on ? ChatFormatting.GREEN : ChatFormatting.DARK_GRAY));
		ModTooltips.add(builder, ModTooltips.brief(key, Component.keybind("key.militarymod.night_vision")),
			out -> ModTooltips.numbered(out, key, lines));
	}
}
