package de.militarymod.client;

import com.mojang.blaze3d.vertex.PoseStack;
import de.militarymod.block.StrategicLauncherBlock;
import net.minecraft.core.BlockPos;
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

/** Draws the giant ICBM or satellite rocket standing on its launch complex or inside its silo. */
public class IcbmComplexRenderer implements BlockEntityRenderer<IcbmComplexBlockEntity, IcbmComplexRenderer.State> {
	public static class State extends BlockEntityRenderState {
		boolean loaded;
		MissileType type = MissileType.ICBM;
		Vec3 origin = Vec3.ZERO;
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
		var blockState = be.getBlockState();
		if (!(blockState.getBlock() instanceof StrategicLauncherBlock launcher)) {
			state.loaded = false;
			return;
		}
		state.type = StrategicLauncherBlock.payload(blockState);
		state.loaded = state.type != MissileType.NONE;
		state.origin = launcher.missileOrigin(blockState);
		if (be.getLevel() != null) {
			// the core block is solid, take the light from the air around the missile body
			state.lightCoords = LightCoordsUtil.getLightCoords(be.getLevel(), BlockPos.containing(Vec3.atLowerCornerOf(be.getBlockPos()).add(state.origin).add(0, 6, 0)));
		}
	}

	@Override
	public void submit(State state, PoseStack poseStack, SubmitNodeCollector collector, CameraRenderState camera) {
		if (!state.loaded) {
			return;
		}
		float s = MissileType.ICBM.renderScale * 1.6F;
		poseStack.pushPose();
		poseStack.translate(state.origin.x, state.origin.y, state.origin.z);
		poseStack.scale(s, s, s);
		collector.submitModel(this.model, modelState, poseStack, MissileRenderer.texture(state.type), state.lightCoords, OverlayTexture.NO_OVERLAY, 0);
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
