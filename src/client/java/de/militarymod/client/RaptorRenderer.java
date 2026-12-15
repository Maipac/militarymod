package de.militarymod.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import de.militarymod.MilitaryMod;
import de.militarymod.entity.RaptorEntity;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.MobRenderer;
import net.minecraft.resources.Identifier;
import net.minecraft.util.Mth;
import net.minecraft.world.phys.AABB;

/** The air superiority fighter: pitches and rolls around the point the pilot's eye is attached to (see {@link RaptorEntity#RAPTOR_PIVOT}). */
public class RaptorRenderer extends MobRenderer<RaptorEntity, JetRenderState, RaptorModel> {
	private static final Identifier TEXTURE = MilitaryMod.id("textures/entity/raptor.png");

	public RaptorRenderer(EntityRendererProvider.Context context) {
		super(context, new RaptorModel(context.bakeLayer(RaptorModel.LAYER)), 2.6F);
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
	public void extractRenderState(RaptorEntity entity, JetRenderState state, float partialTicks) {
		super.extractRenderState(entity, state, partialTicks);
		state.roll = Mth.lerp(partialTicks, entity.rollO, entity.roll);
		state.gearDown = entity.gearDown;
	}

	@Override
	protected void setupRotations(JetRenderState state, PoseStack poseStack, float bodyRot, float entityScale) {
		super.setupRotations(state, poseStack, bodyRot, entityScale);
		if (state.deathTime > 0.0F) {
			return;
		}
		float pivot = (float) RaptorEntity.RAPTOR_PIVOT.y;
		poseStack.translate(0.0F, pivot, 0.0F);
		poseStack.rotateDegrees(Axis.XP, -state.xRot);
		poseStack.rotateDegrees(Axis.ZP, state.roll);
		poseStack.translate(0.0F, -pivot, 0.0F);
	}

	@Override
	protected AABB getBoundingBoxForCulling(RaptorEntity entity, float partialTicks) {
		return super.getBoundingBoxForCulling(entity, partialTicks).inflate(6.0);
	}

	@Override
	protected float getFlipDegrees() {
		return 0.0F;
	}
}
