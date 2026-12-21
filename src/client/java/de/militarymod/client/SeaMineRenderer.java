package de.militarymod.client;

import com.mojang.blaze3d.vertex.PoseStack;
import de.militarymod.MilitaryMod;
import de.militarymod.entity.SeaMineEntity;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.state.level.CameraRenderState;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.Identifier;

public class SeaMineRenderer extends EntityRenderer<SeaMineEntity, SeaMineRenderState> {
	private static final Identifier TEXTURE = MilitaryMod.id("textures/entity/sea_mine.png");
	private final SeaMineModel model;

	public SeaMineRenderer(EntityRendererProvider.Context context) {
		super(context);
		this.model = new SeaMineModel(context.bakeLayer(SeaMineModel.LAYER));
	}

	@Override
	public SeaMineRenderState createRenderState() {
		return new SeaMineRenderState();
	}

	@Override
	public void submit(SeaMineRenderState state, PoseStack poseStack, SubmitNodeCollector collector, CameraRenderState camera) {
		poseStack.pushPose();
		// the body is a bit bigger than a block and rides a little on the swell
		poseStack.translate(0.0F, 0.5F + (float) Math.sin(state.ageInTicks * 0.1F) * 0.04F, 0.0F);
		poseStack.scale(1.3F, 1.3F, 1.3F);
		collector.submitModel(this.model, state, poseStack, TEXTURE, state.lightCoords, OverlayTexture.NO_OVERLAY, state.outlineColor);
		poseStack.popPose();
		super.submit(state, poseStack, collector, camera);
	}
}
