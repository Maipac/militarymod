package de.militarymod.item;

import java.util.function.BooleanSupplier;
import java.util.function.Consumer;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;

/**
 * Short item tooltips: every mod item shows a status line and one short summary line, the full
 * explanation only while Shift is held. That keeps the hover box small enough not to cover the
 * neighbouring items in the inventory.
 */
public final class ModTooltips {
	private static BooleanSupplier shiftDown = () -> false;

	private ModTooltips() {}

	/** Set by the client; on a server (and before the client starts) no one is holding Shift. */
	public static void setShiftDown(BooleanSupplier supplier) {
		shiftDown = supplier;
	}

	public static boolean shiftDown() {
		return shiftDown.getAsBoolean();
	}

	/** One short summary line, translation key {@code tooltip.militarymod.<name>.brief}. */
	public static Component brief(String name, Object... args) {
		return Component.translatable("tooltip.militarymod." + name + ".brief", args).withStyle(ChatFormatting.GRAY);
	}

	/**
	 * Adds the short {@code brief} line (may be {@code null} when the item shows its status lines
	 * itself) and then either the {@code details} while Shift is held or the "hold Shift" hint.
	 */
	public static void add(Consumer<Component> builder, Component brief, Consumer<Consumer<Component>> details) {
		if (brief != null) {
			builder.accept(brief);
		}
		if (shiftDown()) {
			details.accept(builder);
		} else {
			builder.accept(Component.translatable("tooltip.militarymod.shift_hint").withStyle(ChatFormatting.DARK_GRAY, ChatFormatting.ITALIC));
		}
	}

	/** Detail lines {@code <prefix>1} .. {@code <prefix><count>}; the last one in dark grey, like the hint lines always were. */
	public static void numbered(Consumer<Component> out, String prefix, int count) {
		for (int i = 1; i <= count; i++) {
			out.accept(Component.translatable("tooltip.militarymod." + prefix + i).withStyle(i == count ? ChatFormatting.DARK_GRAY : ChatFormatting.GRAY));
		}
	}

	public static Component gray(String key, Object... args) {
		return Component.translatable("tooltip.militarymod." + key, args).withStyle(ChatFormatting.GRAY);
	}

	public static Component dim(String key, Object... args) {
		return Component.translatable("tooltip.militarymod." + key, args).withStyle(ChatFormatting.DARK_GRAY);
	}
}
