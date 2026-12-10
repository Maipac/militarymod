package de.militarymod.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import de.militarymod.MilitaryMod;
import de.militarymod.entity.AttackHelicopterEntity;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.MobRenderer;
import net.minecraft.resources.Identifier;
import net.minecraft.util.Mth;
import net.minecraft.world.phys.AABB;

public class HelicopterRenderer extends MobRenderer<AttackHelicopterEntity, HelicopterRenderState, HelicopterModel> {
	private static final Identifier TEXTURE = MilitaryMod.id("textures/entity/attack_helicopter.png");

	public HelicopterRenderer(EntityRendererProvider.Context context) {
		super(context, new HelicopterModel(context.bakeLayer(HelicopterModel.LAYER)), 1.8F);
	}

	@Override
	public HelicopterRenderState createRenderState() {
		return new HelicopterRenderState();
	}

	@Override
	public Identifier getTextureLocation(HelicopterRenderState state) {
		return TEXTURE;
	}

	@Override
	public void extractRenderState(AttackHelicopterEntity entity, HelicopterRenderState state, float partialTicks) {
		super.extractRenderState(entity, state, partialTicks);
		state.roll = Mth.lerp(partialTicks, entity.rollO, entity.rollC);
		state.rotorAngle = Mth.lerp(partialTicks, entity.rotorAngleO, entity.rotorAngle);
		state.missiles = entity.missiles() > 0;
	}

	@Override
	protected void setupRotations(HelicopterRenderState state, PoseStack poseStack, float bodyRot, float entityScale) {
		super.setupRotations(state, poseStack, bodyRot, entityScale);
		if (state.deathTime > 0.0F) {
			return;
		}
		float pivot = (float) AttackHelicopterEntity.MODEL_PIVOT.y;
		poseStack.translate(0.0F, pivot, 0.0F);
		poseStack.rotateDegrees(Axis.XP, -state.xRot);
		poseStack.rotateDegrees(Axis.ZP, state.roll);
		poseStack.translate(0.0F, -pivot, 0.0F);
	}

	@Override
	protected AABB getBoundingBoxForCulling(AttackHelicopterEntity entity, float partialTicks) {
		// the rotor reaches six blocks to every side, the tail boom seven behind
		return super.getBoundingBoxForCulling(entity, partialTicks).inflate(7.0, 2.0, 7.0);
	}

	@Override
	protected float getFlipDegrees() {
		return 0.0F;
	}
}
