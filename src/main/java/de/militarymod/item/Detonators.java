package de.militarymod.item;

import de.militarymod.ModComponents;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.core.GlobalPos;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import org.jspecify.annotations.Nullable;

/** Which charges (C4, claymores) are wired to which detonator. */
public final class Detonators {
	public static final int MAX_CHARGES = 16;

	private Detonators() {}

	/** The detonator the player carries: in hand first, then anywhere in the inventory, then the offhand. */
	public static @Nullable ItemStack find(Player player) {
		if (player.getMainHandItem().is(ModItems.DETONATOR)) {
			return player.getMainHandItem();
		}
		for (ItemStack s : player.getInventory().getNonEquipmentItems()) {
			if (s.is(ModItems.DETONATOR)) {
				return s;
			}
		}
		return player.getOffhandItem().is(ModItems.DETONATOR) ? player.getOffhandItem() : null;
	}

	public static List<GlobalPos> charges(ItemStack detonator) {
		return detonator.getOrDefault(ModComponents.CHARGES, List.of());
	}

	/** Wires a freshly placed charge to the player's detonator (the oldest one is dropped when the list is full). */
	public static boolean link(Player player, GlobalPos pos) {
		ItemStack detonator = find(player);
		if (detonator == null) {
			return false;
		}
		List<GlobalPos> list = new ArrayList<>(charges(detonator));
		list.remove(pos);
		list.add(pos);
		while (list.size() > MAX_CHARGES) {
			list.removeFirst();
		}
		detonator.set(ModComponents.CHARGES, List.copyOf(list));
		player.getInventory().setChanged();
		return true;
	}
}
