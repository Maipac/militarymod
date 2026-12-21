package de.militarymod.client;

import com.mojang.blaze3d.vertex.PoseStack;
import de.militarymod.MilitaryMod;
import de.militarymod.entity.AswBoatEntity;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.MobRenderer;
import net.minecraft.client.renderer.rendertype.RenderType;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.resources.Identifier;
import net.minecraft.util.Mth;
import net.minecraft.world.phys.AABB;
import org.jspecify.annotations.Nullable;

/** Draws the escort boat; like the submarine, its hull only shows from the outside so the crew looks through it. */
public class AswBoatRenderer extends MobRenderer<AswBoatEntity, AswBoatRenderState, AswBoatModel> {
	private static final Identifier TEXTURE = MilitaryMod.id("textures/entity/asw_boat.png");

	public AswBoatRenderer(EntityRendererProvider.Context context) {
		super(context, new AswBoatModel(context.bakeLayer(AswBoatModel.LAYER)), 0.0F);
	}

	@Override
	public AswBoatRenderState createRenderState() {
		return new AswBoatRenderState();
	}

	@Override
	public Identifier getTextureLocation(AswBoatRenderState state) {
		return TEXTURE;
	}

	@Override
	public void extractRenderState(AswBoatEntity entity, AswBoatRenderState state, float partialTicks) {
		super.extractRenderState(entity, state, partialTicks);
		state.propeller = Mth.lerp(partialTicks, entity.propellerO, entity.propeller);
		state.mines = entity.mines();
	}

	@Override
	protected @Nullable RenderType getRenderType(AswBoatRenderState state, boolean bodyVisible, boolean translucent, boolean glowing) {
		if (bodyVisible && !translucent) {
			return RenderTypes.entityCutoutCull(TEXTURE);
		}
		return super.getRenderType(state, bodyVisible, translucent, glowing);
	}

	@Override
	protected void scale(AswBoatRenderState state, PoseStack poseStack) {
		poseStack.scale(AswBoatModel.RENDER_SCALE, AswBoatModel.RENDER_SCALE, AswBoatModel.RENDER_SCALE);
	}

	/** The hitbox is a block amidships; the hull is much longer. */
	@Override
	protected AABB getBoundingBoxForCulling(AswBoatEntity entity, float partialTicks) {
		double r = AswBoatEntity.LENGTH / 2.0 + 2.0;
		return super.getBoundingBoxForCulling(entity, partialTicks).inflate(r, 6.0, r);
	}

	@Override
	protected float getFlipDegrees() {
		return 0.0F;
	}

	@Override
	protected boolean shouldShowName(AswBoatEntity entity, double distanceToCameraSq) {
		return false;
	}
}
