package de.militarymod.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import de.militarymod.MilitaryMod;
import de.militarymod.block.CramBlockEntity;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.blockentity.BlockEntityRenderer;
import net.minecraft.client.renderer.blockentity.BlockEntityRendererProvider;
import net.minecraft.client.renderer.blockentity.state.BlockEntityRenderState;
import net.minecraft.client.renderer.feature.ModelFeatureRenderer;
import net.minecraft.client.renderer.state.level.CameraRenderState;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.Identifier;
import net.minecraft.world.phys.Vec3;
import org.jspecify.annotations.Nullable;

/** Turns the C-RAM towards its synced target and spins its barrels while it shoots. */
public class CramRenderer implements BlockEntityRenderer<CramBlockEntity, CramRenderer.State> {
	private static final Identifier TEXTURE = MilitaryMod.id("textures/entity/cram.png");

	public static class State extends BlockEntityRenderState {
		float yaw;
		float pitch;
		float spin;
	}

	private final CramModel model;

	public CramRenderer(BlockEntityRendererProvider.Context context) {
		this.model = new CramModel(context.bakeLayer(CramModel.LAYER));
	}

	@Override
	public State createRenderState() {
		return new State();
	}

	@Override
	public void extractRenderState(CramBlockEntity be, State state, float partialTicks, Vec3 cameraPosition,
		ModelFeatureRenderer.@Nullable CrumblingOverlay breakProgress) {
		BlockEntityRenderer.super.extractRenderState(be, state, partialTicks, cameraPosition, breakProgress);
		if (be.getLevel() != null) {
			be.clientAim(be.getLevel(), partialTicks);
		}
		state.yaw = be.clientYaw;
		state.pitch = be.clientPitch;
		state.spin = be.clientSpin;
	}

	@Override
	public void submit(State state, PoseStack poseStack, SubmitNodeCollector collector, CameraRenderState camera) {
		poseStack.pushPose();
		poseStack.translate(0.5, 0.5, 0.5);
		poseStack.rotateDegrees(Axis.YP, state.yaw);
		collector.submitModel(this.model, state, poseStack, TEXTURE, state.lightCoords, OverlayTexture.NO_OVERLAY, 0);
		poseStack.popPose();
	}

	@Override
	public boolean shouldRenderOffScreen() {
		return true;
	}
}
