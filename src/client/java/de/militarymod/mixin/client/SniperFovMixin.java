package de.militarymod.mixin.client;

import de.militarymod.client.GunshipView;
import de.militarymod.client.ScopeState;
import net.minecraft.client.player.AbstractClientPlayer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** The sniper scope really magnifies (vanilla only zooms while an item is being used). */
@Mixin(AbstractClientPlayer.class)
public abstract class SniperFovMixin {
	@Inject(method = "getFieldOfViewModifier", at = @At("HEAD"), cancellable = true)
	private void militarymod$sniperZoom(boolean firstPerson, float effectScale, CallbackInfoReturnable<Float> cir) {
		AbstractClientPlayer self = (AbstractClientPlayer) (Object) this;
		if (firstPerson && ScopeState.sniperScoped(self)) {
			cir.setReturnValue(1.0F / ScopeState.zoom());
		} else if (firstPerson && GunshipView.atStation(self)) {
			cir.setReturnValue(1.0F / GunshipView.zoom());
		}
	}
}
