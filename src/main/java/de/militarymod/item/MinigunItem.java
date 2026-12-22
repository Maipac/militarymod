package de.militarymod.item;

import net.minecraft.server.level.ServerLevel;

/** The minigun: the barrels spin up for half a second, then it pours out a bullet every tick. */
public class MinigunItem extends GunItem {
	public MinigunItem(Stats stats, Properties properties) {
		super(stats, properties);
	}

	@Override
	protected int spinUpTicks() {
		return 10;
	}

	@Override
	protected boolean tracer(ServerLevel level) {
		return level.getGameTime() % 3 == 0;
	}
}
