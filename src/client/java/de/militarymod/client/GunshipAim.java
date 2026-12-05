package de.militarymod.client;

import de.militarymod.entity.GunshipEntity;
import net.minecraft.client.CameraType;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.projectile.ProjectileUtil;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.EntityHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import org.jspecify.annotations.Nullable;

/**
 * Ground-stabilised sensor for the gunship's weapon stations: the point on the ground under the crosshair stays
 * under it while the gunship circles, the mouse only moves that point. Also picks the aim point sent with a shot,
 * so the server can fire from its own (newer) position at exactly what the gunner sees.
 */
final class GunshipAim {
	static final double RANGE = 400.0;
	private static @Nullable Vec3 track;
	private static float leftYaw;
	private static float leftPitch;
	private static int shipId = -1;
	private static int seat = -1;

	private GunshipAim() {}

	static boolean stabilized() {
		return track != null;
	}

	/** End of the client tick: turn the view back onto the tracked point, keeping the mouse movement since the last tick. */
	static void tick(Minecraft mc) {
		LocalPlayer p = mc.player;
		if (p == null || !(p.getVehicle() instanceof GunshipEntity ship)) {
			track = null;
			shipId = -1;
			return;
		}
		int s = ship.seatOf(p);
		if (ship.getId() != shipId || s != seat) {
			track = null;
			shipId = ship.getId();
			seat = s;
			if (s > GunshipEntity.SEAT_PILOT && !mc.options.getCameraType().isFirstPerson()) {
				// a weapon station looks through its sensor camera: zoom and stabilisation need the first-person view
				mc.options.setCameraType(CameraType.FIRST_PERSON);
			}
		}
		if (s <= GunshipEntity.SEAT_PILOT) {
			track = null;
			return; // the pilot steers with the view
		}
		Vec3 eye = p.getEyePosition();
		if (track != null) {
			float mouseYaw = p.getYRot() - leftYaw;
			float mousePitch = p.getXRot() - leftPitch;
			Vec3 to = track.subtract(eye);
			float yaw = (float) (Mth.atan2(to.z, to.x) * Mth.RAD_TO_DEG) - 90.0F;
			float pitch = (float) -(Mth.atan2(to.y, to.horizontalDistance()) * Mth.RAD_TO_DEG);
			yaw = leftYaw + Mth.wrapDegrees(yaw - leftYaw);
			p.setYRot(yaw + mouseYaw);
			p.setXRot(Mth.clamp(pitch + mousePitch, -90.0F, 90.0F));
			p.setYHeadRot(p.getYRot());
		}
		BlockHitResult hit = clip(p, eye, p.getViewVector(1.0F));
		track = hit.getType() == HitResult.Type.MISS ? null : hit.getLocation();
		leftYaw = p.getYRot();
		leftPitch = p.getXRot();
	}

	/** What the gunner is aiming at: a creature under the crosshair, else the ground; null when looking at the sky. */
	static @Nullable Vec3 target(LocalPlayer p, GunshipEntity ship) {
		Vec3 eye = p.getEyePosition();
		Vec3 look = p.getViewVector(1.0F);
		BlockHitResult hit = clip(p, eye, look);
		Vec3 end = hit.getType() == HitResult.Type.MISS ? eye.add(look.scale(RANGE)) : hit.getLocation();
		EntityHitResult entity = ProjectileUtil.getEntityHitResult(p.level(), p, eye, end, new AABB(eye, end).inflate(1.0),
			e -> e.getRootVehicle() != ship && e.isPickable() && !e.isSpectator(), 0.3F);
		if (entity != null) {
			return entity.getEntity().getBoundingBox().getCenter();
		}
		return hit.getType() == HitResult.Type.MISS ? null : hit.getLocation();
	}

	private static BlockHitResult clip(LocalPlayer p, Vec3 eye, Vec3 look) {
		return p.level().clip(new ClipContext(eye, eye.add(look.scale(RANGE)), ClipContext.Block.COLLIDER, ClipContext.Fluid.ANY, p));
	}
}
