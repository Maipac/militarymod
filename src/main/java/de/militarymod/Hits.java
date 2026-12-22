package de.militarymod;

import de.militarymod.entity.SoldierEntity;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;

/**
 * Minecraft lets a living thing take a full hit only every half second. The weapons of the mod clear that pause before
 * they hurt, so that every round of automatic fire counts. The special forces are the exception: their armour keeps the
 * pause, so a whole squad shooting at one of them does not cut it down at once.
 */
public final class Hits {
	private Hits() {}

	/** Call right before hurting {@code target} with a weapon. */
	public static void clearPause(Entity target) {
		target.setInvulnerableTime(0);
		if (target instanceof LivingEntity living && !(living instanceof SoldierEntity soldier && soldier.role().elite)) {
			living.damageCooldownTime = 0;
		}
	}
}
