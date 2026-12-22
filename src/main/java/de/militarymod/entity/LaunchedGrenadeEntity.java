package de.militarymod.entity;

import de.militarymod.item.ModItems;
import de.militarymod.team.Teams;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.EntityHitResult;

/** A grenade from a grenade launcher: goes off where it hits. Soldiers' grenades never damage blocks. */
public class LaunchedGrenadeEntity extends GrenadeEntity {
	private boolean gone;

	public LaunchedGrenadeEntity(EntityType<? extends LaunchedGrenadeEntity> type, Level level) {
		super(type, level);
	}

	public LaunchedGrenadeEntity(Level level, LivingEntity owner) {
		super(ModEntities.LAUNCHED_GRENADE, owner, level, ModItems.GRENADE.getDefaultInstance());
	}

	@Override
	protected int fuseTicks() {
		return 120;
	}

	@Override
	protected boolean canHitEntity(Entity entity) {
		// flies past friends of whoever fired it
		return super.canHitEntity(entity) && !(this.getOwner() instanceof LivingEntity owner && Teams.isFriend(Teams.of((Entity) owner), entity));
	}

	@Override
	protected void detonate(ServerLevel level) {
		if (!gone) {
			gone = true;
			level.explode(this, this.getX(), this.getY() + 0.2, this.getZ(), 2.6F, false,
				this.getOwner() instanceof Player ? Level.ExplosionInteraction.MOB : Level.ExplosionInteraction.NONE);
		}
	}

	@Override
	protected void onHitBlock(BlockHitResult hit) {
		if (this.level() instanceof ServerLevel level) {
			this.setPos(hit.getLocation());
			detonate(level);
			this.discard();
		}
	}

	@Override
	protected void onHitEntity(EntityHitResult hit) {
		if (this.level() instanceof ServerLevel level) {
			detonate(level);
			this.discard();
		}
	}
}
