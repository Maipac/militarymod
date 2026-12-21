package de.militarymod.client;

import com.mojang.blaze3d.vertex.PoseStack;
import de.militarymod.MilitaryMod;
import de.militarymod.entity.SubmarineEntity;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.MobRenderer;
import net.minecraft.client.renderer.rendertype.RenderType;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.resources.Identifier;
import net.minecraft.util.Mth;
import net.minecraft.world.phys.AABB;
import org.jspecify.annotations.Nullable;

/**
 * Draws the submarine. The faces of the hull only show from the outside: whoever sits inside the boat looks through it at the
 * water and the sky.
 */
public class SubmarineRenderer extends MobRenderer<SubmarineEntity, SubmarineRenderState, SubmarineModel> {
	private static final Identifier TEXTURE = MilitaryMod.id("textures/entity/submarine.png");

	public SubmarineRenderer(EntityRendererProvider.Context context) {
		super(context, new SubmarineModel(context.bakeLayer(SubmarineModel.LAYER)), 0.0F);
	}

	@Override
	public SubmarineRenderState createRenderState() {
		return new SubmarineRenderState();
	}

	@Override
	public Identifier getTextureLocation(SubmarineRenderState state) {
		return TEXTURE;
	}

	@Override
	public void extractRenderState(SubmarineEntity entity, SubmarineRenderState state, float partialTicks) {
		super.extractRenderState(entity, state, partialTicks);
		for (int i = 0; i < state.hatch.length; i++) {
			state.hatch[i] = Mth.lerp(partialTicks, entity.hatchOpenO[i], entity.hatchOpen[i]);
		}
		state.propeller = Mth.lerp(partialTicks, entity.propellerO, entity.propeller);
	}

	@Override
	protected @Nullable RenderType getRenderType(SubmarineRenderState state, boolean bodyVisible, boolean translucent, boolean glowing) {
		if (bodyVisible && !translucent) {
			return RenderTypes.entityCutoutCull(TEXTURE);
		}
		return super.getRenderType(state, bodyVisible, translucent, glowing);
	}

	@Override
	protected void scale(SubmarineRenderState state, PoseStack poseStack) {
		poseStack.scale(SubmarineModel.RENDER_SCALE, SubmarineModel.RENDER_SCALE, SubmarineModel.RENDER_SCALE);
	}

	/** The hitbox is a block amidships; the hull is much longer. */
	@Override
	protected AABB getBoundingBoxForCulling(SubmarineEntity entity, float partialTicks) {
		double r = SubmarineEntity.LENGTH / 2.0 + 2.0;
		return super.getBoundingBoxForCulling(entity, partialTicks).inflate(r, 6.0, r);
	}

	@Override
	protected float getFlipDegrees() {
		return 0.0F;
	}

	@Override
	protected boolean shouldShowName(SubmarineEntity entity, double distanceToCameraSq) {
		return false;
	}
}
