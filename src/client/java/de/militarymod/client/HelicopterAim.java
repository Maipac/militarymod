package de.militarymod.client;

import de.militarymod.entity.AttackHelicopterEntity;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.world.entity.projectile.ProjectileUtil;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.EntityHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import org.jspecify.annotations.Nullable;

/** Picks the point a crew member of the helicopter aims at, so the server can fire at exactly what he sees. */
final class HelicopterAim {
	static final double RANGE = 400.0;

	private HelicopterAim() {}

	/** A creature under the crosshair, else the ground or wall; null when looking at the sky. */
	static @Nullable Vec3 target(LocalPlayer p, AttackHelicopterEntity heli) {
		Vec3 eye = p.getEyePosition();
		Vec3 look = p.getViewVector(1.0F);
		BlockHitResult hit = p.level().clip(new ClipContext(eye, eye.add(look.scale(RANGE)), ClipContext.Block.COLLIDER, ClipContext.Fluid.ANY, p));
		Vec3 end = hit.getType() == HitResult.Type.MISS ? eye.add(look.scale(RANGE)) : hit.getLocation();
		EntityHitResult entity = ProjectileUtil.getEntityHitResult(p.level(), p, eye, end, new AABB(eye, end).inflate(1.0),
			e -> e.getRootVehicle() != heli && e.isPickable() && !e.isSpectator(), 0.3F);
		if (entity != null) {
			return entity.getEntity().getBoundingBox().getCenter();
		}
		return hit.getType() == HitResult.Type.MISS ? null : hit.getLocation();
	}
}
