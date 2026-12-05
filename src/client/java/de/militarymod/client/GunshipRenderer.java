package de.militarymod.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import de.militarymod.MilitaryMod;
import de.militarymod.entity.GunshipEntity;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.MobRenderer;
import net.minecraft.resources.Identifier;
import net.minecraft.util.Mth;
import net.minecraft.world.phys.AABB;

public class GunshipRenderer extends MobRenderer<GunshipEntity, GunshipRenderState, GunshipModel> {
	private static final Identifier TEXTURE = MilitaryMod.id("textures/entity/gunship.png");

	public GunshipRenderer(EntityRendererProvider.Context context) {
		super(context, new GunshipModel(context.bakeLayer(GunshipModel.LAYER)), 5.0F);
	}

	@Override
	public GunshipRenderState createRenderState() {
		return new GunshipRenderState();
	}

	@Override
	public Identifier getTextureLocation(GunshipRenderState state) {
		return TEXTURE;
	}

	@Override
	public void extractRenderState(GunshipEntity entity, GunshipRenderState state, float partialTicks) {
		super.extractRenderState(entity, state, partialTicks);
		state.roll = Mth.lerp(partialTicks, entity.rollO, entity.rollC);
		state.propAngle = Mth.lerp(partialTicks, entity.propAngleO, entity.propAngle);
		state.gearDown = entity.gearDown;
		state.rockets = entity.ammo(GunshipEntity.SEAT_COMMAND) > 0;
	}

	@Override
	protected void setupRotations(GunshipRenderState state, PoseStack poseStack, float bodyRot, float entityScale) {
		super.setupRotations(state, poseStack, bodyRot, entityScale);
		if (state.deathTime > 0.0F) {
			return;
		}
		float pivot = (float) GunshipEntity.MODEL_PIVOT.y;
		poseStack.translate(0.0F, pivot, 0.0F);
		poseStack.rotateDegrees(Axis.XP, -state.xRot);
		poseStack.rotateDegrees(Axis.ZP, state.roll);
		poseStack.translate(0.0F, -pivot, 0.0F);
	}

	@Override
	protected void scale(GunshipRenderState state, PoseStack poseStack) {
		poseStack.scale(GunshipModel.RENDER_SCALE, GunshipModel.RENDER_SCALE, GunshipModel.RENDER_SCALE);
	}

	@Override
	protected AABB getBoundingBoxForCulling(GunshipEntity entity, float partialTicks) {
		return super.getBoundingBoxForCulling(entity, partialTicks).inflate(16.0, 8.0, 16.0);
	}

	@Override
	protected float getFlipDegrees() {
		return 0.0F;
	}
}
