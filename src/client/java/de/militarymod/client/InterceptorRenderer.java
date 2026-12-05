package de.militarymod.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import de.militarymod.entity.InterceptorMissile;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.state.level.CameraRenderState;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.core.BlockPos;

/** Interceptor: a small white missile, rendered with the long-range missile model. */
public class InterceptorRenderer extends EntityRenderer<InterceptorMissile, MissileRenderState> {
	private final MissileModel model;

	public InterceptorRenderer(EntityRendererProvider.Context context) {
		super(context);
		this.model = new MissileModel(context.bakeLayer(MissileModel.LAYER));
	}

	@Override
	protected int getBlockLightLevel(InterceptorMissile entity, BlockPos pos) {
		return 15;
	}

	@Override
	public MissileRenderState createRenderState() {
		return new MissileRenderState();
	}

	@Override
	public void extractRenderState(InterceptorMissile entity, MissileRenderState state, float partialTicks) {
		super.extractRenderState(entity, state, partialTicks);
		state.yRot = entity.getYRot(partialTicks);
		state.xRot = entity.getXRot(partialTicks);
	}

	@Override
	public void submit(MissileRenderState state, PoseStack poseStack, SubmitNodeCollector collector, CameraRenderState camera) {
		poseStack.pushPose();
		poseStack.rotateDegrees(Axis.YP, state.yRot);
		poseStack.rotateDegrees(Axis.XP, 90.0F - state.xRot);
		poseStack.scale(0.55F, 0.55F, 0.55F);
		collector.submitModel(this.model, state, poseStack, MissileRenderer.INTERCEPTOR, state.lightCoords, OverlayTexture.NO_OVERLAY, state.outlineColor);
		poseStack.popPose();
		super.submit(state, poseStack, collector, camera);
	}
}
