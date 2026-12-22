package de.militarymod.item;

import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.phys.Vec3;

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

	/** Twenty puffs of smoke a second in front of the eyes would blind the gunner: a small flash, low to the right. */
	@Override
	protected void muzzleFlash(ServerLevel level, Vec3 eye, Vec3 look) {
		if (level.getGameTime() % 4 == 0) {
			Vec3 right = look.cross(new Vec3(0, 1, 0)).normalize();
			Vec3 muzzle = eye.add(look.scale(1.6)).add(right.scale(0.5)).add(0, -0.6, 0);
			level.sendParticles(ParticleTypes.SMALL_FLAME, muzzle.x, muzzle.y, muzzle.z, 2, 0.02, 0.02, 0.02, 0.0);
		}
	}
}
