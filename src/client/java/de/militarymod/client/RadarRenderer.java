package de.militarymod.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import de.militarymod.MilitaryMod;
import de.militarymod.block.RadarStationBlock;
import de.militarymod.block.RadarStationBlockEntity;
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

/** Spins the antenna; twice as fast while a missile is tracked. */
public class RadarRenderer implements BlockEntityRenderer<RadarStationBlockEntity, RadarRenderer.State> {
	private static final Identifier TEXTURE = MilitaryMod.id("textures/entity/radar_dish.png");

	public static class State extends BlockEntityRenderState {
		float angle;
	}

	private final RadarDishModel model;

	public RadarRenderer(BlockEntityRendererProvider.Context context) {
		this.model = new RadarDishModel(context.bakeLayer(RadarDishModel.LAYER));
	}

	@Override
	public State createRenderState() {
		return new State();
	}

	@Override
	public void extractRenderState(RadarStationBlockEntity be, State state, float partialTicks, Vec3 cameraPosition,
		ModelFeatureRenderer.@Nullable CrumblingOverlay breakProgress) {
		BlockEntityRenderer.super.extractRenderState(be, state, partialTicks, cameraPosition, breakProgress);
		float t = be.getLevel() != null ? be.getLevel().getGameTime() + partialTicks : 0.0F;
		boolean alert = be.getBlockState().hasProperty(RadarStationBlock.ALERT) && be.getBlockState().getValue(RadarStationBlock.ALERT);
		state.angle = (t * (alert ? 9.0F : 4.0F)) % 360.0F;
	}

	@Override
	public void submit(State state, PoseStack poseStack, SubmitNodeCollector collector, CameraRenderState camera) {
		poseStack.pushPose();
		poseStack.translate(0.5, 1.0, 0.5);
		poseStack.rotateDegrees(Axis.YP, state.angle);
		collector.submitModel(this.model, Unit.INSTANCE, poseStack, TEXTURE, state.lightCoords, OverlayTexture.NO_OVERLAY, 0);
		poseStack.popPose();
	}

	@Override
	public boolean shouldRenderOffScreen() {
		return true;
	}
}
