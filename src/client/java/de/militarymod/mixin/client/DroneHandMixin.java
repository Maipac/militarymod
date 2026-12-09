package de.militarymod.mixin.client;

import de.militarymod.client.DroneClient;
import net.minecraft.client.renderer.GameRenderer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Looking through a drone's camera, the player's hand and held item must not hang in the picture. */
@Mixin(GameRenderer.class)
public abstract class DroneHandMixin {
	@Inject(method = "renderItemInHand", at = @At("HEAD"), cancellable = true)
	private void militarymod$noHand(CallbackInfo ci) {
		if (DroneClient.controlling()) {
			ci.cancel();
		}
	}
}
