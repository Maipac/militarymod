package de.militarymod.client;

import de.militarymod.MilitaryMod;
import de.militarymod.entity.TankEntity;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.MobRenderer;
import net.minecraft.resources.Identifier;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.LivingEntity;

public class TankRenderer extends MobRenderer<TankEntity, TankRenderState, TankModel> {
	private static final Identifier TEXTURE = MilitaryMod.id("textures/entity/tank.png");

	public TankRenderer(EntityRendererProvider.Context context) {
		super(context, new TankModel(context.bakeLayer(TankModel.LAYER)), 1.8F);
	}

	@Override
	public TankRenderState createRenderState() {
		return new TankRenderState();
	}

	@Override
	public Identifier getTextureLocation(TankRenderState state) {
		return TEXTURE;
	}

	@Override
	public void extractRenderState(TankEntity entity, TankRenderState state, float partialTicks) {
		super.extractRenderState(entity, state, partialTicks);
		LivingEntity gunner = entity.getControllingPassenger();
		if (gunner != null) {
			state.turretYaw = Mth.wrapDegrees(gunner.getViewYRot(partialTicks) - state.bodyRot);
			state.barrelPitch = Mth.clamp(gunner.getViewXRot(partialTicks), -25.0F, 10.0F);
		} else if (entity.aiTurret()) {
			// the gunnery of a garrison tank aims the turret
			state.turretYaw = Mth.wrapDegrees(entity.aiTurretYaw() - state.bodyRot);
			state.barrelPitch = entity.aiTurretPitch();
		} else {
			state.turretYaw = 0.0F;
			state.barrelPitch = 0.0F;
		}
	}

	@Override
	protected float getFlipDegrees() {
		return 0.0F;
	}
}
