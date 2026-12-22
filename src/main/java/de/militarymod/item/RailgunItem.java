package de.militarymod.item;

import de.militarymod.entity.SpecialOps;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.Vec3;

/** The railgun: one slug goes through everyone in a line and cracks vehicles. */
public class RailgunItem extends GunItem {
	public RailgunItem(Stats stats, Properties properties) {
		super(stats, properties);
	}

	@Override
	protected void shoot(ServerLevel level, Player player, ItemStack stack) {
		Vec3 look = player.getLookAngle();
		Vec3 from = player.getEyePosition().add(look.scale(0.8)).add(0, -0.2, 0);
		SpecialOps.railShot(level, player, from, look, stats().range(), stats().damage(), e -> true);
	}
}
