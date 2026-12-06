package de.militarymod.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import de.militarymod.MilitaryMod;
import de.militarymod.entity.StrikeJetEntity;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.MobRenderer;
import net.minecraft.resources.Identifier;
import net.minecraft.util.Mth;
import net.minecraft.world.phys.AABB;

/** Strike fighter; same pivot and rotations as the fighter jet. */
public class StrikeJetRenderer extends MobRenderer<StrikeJetEntity, JetRenderState, StrikeJetModel> {
	private static final Identifier TEXTURE = MilitaryMod.id("textures/entity/strike_jet.png");

	public StrikeJetRenderer(EntityRendererProvider.Context context) {
		super(context, new StrikeJetModel(context.bakeLayer(StrikeJetModel.LAYER)), 2.4F);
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
	public void extractRenderState(StrikeJetEntity entity, JetRenderState state, float partialTicks) {
		super.extractRenderState(entity, state, partialTicks);
		state.roll = Mth.lerp(partialTicks, entity.rollO, entity.roll);
		state.gearDown = entity.gearDown;
		state.missiles = entity.missiles();
	}

	@Override
	protected void setupRotations(JetRenderState state, PoseStack poseStack, float bodyRot, float entityScale) {
		super.setupRotations(state, poseStack, bodyRot, entityScale);
		if (state.deathTime > 0.0F) {
			return;
		}
		poseStack.translate(0.0F, 0.8F, 0.0F);
		poseStack.rotateDegrees(Axis.XP, -state.xRot);
		poseStack.rotateDegrees(Axis.ZP, state.roll);
		poseStack.translate(0.0F, -0.8F, 0.0F);
	}

	@Override
	protected AABB getBoundingBoxForCulling(StrikeJetEntity entity, float partialTicks) {
		return super.getBoundingBoxForCulling(entity, partialTicks).inflate(3.5);
	}

	@Override
	protected float getFlipDegrees() {
		return 0.0F;
	}
}
