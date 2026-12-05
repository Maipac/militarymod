package de.militarymod.client;

import com.mojang.blaze3d.vertex.PoseStack;
import de.militarymod.block.IcbmComplexBlock;
import de.militarymod.block.IcbmComplexBlockEntity;
import de.militarymod.missile.MissileType;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.blockentity.BlockEntityRenderer;
import net.minecraft.client.renderer.blockentity.BlockEntityRendererProvider;
import net.minecraft.client.renderer.blockentity.state.BlockEntityRenderState;
import net.minecraft.client.renderer.feature.ModelFeatureRenderer;
import net.minecraft.client.renderer.state.level.CameraRenderState;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.util.LightCoordsUtil;
import net.minecraft.world.phys.Vec3;
import org.jspecify.annotations.Nullable;

/** Draws the giant ICBM standing on its launch complex. */
public class IcbmComplexRenderer implements BlockEntityRenderer<IcbmComplexBlockEntity, IcbmComplexRenderer.State> {
	public static class State extends BlockEntityRenderState {
		boolean loaded;
	}

	private final MissileModel model;
	private final MissileRenderState modelState = new MissileRenderState();

	public IcbmComplexRenderer(BlockEntityRendererProvider.Context context) {
		this.model = new MissileModel(context.bakeLayer(MissileModel.LAYER));
	}

	@Override
	public State createRenderState() {
		return new State();
	}

	@Override
	public void extractRenderState(IcbmComplexBlockEntity be, State state, float partialTicks, Vec3 cameraPosition,
		ModelFeatureRenderer.@Nullable CrumblingOverlay breakProgress) {
		BlockEntityRenderer.super.extractRenderState(be, state, partialTicks, cameraPosition, breakProgress);
		state.loaded = be.getBlockState().getValue(IcbmComplexBlock.LOADED);
		if (be.getLevel() != null) {
			// the core block is solid, take the light from the open air beside the missile
			state.lightCoords = LightCoordsUtil.getLightCoords(be.getLevel(), be.getBlockPos().above(6).relative(be.getBlockState().getValue(IcbmComplexBlock.FACING).getOpposite(), 2));
		}
	}

	@Override
	public void submit(State state, PoseStack poseStack, SubmitNodeCollector collector, CameraRenderState camera) {
		if (!state.loaded) {
			return;
		}
		float s = MissileType.ICBM.renderScale * 1.6F;
		poseStack.pushPose();
		poseStack.translate(0.5, IcbmComplexBlock.MISSILE_BASE, 0.5);
		poseStack.scale(s, s, s);
		collector.submitModel(this.model, modelState, poseStack, MissileRenderer.texture(MissileType.ICBM), state.lightCoords, OverlayTexture.NO_OVERLAY, 0);
		poseStack.popPose();
	}

	@Override
	public boolean shouldRenderOffScreen() {
		return true;
	}

	@Override
	public int getViewDistance() {
		return 256;
	}
}
