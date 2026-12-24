package de.militarymod.mixin.client;

import de.militarymod.client.BomberCamera;
import de.militarymod.client.ChaseZoom;
import net.minecraft.client.Camera;
import net.minecraft.client.Minecraft;
import net.minecraft.world.phys.Vec3;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Once vanilla has placed the camera: lets the heavy bomber's bomb-sight camera take over position and view direction,
 * or pulls the chase camera of an aircraft further back than vanilla can.
 */
@Mixin(Camera.class)
public abstract class BomberCameraMixin {
	@Shadow
	private boolean detached;

	@Shadow
	protected abstract void setRotation(float yRot, float xRot);

	@Shadow
	protected abstract void setPosition(Vec3 position);

	@Shadow
	protected abstract void move(float forwards, float up, float right);

	@Inject(method = "alignWithEntity", at = @At("TAIL"))
	private void militarymod$bombSight(float partialTicks, CallbackInfo ci) {
		BomberCamera.Pose pose = BomberCamera.pose(partialTicks);
		if (pose != null) {
			this.detached = true;
			this.setRotation(pose.yRot(), pose.xRot());
			this.setPosition(pose.position());
		} else if (this.detached) {
			// chase view: the vanilla camera distance attribute stops at 32 blocks, the mouse wheel goes further
			float extra = ChaseZoom.extra(Minecraft.getInstance().player);
			if (extra > 0.0F) {
				this.move(-extra, 0.0F, 0.0F);
			}
		}
	}
}
