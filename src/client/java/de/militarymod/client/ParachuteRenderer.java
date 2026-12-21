package de.militarymod.client;

import com.mojang.blaze3d.vertex.PoseStack;
import de.militarymod.MilitaryMod;
import de.militarymod.entity.ParachuteEntity;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.MobRenderer;
import net.minecraft.resources.Identifier;
import net.minecraft.world.phys.AABB;

/** A parachute with a person or a crate under it. */
public class ParachuteRenderer extends MobRenderer<ParachuteEntity, ParachuteRenderState, ParachuteModel> {
	private static final Identifier TEXTURE = MilitaryMod.id("textures/entity/parachute.png");
	/** Ticks the canopy needs to open. */
	private static final float OPEN_TICKS = 10.0F;

	public ParachuteRenderer(EntityRendererProvider.Context context) {
		super(context, new ParachuteModel(context.bakeLayer(ParachuteModel.LAYER)), 0.0F);
	}

	@Override
	public ParachuteRenderState createRenderState() {
		return new ParachuteRenderState();
	}

	@Override
	public Identifier getTextureLocation(ParachuteRenderState state) {
		return TEXTURE;
	}

	@Override
	public void extractRenderState(ParachuteEntity entity, ParachuteRenderState state, float partialTicks) {
		super.extractRenderState(entity, state, partialTicks);
		state.crate = entity.kind() == ParachuteEntity.KIND_CRATE;
		state.open = (entity.tickCount + partialTicks) / OPEN_TICKS;
	}

	@Override
	protected AABB getBoundingBoxForCulling(ParachuteEntity entity, float partialTicks) {
		return super.getBoundingBoxForCulling(entity, partialTicks).inflate(4.0, 6.0, 4.0);
	}

	@Override
	protected void scale(ParachuteRenderState state, PoseStack poseStack) {
		super.scale(state, poseStack);
		poseStack.scale(2.0F, 2.0F, 2.0F);
	}

	@Override
	protected boolean shouldShowName(ParachuteEntity entity, double distanceToCameraSq) {
		return false;
	}

	@Override
	protected float getFlipDegrees() {
		return 0.0F;
	}
}
