package de.militarymod.mixin;

import de.militarymod.item.ModItems;
import net.minecraft.world.entity.player.Player;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** Sneaking with a sniper rifle (or using the guided launcher) zooms in like a spyglass. */
@Mixin(Player.class)
public abstract class PlayerScopingMixin {
	@Inject(method = "isScoping", at = @At("HEAD"), cancellable = true)
	private void militarymod$scope(CallbackInfoReturnable<Boolean> cir) {
		Player self = (Player) (Object) this;
		if (self.isShiftKeyDown() && self.getMainHandItem().is(ModItems.SNIPER_RIFLE)) {
			cir.setReturnValue(true);
		} else if (self.isUsingItem() && (self.getUseItem().is(ModItems.GUIDED_MISSILE_LAUNCHER) || self.getUseItem().is(ModItems.TARGET_DESIGNATOR))) {
			cir.setReturnValue(true);
		}
	}
}
