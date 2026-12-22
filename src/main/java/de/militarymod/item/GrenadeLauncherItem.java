package de.militarymod.item;

import de.militarymod.entity.LaunchedGrenadeEntity;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;

/** Six-shot grenade launcher: lobs hand grenades that go off where they hit. */
public class GrenadeLauncherItem extends GunItem {
	public GrenadeLauncherItem(Stats stats, Properties properties) {
		super(stats, properties);
	}

	@Override
	protected void shoot(ServerLevel level, Player player, ItemStack stack) {
		LaunchedGrenadeEntity grenade = new LaunchedGrenadeEntity(level, player);
		grenade.shootFromRotation(player, player.getXRot(), player.getYRot(), -2.0F, 1.7F, 0.6F);
		level.addFreshEntity(grenade);
	}
}
