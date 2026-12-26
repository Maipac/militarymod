package de.militarymod.entity;

import net.minecraft.world.entity.LivingEntity;
import org.jspecify.annotations.Nullable;

/** A vehicle whose cannon a soldier crew works by itself. */
interface CrewCannon {
	/** Whether the crew has been fighting a foe for a while that the cannon cannot get at from here. */
	boolean gunBlind();

	/** Whom a gun fixed in the hull is laid on: the driver stops and turns the hull there (null for a turret). */
	default @Nullable LivingEntity hullTarget() {
		return null;
	}
}
