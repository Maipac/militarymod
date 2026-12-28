package de.militarymod.mixin;

import de.militarymod.item.ProtectiveGear;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.LivingEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** Helmet and Kevlar vest take part of every bullet, after the ordinary armour has had its share. */
@Mixin(LivingEntity.class)
public abstract class ProtectiveGearMixin {
	@Inject(method = "getDamageAfterArmorAbsorb", at = @At("RETURN"), cancellable = true)
	private void militarymod$bulletProtection(DamageSource source, float damage, CallbackInfoReturnable<Float> cir) {
		cir.setReturnValue(ProtectiveGear.afterProtection((LivingEntity) (Object) this, source, cir.getReturnValueF()));
	}
}
