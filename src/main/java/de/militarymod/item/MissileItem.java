package de.militarymod.item;

import de.militarymod.missile.MissileType;
import java.util.function.Consumer;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.component.TooltipDisplay;

/** A long-range missile. Has to be placed on a launch pad and fired from a command center. */
public class MissileItem extends Item {
	private final MissileType type;

	public MissileItem(MissileType type, Properties properties) {
		super(properties);
		this.type = type;
	}

	public MissileType type() {
		return type;
	}

	@Override
	public void appendHoverText(ItemStack stack, Item.TooltipContext context, TooltipDisplay display, Consumer<Component> builder, TooltipFlag flag) {
		if (type == MissileType.SATELLITE) {
			builder.accept(Component.translatable("tooltip.militarymod.satellite_hint1").withStyle(ChatFormatting.GRAY));
			builder.accept(Component.translatable("tooltip.militarymod.satellite_hint2").withStyle(ChatFormatting.DARK_GRAY));
			return;
		}
		builder.accept(Component.translatable("tooltip.militarymod.missile.range", type.minRange, type.maxRange).withStyle(ChatFormatting.GRAY));
		if (type.nuclear()) {
			builder.accept(Component.translatable("tooltip.militarymod.missile.nuclear").withStyle(ChatFormatting.RED));
		} else {
			builder.accept(Component.translatable("tooltip.militarymod.missile.warhead", String.valueOf((int) type.power)).withStyle(ChatFormatting.GRAY));
		}
		builder.accept(Component.translatable("tooltip.militarymod.missile.speed", (int) Math.round(type.speed * 20)).withStyle(ChatFormatting.GRAY));
		builder.accept(Component.translatable(type.strategic() ? "tooltip.militarymod.missile.icbm_hint" : "tooltip.militarymod.missile.hint").withStyle(ChatFormatting.DARK_GRAY));
	}
}
