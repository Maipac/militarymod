package de.militarymod;

import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.damagesource.DamageType;
import net.minecraft.world.entity.Entity;

public final class ModDamageTypes {
	public static final ResourceKey<DamageType> BULLET = ResourceKey.create(Registries.DAMAGE_TYPE, MilitaryMod.id("bullet"));
	/** Heavy aircraft cannon (the ground attacker's rotary cannon): armour-piercing, so the vehicles do not scale it down like small arms. */
	public static final ResourceKey<DamageType> CANNON = ResourceKey.create(Registries.DAMAGE_TYPE, MilitaryMod.id("cannon"));

	private ModDamageTypes() {}

	public static DamageSource bullet(ServerLevel level, Entity shooter) {
		return new DamageSource(level.registryAccess().lookupOrThrow(Registries.DAMAGE_TYPE).getOrThrow(BULLET), shooter, shooter);
	}

	public static DamageSource cannon(ServerLevel level, Entity shooter) {
		return new DamageSource(level.registryAccess().lookupOrThrow(Registries.DAMAGE_TYPE).getOrThrow(CANNON), shooter, shooter);
	}
}
