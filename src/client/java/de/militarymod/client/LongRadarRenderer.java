package de.militarymod.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import de.militarymod.MilitaryMod;
import de.militarymod.block.LongRadarBlock;
import de.militarymod.block.LongRadarBlockEntity;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.blockentity.BlockEntityRenderer;
import net.minecraft.client.renderer.blockentity.BlockEntityRendererProvider;
import net.minecraft.client.renderer.blockentity.state.BlockEntityRenderState;
import net.minecraft.client.renderer.feature.ModelFeatureRenderer;
import net.minecraft.client.renderer.state.level.CameraRenderState;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.Identifier;
import net.minecraft.util.Unit;
import net.minecraft.world.phys.Vec3;
import org.jspecify.annotations.Nullable;

/** Turns the dish on top of the tower slowly, twice as fast while the radar has a foreign contact. */
public class LongRadarRenderer implements BlockEntityRenderer<LongRadarBlockEntity, LongRadarRenderer.State> {
	private static final Identifier TEXTURE = MilitaryMod.id("textures/entity/long_radar.png");

	public static class State extends BlockEntityRenderState {
		float angle;
	}

	private final LongRadarModel model;

	public LongRadarRenderer(BlockEntityRendererProvider.Context context) {
		this.model = new LongRadarModel(context.bakeLayer(LongRadarModel.LAYER));
	}

	@Override
	public State createRenderState() {
		return new State();
	}

	@Override
	public void extractRenderState(LongRadarBlockEntity be, State state, float partialTicks, Vec3 cameraPosition,
		ModelFeatureRenderer.@Nullable CrumblingOverlay breakProgress) {
		BlockEntityRenderer.super.extractRenderState(be, state, partialTicks, cameraPosition, breakProgress);
		float t = be.getLevel() != null ? be.getLevel().getGameTime() + partialTicks : 0.0F;
		boolean alert = be.getBlockState().hasProperty(LongRadarBlock.ALERT) && be.getBlockState().getValue(LongRadarBlock.ALERT);
		state.angle = (t * (alert ? 6.0F : 3.0F)) % 360.0F;
	}

	@Override
	public void submit(State state, PoseStack poseStack, SubmitNodeCollector collector, CameraRenderState camera) {
		poseStack.pushPose();
		// the block entity sits in the lower half: the dish stands on top of the upper half
		poseStack.translate(0.5, 2.0, 0.5);
		poseStack.rotateDegrees(Axis.YP, state.angle);
		collector.submitModel(this.model, Unit.INSTANCE, poseStack, TEXTURE, state.lightCoords, OverlayTexture.NO_OVERLAY, 0);
		poseStack.popPose();
	}

	@Override
	public boolean shouldRenderOffScreen() {
		return true;
	}
}
