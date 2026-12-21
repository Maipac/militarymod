package de.militarymod.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import de.militarymod.MilitaryMod;
import de.militarymod.entity.TransportPlaneEntity;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.MobRenderer;
import net.minecraft.resources.Identifier;
import net.minecraft.util.Mth;
import net.minecraft.world.phys.AABB;

/** Transport plane: drawn at twice the size of its model, pitching and rolling around the middle of the cargo bay. */
public class TransportRenderer extends MobRenderer<TransportPlaneEntity, JetRenderState, TransportModel> {
	private static final Identifier TEXTURE = MilitaryMod.id("textures/entity/transport_plane.png");

	public TransportRenderer(EntityRendererProvider.Context context) {
		super(context, new TransportModel(context.bakeLayer(TransportModel.LAYER)), 4.5F);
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
	public void extractRenderState(TransportPlaneEntity entity, JetRenderState state, float partialTicks) {
		super.extractRenderState(entity, state, partialTicks);
		state.roll = Mth.lerp(partialTicks, entity.rollO, entity.roll);
		state.gearDown = entity.gearDown;
		state.speed = (float) entity.clientSpeed;
		state.ramp = entity.rampAmount(partialTicks);
	}

	@Override
	protected void setupRotations(JetRenderState state, PoseStack poseStack, float bodyRot, float entityScale) {
		super.setupRotations(state, poseStack, bodyRot, entityScale);
		if (state.deathTime > 0.0F) {
			return;
		}
		poseStack.translate(0.0F, 3.0F, 0.0F);
		poseStack.rotateDegrees(Axis.XP, -state.xRot);
		poseStack.rotateDegrees(Axis.ZP, state.roll);
		poseStack.translate(0.0F, -3.0F, 0.0F);
	}

	@Override
	protected AABB getBoundingBoxForCulling(TransportPlaneEntity entity, float partialTicks) {
		return super.getBoundingBoxForCulling(entity, partialTicks).inflate(24.0);
	}

	@Override
	protected void scale(JetRenderState state, PoseStack poseStack) {
		super.scale(state, poseStack);
		poseStack.scale(2.0F, 2.0F, 2.0F);
	}

	@Override
	protected float getFlipDegrees() {
		return 0.0F;
	}
}
