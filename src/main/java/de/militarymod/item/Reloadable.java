package de.militarymod.item;

import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;

/** Items that react to the reload key (R). */
public interface Reloadable {
	void reload(ServerLevel level, Player player, ItemStack stack);
}
