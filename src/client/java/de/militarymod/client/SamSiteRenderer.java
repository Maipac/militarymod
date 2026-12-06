package de.militarymod.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import de.militarymod.MilitaryMod;
import de.militarymod.block.SamSiteBlockEntity;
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

/** Turns the SAM launcher towards its synced target and spins the search radar. */
public class SamSiteRenderer implements BlockEntityRenderer<SamSiteBlockEntity, SamSiteRenderer.State> {
	private static final Identifier TEXTURE = MilitaryMod.id("textures/entity/sam_launcher.png");

	public static class State extends BlockEntityRenderState {
		float yaw;
		float pitch;
		float radar;
		int loaded;
	}

	private final SamLauncherModel model;

	public SamSiteRenderer(BlockEntityRendererProvider.Context context) {
		this.model = new SamLauncherModel(context.bakeLayer(SamLauncherModel.LAYER));
	}

	@Override
	public State createRenderState() {
		return new State();
	}

	@Override
	public void extractRenderState(SamSiteBlockEntity be, State state, float partialTicks, Vec3 cameraPosition,
		ModelFeatureRenderer.@Nullable CrumblingOverlay breakProgress) {
		BlockEntityRenderer.super.extractRenderState(be, state, partialTicks, cameraPosition, breakProgress);
		if (be.getLevel() != null) {
			be.clientAim(be.getLevel(), partialTicks);
		}
		state.yaw = be.clientYaw;
		state.pitch = be.clientPitch;
		state.radar = be.clientRadar;
		state.loaded = Math.min(4, be.ammo());
	}

	@Override
	public void submit(State state, PoseStack poseStack, SubmitNodeCollector collector, CameraRenderState camera) {
		poseStack.pushPose();
		poseStack.translate(0.5, 6.0 / 16.0, 0.5);
		poseStack.rotateDegrees(Axis.YP, state.yaw);
		collector.submitModel(this.model, state, poseStack, TEXTURE, state.lightCoords, OverlayTexture.NO_OVERLAY, 0);
		poseStack.popPose();
	}

	@Override
	public boolean shouldRenderOffScreen() {
		return true;
	}
}
