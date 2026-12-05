package de.militarymod.client;

import de.militarymod.item.ModItems;
import net.minecraft.client.Minecraft;
import net.minecraft.world.entity.player.Player;

/** Zoom level of the sniper scope (mouse wheel while scoped). */
public final class ScopeState {
	public static final int[] LEVELS = {4, 8, 12};
	public static int index = 1;

	private ScopeState() {}

	public static int zoom() {
		return LEVELS[index];
	}

	public static boolean sniperScoped(Player player) {
		return player != null && player.isScoping() && player.getMainHandItem().is(ModItems.SNIPER_RIFLE)
			&& Minecraft.getInstance().options.getCameraType().isFirstPerson();
	}

	public static void scroll(double amount) {
		if (amount > 0) {
			index = Math.min(LEVELS.length - 1, index + 1);
		} else if (amount < 0) {
			index = Math.max(0, index - 1);
		}
	}
}
