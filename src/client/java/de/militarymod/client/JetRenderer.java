package de.militarymod.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import de.militarymod.MilitaryMod;
import de.militarymod.entity.FighterJetEntity;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.MobRenderer;
import net.minecraft.resources.Identifier;
import net.minecraft.util.Mth;
import net.minecraft.world.phys.AABB;

public class JetRenderer extends MobRenderer<FighterJetEntity, JetRenderState, JetModel> {
	private static final Identifier TEXTURE = MilitaryMod.id("textures/entity/fighter_jet.png");

	public JetRenderer(EntityRendererProvider.Context context) {
		super(context, new JetModel(context.bakeLayer(JetModel.LAYER)), 2.4F);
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
	public void extractRenderState(FighterJetEntity entity, JetRenderState state, float partialTicks) {
		super.extractRenderState(entity, state, partialTicks);
		state.roll = Mth.lerp(partialTicks, entity.rollO, entity.roll);
		state.gearDown = entity.gearDown;
		state.rockets = entity.rockets();
		state.bombs = entity.bombs();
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
	protected AABB getBoundingBoxForCulling(FighterJetEntity entity, float partialTicks) {
		return super.getBoundingBoxForCulling(entity, partialTicks).inflate(3.5);
	}

	@Override
	protected float getFlipDegrees() {
		return 0.0F;
	}
}
