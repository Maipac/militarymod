package de.militarymod.mixin.client;

import de.militarymod.client.DroneClient;
import net.minecraft.client.Minecraft;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** While the player looks through a drone, clicks are drone controls and must not hit, mine or use anything with the body. */
@Mixin(Minecraft.class)
public abstract class DroneClickMixin {
	@Inject(method = "startAttack", at = @At("HEAD"), cancellable = true)
	private void militarymod$noAttack(CallbackInfoReturnable<Boolean> cir) {
		if (DroneClient.controlling()) {
			cir.setReturnValue(false);
		}
	}

	@Inject(method = "continueAttack", at = @At("HEAD"), cancellable = true)
	private void militarymod$noMining(boolean down, CallbackInfo ci) {
		if (DroneClient.controlling()) {
			ci.cancel();
		}
	}

	@Inject(method = "startUseItem", at = @At("HEAD"), cancellable = true)
	private void militarymod$noUse(CallbackInfo ci) {
		if (DroneClient.controlling()) {
			ci.cancel();
		}
	}

	@Inject(method = "pickBlockOrEntity", at = @At("HEAD"), cancellable = true)
	private void militarymod$noPick(CallbackInfo ci) {
		if (DroneClient.controlling()) {
			ci.cancel();
		}
	}
}
