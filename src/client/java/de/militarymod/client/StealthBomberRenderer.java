package de.militarymod.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import de.militarymod.MilitaryMod;
import de.militarymod.entity.StealthBomberEntity;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.MobRenderer;
import net.minecraft.resources.Identifier;
import net.minecraft.util.Mth;
import net.minecraft.world.phys.AABB;

/** The flying wing: pitches and rolls around a point in the middle of the wing, the same point the pilot's eye hangs from. */
public class StealthBomberRenderer extends MobRenderer<StealthBomberEntity, JetRenderState, StealthBomberModel> {
	private static final Identifier TEXTURE = MilitaryMod.id("textures/entity/stealth_bomber.png");
	/** Height of the point the model turns around (see {@code StealthBomberEntity#modelPivot}). */
	private static final float PIVOT = 1.2F;

	public StealthBomberRenderer(EntityRendererProvider.Context context) {
		super(context, new StealthBomberModel(context.bakeLayer(StealthBomberModel.LAYER)), 5.0F);
	}

	@Override
	public JetRenderState createRenderState() {
		return new JetRenderState();
	}

	@Override
	public Identifier getTextureLocation(JetRenderState state) {
		return TEXTURE;
	}

	@Override
	public void extractRenderState(StealthBomberEntity entity, JetRenderState state, float partialTicks) {
		super.extractRenderState(entity, state, partialTicks);
		state.roll = Mth.lerp(partialTicks, entity.rollO, entity.roll);
		state.gearDown = entity.gearDown;
		state.speed = (float) entity.clientSpeed;
	}

	@Override
	protected void setupRotations(JetRenderState state, PoseStack poseStack, float bodyRot, float entityScale) {
		super.setupRotations(state, poseStack, bodyRot, entityScale);
		if (state.deathTime > 0.0F) {
			return;
		}
		poseStack.translate(0.0F, PIVOT, 0.0F);
		poseStack.rotateDegrees(Axis.XP, -state.xRot);
		poseStack.rotateDegrees(Axis.ZP, state.roll);
		poseStack.translate(0.0F, -PIVOT, 0.0F);
	}

	@Override
	protected AABB getBoundingBoxForCulling(StealthBomberEntity entity, float partialTicks) {
		return super.getBoundingBoxForCulling(entity, partialTicks).inflate(12.0);
	}

	@Override
	protected float getFlipDegrees() {
		return 0.0F;
	}
}
