package de.militarymod.mixin;

import de.militarymod.entity.ParachuteEntity;
import de.militarymod.entity.TransportPlaneEntity;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Player;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * Shift lets a player leave a vehicle. In a transport plane in the air that only works with the ramp open (then it is the jump),
 * and under a parachute only close to the ground (a harness is not something to cut open at 100 blocks).
 */
@Mixin(Player.class)
public abstract class PlayerRidingMixin {
	@Inject(method = "wantsToStopRiding", at = @At("HEAD"), cancellable = true)
	private void militarymod$keepSeated(CallbackInfoReturnable<Boolean> cir) {
		Player self = (Player) (Object) this;
		Entity vehicle = self.getVehicle();
		if (vehicle instanceof TransportPlaneEntity plane && self.isShiftKeyDown() && !plane.mayLeave(self)
			|| vehicle instanceof ParachuteEntity chute && self.isShiftKeyDown() && !chute.mayLeave(self)) {
			cir.setReturnValue(false);
		}
	}
}
