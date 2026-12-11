package de.militarymod.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import de.militarymod.MilitaryMod;
import de.militarymod.entity.WarthogEntity;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.MobRenderer;
import net.minecraft.resources.Identifier;
import net.minecraft.util.Mth;
import net.minecraft.world.phys.AABB;

/** The A-10 style ground attacker: pitches and rolls around the point the pilot's eye is attached to (see {@link WarthogEntity#WARTHOG_PIVOT}). */
public class WarthogRenderer extends MobRenderer<WarthogEntity, JetRenderState, WarthogModel> {
	private static final Identifier TEXTURE = MilitaryMod.id("textures/entity/warthog.png");

	public WarthogRenderer(EntityRendererProvider.Context context) {
		super(context, new WarthogModel(context.bakeLayer(WarthogModel.LAYER)), 3.0F);
	}

	@Override
	public JetRenderState createRenderState() {
		return new JetRenderState();
	}

	@Override
	public Identifier getTextureLocation(JetRenderState state) {
		return TEXTURE;
	}

	@Override
	public void extractRenderState(WarthogEntity entity, JetRenderState state, float partialTicks) {
		super.extractRenderState(entity, state, partialTicks);
		state.roll = Mth.lerp(partialTicks, entity.rollO, entity.roll);
		state.gearDown = entity.gearDown;
		state.rockets = entity.rockets();
		state.bombs = entity.bombs();
		state.missiles = entity.missiles();
		state.gunAngle = Mth.lerp(partialTicks, entity.gunAngleO, entity.gunAngle);
	}

	@Override
	protected void setupRotations(JetRenderState state, PoseStack poseStack, float bodyRot, float entityScale) {
		super.setupRotations(state, poseStack, bodyRot, entityScale);
		if (state.deathTime > 0.0F) {
			return;
		}
		float pivot = (float) WarthogEntity.WARTHOG_PIVOT.y;
		poseStack.translate(0.0F, pivot, 0.0F);
		poseStack.rotateDegrees(Axis.XP, -state.xRot);
		poseStack.rotateDegrees(Axis.ZP, state.roll);
		poseStack.translate(0.0F, -pivot, 0.0F);
	}

	@Override
	protected AABB getBoundingBoxForCulling(WarthogEntity entity, float partialTicks) {
		return super.getBoundingBoxForCulling(entity, partialTicks).inflate(7.0);
	}

	@Override
	protected float getFlipDegrees() {
		return 0.0F;
	}
}
