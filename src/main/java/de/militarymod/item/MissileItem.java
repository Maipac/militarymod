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
			ModTooltips.add(builder, ModTooltips.brief("satellite"), out -> ModTooltips.numbered(out, "satellite_hint", 2));
			return;
		}
		if (type == MissileType.WEAPON_SATELLITE) {
			ModTooltips.add(builder, ModTooltips.brief("weapon_satellite"), out -> ModTooltips.numbered(out, "weapon_satellite_hint", 3));
			return;
		}
		if (type == MissileType.STATION) {
			ModTooltips.add(builder, ModTooltips.brief("space_station"), out -> ModTooltips.numbered(out, "space_station_hint", 4));
			return;
		}
		if (type == MissileType.ASAT) {
			ModTooltips.add(builder, ModTooltips.brief("asat"), out -> ModTooltips.numbered(out, "asat_hint", 3));
			return;
		}
		builder.accept(Component.translatable("tooltip.militarymod.missile.range", type.minRange, type.maxRange).withStyle(ChatFormatting.GRAY));
		if (type.nuclear()) {
			builder.accept(Component.translatable("tooltip.militarymod.missile.nuclear").withStyle(ChatFormatting.RED));
		}
		ModTooltips.add(builder, null, out -> {
			if (!type.nuclear()) {
				out.accept(Component.translatable("tooltip.militarymod.missile.warhead", String.valueOf((int) type.power)).withStyle(ChatFormatting.GRAY));
			}
			out.accept(Component.translatable("tooltip.militarymod.missile.speed", (int) Math.round(type.speed * 20)).withStyle(ChatFormatting.GRAY));
			out.accept(Component.translatable(type.strategic() ? "tooltip.militarymod.missile.icbm_hint" : "tooltip.militarymod.missile.hint").withStyle(ChatFormatting.DARK_GRAY));
		});
	}
}
