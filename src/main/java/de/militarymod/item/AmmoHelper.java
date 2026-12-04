package de.militarymod.item;

import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;

public final class AmmoHelper {
	private AmmoHelper() {}

	/** Removes up to {@code max} items of the given type from the player's inventory, returns how many were taken. */
	public static int take(Player player, Item item, int max) {
		int taken = 0;
		for (ItemStack s : player.getInventory().getNonEquipmentItems()) {
			if (taken >= max) {
				break;
			}
			if (s.is(item)) {
				int n = Math.min(s.getCount(), max - taken);
				s.shrink(n);
				taken += n;
			}
		}
		if (taken < max) {
			ItemStack off = player.getOffhandItem();
			if (off.is(item)) {
				int n = Math.min(off.getCount(), max - taken);
				off.shrink(n);
				taken += n;
			}
		}
		if (taken > 0) {
			player.getInventory().setChanged();
		}
		return taken;
	}

	public static int count(Player player, Item item) {
		int c = 0;
		for (ItemStack s : player.getInventory().getNonEquipmentItems()) {
			if (s.is(item)) {
				c += s.getCount();
			}
		}
		if (player.getOffhandItem().is(item)) {
			c += player.getOffhandItem().getCount();
		}
		return c;
	}
}
