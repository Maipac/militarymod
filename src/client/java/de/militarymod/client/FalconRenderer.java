package de.militarymod.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import de.militarymod.MilitaryMod;
import de.militarymod.entity.DroneEntity;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.MobRenderer;
import net.minecraft.resources.Identifier;
import net.minecraft.util.Mth;
import net.minecraft.world.phys.AABB;

/** Falcon loitering drone: pitches with its flight path and banks into the turns like the jets do. */
public class FalconRenderer extends MobRenderer<DroneEntity, FalconRenderState, FalconModel> {
	static final Identifier TEXTURE = MilitaryMod.id("textures/entity/falcon_drone.png");

	public FalconRenderer(EntityRendererProvider.Context context) {
		super(context, new FalconModel(context.bakeLayer(FalconModel.LAYER)), 0.3F);
	}

	@Override
	public FalconRenderState createRenderState() {
		return new FalconRenderState();
	}

	@Override
	public Identifier getTextureLocation(FalconRenderState state) {
		return TEXTURE;
	}

	@Override
	public void extractRenderState(DroneEntity entity, FalconRenderState state, float partialTicks) {
		super.extractRenderState(entity, state, partialTicks);
		state.rotor = Mth.lerp(partialTicks, entity.rotorO, entity.rotor);
		state.roll = Mth.lerp(partialTicks, entity.rollO, entity.roll);
	}

	@Override
	protected void setupRotations(FalconRenderState state, PoseStack poseStack, float bodyRot, float entityScale) {
		super.setupRotations(state, poseStack, bodyRot, entityScale);
		if (state.deathTime > 0.0F) {
			return;
		}
		poseStack.translate(0.0F, 0.25F, 0.0F);
		poseStack.rotateDegrees(Axis.XP, -state.xRot);
		poseStack.rotateDegrees(Axis.ZP, state.roll);
		poseStack.translate(0.0F, -0.25F, 0.0F);
	}

	@Override
	protected AABB getBoundingBoxForCulling(DroneEntity entity, float partialTicks) {
		return super.getBoundingBoxForCulling(entity, partialTicks).inflate(2.0);
	}

	@Override
	protected float getFlipDegrees() {
		return 0.0F;
	}
}
