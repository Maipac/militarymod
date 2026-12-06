package de.militarymod.entity;

import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.phys.Vec3;

/** Decoy flares of the aircraft: a burst of burning flares that can pull incoming SAMs off the aircraft. */
public final class Flares {
	/** Ticks between two bursts. */
	public static final int COOLDOWN = 100;
	/** Only missiles this close are still guided by heat when the flares burn. */
	private static final double EFFECT_RANGE = 120.0;

	private Flares() {}

	/** Releases a burst at the aircraft; returns how many missiles went for the flares. */
	public static int release(ServerLevel level, Entity aircraft, float chance) {
		Vec3 p = aircraft.position().add(0, aircraft.getBbHeight() * 0.3, 0);
		Vec3 back = aircraft.getLookAngle().scale(-2.0);
		Vec3 c = p.add(back);
		level.sendParticles(ParticleTypes.END_ROD, true, true, c.x, c.y - 1.0, c.z, 30, 2.5, 1.2, 2.5, 0.12);
		level.sendParticles(ParticleTypes.FLAME, true, true, c.x, c.y - 1.0, c.z, 40, 2.0, 1.0, 2.0, 0.08);
		level.sendParticles(ParticleTypes.FIREWORK, true, true, c.x, c.y - 1.0, c.z, 30, 1.5, 0.8, 1.5, 0.2);
		level.sendParticles(ParticleTypes.LARGE_SMOKE, true, true, c.x, c.y, c.z, 12, 1.5, 0.8, 1.5, 0.02);
		level.playSound(null, c.x, c.y, c.z, SoundEvents.FIREWORK_ROCKET_LAUNCH, SoundSource.PLAYERS, 3.0F, 1.6F);
		level.playSound(null, c.x, c.y, c.z, SoundEvents.FIRECHARGE_USE, SoundSource.PLAYERS, 2.0F, 0.8F);
		int decoyed = 0;
		for (SamMissile m : level.getEntities(ModEntities.SAM_MISSILE, m -> m.trackedTarget() == aircraft.getId()
			&& m.distanceToSqr(aircraft) < EFFECT_RANGE * EFFECT_RANGE)) {
			if (m.tryDecoy(c.add(0, -2.0, 0), level.getRandom(), chance)) {
				decoyed++;
			}
		}
		return decoyed;
	}
}
