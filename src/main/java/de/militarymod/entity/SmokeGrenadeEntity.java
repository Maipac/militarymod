package de.militarymod.entity;

import de.militarymod.item.ModItems;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.Item;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;

/** Smoke grenade: bounces like the fragmentation grenade and, after a short fuse, covers the area with thick smoke. */
public class SmokeGrenadeEntity extends GrenadeEntity {
	public SmokeGrenadeEntity(EntityType<? extends SmokeGrenadeEntity> type, Level level) {
		super(type, level);
	}

	public SmokeGrenadeEntity(Level level, LivingEntity owner) {
		super(ModEntities.SMOKE_GRENADE, owner, level, ModItems.SMOKE_GRENADE.getDefaultInstance());
	}

	@Override
	protected Item getDefaultItem() {
		return ModItems.SMOKE_GRENADE;
	}

	@Override
	protected int fuseTicks() {
		return 30;
	}

	@Override
	protected void detonate(ServerLevel level) {
		SmokeScreens.create(level, new Vec3(this.getX(), this.getY(), this.getZ()));
	}
}
