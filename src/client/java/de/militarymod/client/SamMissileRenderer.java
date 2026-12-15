package de.militarymod.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import de.militarymod.entity.SamMissile;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.state.level.CameraRenderState;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.Identifier;

/** SAM: slim white missile, rendered with the long-range missile model. */
public class SamMissileRenderer extends EntityRenderer<SamMissile, MissileRenderState> {
	private static final Identifier TEXTURE = de.militarymod.MilitaryMod.id("textures/entity/sam_missile.png");
	private final MissileModel model;

	public SamMissileRenderer(EntityRendererProvider.Context context) {
		super(context);
		this.model = new MissileModel(context.bakeLayer(MissileModel.LAYER));
	}

	@Override
	protected int getBlockLightLevel(SamMissile entity, BlockPos pos) {
		return 15;
	}

	@Override
	public MissileRenderState createRenderState() {
		return new MissileRenderState();
	}

	@Override
	public void extractRenderState(SamMissile entity, MissileRenderState state, float partialTicks) {
		super.extractRenderState(entity, state, partialTicks);
		state.yRot = entity.getYRot(partialTicks);
		state.xRot = entity.getXRot(partialTicks);
		state.slim = entity.kind() != SamMissile.Kind.SAM;
	}

	@Override
	public void submit(MissileRenderState state, PoseStack poseStack, SubmitNodeCollector collector, CameraRenderState camera) {
		poseStack.pushPose();
		poseStack.rotateDegrees(Axis.YP, state.yRot);
		poseStack.rotateDegrees(Axis.XP, 90.0F - state.xRot);
		float girth = state.slim ? 0.3F : 0.5F;
		poseStack.scale(girth, state.slim ? 0.42F : 0.62F, girth);
		collector.submitModel(this.model, state, poseStack, TEXTURE, state.lightCoords, OverlayTexture.NO_OVERLAY, state.outlineColor);
		poseStack.popPose();
		super.submit(state, poseStack, collector, camera);
	}
}
