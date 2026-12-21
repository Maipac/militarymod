package de.militarymod.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import de.militarymod.MilitaryMod;
import de.militarymod.entity.TorpedoEntity;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.state.level.CameraRenderState;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.Identifier;

public class TorpedoRenderer extends EntityRenderer<TorpedoEntity, TorpedoRenderState> {
	private static final Identifier TEXTURE = MilitaryMod.id("textures/entity/torpedo.png");
	private final TorpedoModel model;

	public TorpedoRenderer(EntityRendererProvider.Context context) {
		super(context);
		this.model = new TorpedoModel(context.bakeLayer(TorpedoModel.LAYER));
	}

	@Override
	public TorpedoRenderState createRenderState() {
		return new TorpedoRenderState();
	}

	@Override
	public void extractRenderState(TorpedoEntity entity, TorpedoRenderState state, float partialTicks) {
		super.extractRenderState(entity, state, partialTicks);
		state.yRot = entity.getYRot(partialTicks);
		state.xRot = entity.getXRot(partialTicks);
	}

	@Override
	public void submit(TorpedoRenderState state, PoseStack poseStack, SubmitNodeCollector collector, CameraRenderState camera) {
		poseStack.pushPose();
		// the entity's position is the middle of the torpedo
		poseStack.translate(0.0F, 0.3F, 0.0F);
		poseStack.rotateDegrees(Axis.YP, state.yRot);
		poseStack.rotateDegrees(Axis.XP, 90.0F - state.xRot);
		poseStack.scale(1.3F, 1.3F, 1.3F);
		collector.submitModel(this.model, state, poseStack, TEXTURE, state.lightCoords, OverlayTexture.NO_OVERLAY, state.outlineColor);
		poseStack.popPose();
		super.submit(state, poseStack, collector, camera);
	}
}
