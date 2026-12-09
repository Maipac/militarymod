package de.militarymod.entity;

import de.militarymod.item.ModItems;
import net.minecraft.core.Direction;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.projectile.throwableitemprojectile.ThrowableItemProjectile;
import net.minecraft.world.item.Item;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.EntityHitResult;
import net.minecraft.world.phys.Vec3;

/** Fragmentation hand grenade: bounces, explodes after a 2.5 s fuse. */
public class GrenadeEntity extends ThrowableItemProjectile {
	public static final int FUSE = 50;

	public GrenadeEntity(EntityType<? extends GrenadeEntity> type, Level level) {
		super(type, level);
	}

	public GrenadeEntity(Level level, LivingEntity owner) {
		super(ModEntities.GRENADE, owner, level, ModItems.GRENADE.getDefaultInstance());
	}

	protected GrenadeEntity(EntityType<? extends GrenadeEntity> type, LivingEntity owner, Level level, ItemStack stack) {
		super(type, owner, level, stack);
	}

	/** Ticks until the grenade goes off. */
	protected int fuseTicks() {
		return FUSE;
	}

	/** The fuse has burnt down (server side). */
	protected void detonate(ServerLevel level) {
		level.explode(this, this.getX(), this.getY() + 0.2, this.getZ(), 2.5F, false, Level.ExplosionInteraction.MOB);
	}

	@Override
	protected Item getDefaultItem() {
		return ModItems.GRENADE;
	}

	@Override
	protected double getDefaultGravity() {
		return 0.05;
	}

	@Override
	public void tick() {
		super.tick();
		if (this.level().isClientSide()) {
			if (this.tickCount % 2 == 0) {
				this.level().addParticle(ParticleTypes.SMOKE, this.getX(), this.getY() + 0.1, this.getZ(), 0, 0.02, 0);
			}
		} else if (this.tickCount >= fuseTicks() && this.level() instanceof ServerLevel server) {
			detonate(server);
			this.discard();
		}
	}

	@Override
	protected void onHitBlock(BlockHitResult hit) {
		super.onHitBlock(hit);
		Vec3 v = this.getDeltaMovement();
		Direction.Axis axis = hit.getDirection().getAxis();
		double damp = 0.35;
		Vec3 bounced = switch (axis) {
			case X -> new Vec3(-v.x * damp, v.y * 0.6, v.z * 0.6);
			case Y -> new Vec3(v.x * 0.6, -v.y * damp, v.z * 0.6);
			case Z -> new Vec3(v.x * 0.6, v.y * 0.6, -v.z * damp);
		};
		if (bounced.lengthSqr() < 0.004) {
			bounced = Vec3.ZERO;
		} else if (v.lengthSqr() > 0.04) {
			this.playSound(SoundEvents.CHAIN_HIT, 0.6F, 1.6F);
		}
		this.setDeltaMovement(bounced);
		// nudge out of the block surface
		Vec3 n = new Vec3(hit.getDirection().getStepX(), hit.getDirection().getStepY(), hit.getDirection().getStepZ());
		this.setPos(hit.getLocation().add(n.scale(0.05)));
	}

	@Override
	protected void onHitEntity(EntityHitResult hit) {
		super.onHitEntity(hit);
		this.setDeltaMovement(this.getDeltaMovement().scale(-0.1));
	}
}
