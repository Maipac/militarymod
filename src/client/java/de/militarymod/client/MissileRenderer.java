package de.militarymod.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import de.militarymod.MilitaryMod;
import de.militarymod.entity.LongRangeMissile;
import de.militarymod.missile.MissileType;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.state.level.CameraRenderState;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.Identifier;

public class MissileRenderer extends EntityRenderer<LongRangeMissile, MissileRenderState> {
	private static final Identifier CRUISE = MilitaryMod.id("textures/entity/cruise_missile.png");
	private static final Identifier BALLISTIC = MilitaryMod.id("textures/entity/ballistic_missile.png");
	private static final Identifier ICBM = MilitaryMod.id("textures/entity/icbm.png");
	private static final Identifier SATELLITE = MilitaryMod.id("textures/entity/satellite_rocket.png");
	private static final Identifier WEAPON_SATELLITE = MilitaryMod.id("textures/entity/weapon_satellite_rocket.png");
	private static final Identifier ASAT = MilitaryMod.id("textures/entity/asat_rocket.png");
	private static final Identifier STATION = MilitaryMod.id("textures/entity/space_station_rocket.png");
	public static final Identifier INTERCEPTOR = MilitaryMod.id("textures/entity/interceptor.png");

	public static Identifier texture(MissileType type) {
		return switch (type) {
			case BALLISTIC -> BALLISTIC;
			case ICBM -> ICBM;
			case SATELLITE -> SATELLITE;
			case WEAPON_SATELLITE -> WEAPON_SATELLITE;
			case ASAT -> ASAT;
			case STATION -> STATION;
			default -> CRUISE;
		};
	}
	private final MissileModel model;

	public MissileRenderer(EntityRendererProvider.Context context) {
		super(context);
		this.model = new MissileModel(context.bakeLayer(MissileModel.LAYER));
	}

	@Override
	protected int getBlockLightLevel(LongRangeMissile entity, BlockPos pos) {
		return 15;
	}

	@Override
	public MissileRenderState createRenderState() {
		return new MissileRenderState();
	}

	@Override
	public void extractRenderState(LongRangeMissile entity, MissileRenderState state, float partialTicks) {
		super.extractRenderState(entity, state, partialTicks);
		state.yRot = entity.getYRot(partialTicks);
		state.xRot = entity.getXRot(partialTicks);
		state.type = entity.missileType();
	}

	@Override
	public void submit(MissileRenderState state, PoseStack poseStack, SubmitNodeCollector collector, CameraRenderState camera) {
		poseStack.pushPose();
		float s = state.type.renderScale * 1.6F;
		poseStack.rotateDegrees(Axis.YP, state.yRot);
		poseStack.rotateDegrees(Axis.XP, 90.0F - state.xRot);
		poseStack.scale(s, s, s);
		Identifier texture = texture(state.type);
		collector.submitModel(this.model, state, poseStack, texture, state.lightCoords, OverlayTexture.NO_OVERLAY, state.outlineColor);
		poseStack.popPose();
		super.submit(state, poseStack, collector, camera);
	}
}
