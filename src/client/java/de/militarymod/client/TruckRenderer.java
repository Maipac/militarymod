package de.militarymod.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import de.militarymod.MilitaryMod;
import de.militarymod.entity.MissileTruckEntity;
import de.militarymod.missile.MissileType;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.MobRenderer;
import net.minecraft.client.renderer.state.level.CameraRenderState;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.Identifier;

public class TruckRenderer extends MobRenderer<MissileTruckEntity, TruckRenderState, TruckModel> {
	private static final Identifier TEXTURE = MilitaryMod.id("textures/entity/missile_truck.png");
	private final MissileModel missile;
	private final MissileRenderState missileState = new MissileRenderState();
	private final FalconModel falcon;
	private final FalconRenderState falconState = new FalconRenderState();

	public TruckRenderer(EntityRendererProvider.Context context) {
		super(context, new TruckModel(context.bakeLayer(TruckModel.LAYER)), 1.8F);
		this.missile = new MissileModel(context.bakeLayer(MissileModel.LAYER));
		this.falcon = new FalconModel(context.bakeLayer(FalconModel.LAYER));
		this.falconState.fold = 1.0F;
	}

	@Override
	public TruckRenderState createRenderState() {
		return new TruckRenderState();
	}

	@Override
	public Identifier getTextureLocation(TruckRenderState state) {
		return TEXTURE;
	}

	@Override
	public void extractRenderState(MissileTruckEntity entity, TruckRenderState state, float partialTicks) {
		super.extractRenderState(entity, state, partialTicks);
		state.erect = Math.min(1.0F, entity.erect() / (float) MissileTruckEntity.ERECT_TICKS);
		for (int i = 0; i < MissileTruckEntity.SLOTS; i++) {
			state.slots[i] = entity.slot(i);
			state.drones[i] = entity.hasDrone(i);
		}
	}

	@Override
	public void submit(TruckRenderState state, PoseStack poseStack, SubmitNodeCollector collector, CameraRenderState camera) {
		super.submit(state, poseStack, collector, camera);
		poseStack.pushPose();
		poseStack.rotateDegrees(Axis.YP, 180.0F - state.bodyRot);
		for (int i = 0; i < MissileTruckEntity.SLOTS; i++) {
			MissileType type = state.slots[i];
			if (state.drones[i]) {
				// falcon with its wings folded up, lying on the rail with its nose forward
				poseStack.pushPose();
				poseStack.translate(i == 0 ? -MissileTruckEntity.SLOT_X : MissileTruckEntity.SLOT_X, MissileTruckEntity.PIVOT_Y, MissileTruckEntity.PIVOT_Z);
				poseStack.rotateDegrees(Axis.XP, 90.0F * state.erect);
				poseStack.translate(0.0, 0.13, -2.2);
				poseStack.scale(-1.0F, -1.0F, 1.0F);
				poseStack.translate(0.0, -1.501, 0.0);
				collector.submitModel(this.falcon, falconState, poseStack, FalconRenderer.TEXTURE, state.lightCoords, OverlayTexture.NO_OVERLAY, state.outlineColor);
				poseStack.popPose();
			}
			if (type == MissileType.NONE) {
				continue;
			}
			float scale = type == MissileType.BALLISTIC ? 1.2F : 1.0F;
			poseStack.pushPose();
			poseStack.translate(i == 0 ? -MissileTruckEntity.SLOT_X : MissileTruckEntity.SLOT_X, MissileTruckEntity.PIVOT_Y, MissileTruckEntity.PIVOT_Z);
			// rail frame: lift the front end
			poseStack.rotateDegrees(Axis.XP, 90.0F * state.erect);
			poseStack.translate(0.0, 0.38, 0.0);
			// lay the missile (nose = model +Y) along the rail, pointing forward
			poseStack.rotateDegrees(Axis.XP, -90.0F);
			poseStack.scale(scale, scale, scale);
			poseStack.translate(0.0, 19.0 / 16.0, 0.0);
			collector.submitModel(this.missile, missileState, poseStack, MissileRenderer.texture(type), state.lightCoords, OverlayTexture.NO_OVERLAY, state.outlineColor);
			poseStack.popPose();
		}
		poseStack.popPose();
	}

	@Override
	protected float getFlipDegrees() {
		return 0.0F;
	}
}
