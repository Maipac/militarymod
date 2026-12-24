package de.militarymod.mixin.client;

import de.militarymod.client.BomberCamera;
import de.militarymod.client.ChaseZoom;
import de.militarymod.client.GunshipView;
import de.militarymod.client.ScopeState;
import net.minecraft.client.Minecraft;
import net.minecraft.client.MouseHandler;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Mouse wheel changes the scope magnification, the station zoom or the camera distance of an aircraft instead of the hotbar slot. */
@Mixin(MouseHandler.class)
public abstract class SniperScrollMixin {
	@Inject(method = "onScroll", at = @At("HEAD"), cancellable = true)
	private void militarymod$scopeZoom(long handle, double xoffset, double yoffset, CallbackInfo ci) {
		Minecraft mc = Minecraft.getInstance();
		if (mc.gui.screen() == null && ScopeState.sniperScoped(mc.player) && yoffset != 0.0) {
			ScopeState.scroll(yoffset);
			ci.cancel();
		} else if (mc.gui.screen() == null && GunshipView.atStation(mc.player) && yoffset != 0.0) {
			GunshipView.scroll(yoffset);
			ci.cancel();
		} else if (mc.gui.screen() == null && BomberCamera.sightOn() && BomberCamera.piloting(mc.player) && yoffset != 0.0) {
			BomberCamera.scroll(yoffset);
			ci.cancel();
		} else if (mc.gui.screen() == null && ChaseZoom.takesWheel(mc) && yoffset != 0.0) {
			ChaseZoom.scroll(mc.player, yoffset);
			ci.cancel();
		}
	}
}
