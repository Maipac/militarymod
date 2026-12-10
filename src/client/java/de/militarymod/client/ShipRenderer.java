package de.militarymod.client;

import com.mojang.blaze3d.vertex.PoseStack;
import de.militarymod.MilitaryMod;
import de.militarymod.entity.ShipEntity;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.MobRenderer;
import net.minecraft.resources.Identifier;
import net.minecraft.world.phys.AABB;

public class ShipRenderer extends MobRenderer<ShipEntity, ShipRenderState, ShipModel> {
	private final Identifier texture;
	private final ShipEntity.Type type;

	public ShipRenderer(EntityRendererProvider.Context context, ShipEntity.Type type) {
		super(context, new ShipModel(context.bakeLayer(ShipModel.layer(type))), 0.0F);
		this.type = type;
		this.texture = MilitaryMod.id("textures/entity/ship_" + type.key() + ".png");
	}

	@Override
	public ShipRenderState createRenderState() {
		return new ShipRenderState();
	}

	@Override
	public Identifier getTextureLocation(ShipRenderState state) {
		return texture;
	}

	@Override
	public void extractRenderState(ShipEntity entity, ShipRenderState state, float partialTicks) {
		super.extractRenderState(entity, state, partialTicks);
		state.turretYaw = entity.turretYaw();
		state.turretPitch = entity.turretPitch();
		state.aaYaw = entity.aaYaw();
		state.aaPitch = entity.aaPitch();
		state.hangar = type == ShipEntity.Type.CARRIER ? entity.hangarTotal() : 0;
	}

	@Override
	protected void scale(ShipRenderState state, PoseStack poseStack) {
		poseStack.scale(ShipModel.RENDER_SCALE, ShipModel.RENDER_SCALE, ShipModel.RENDER_SCALE);
	}

	/** The hitbox is a small square amidships; the hull is much bigger. */
	@Override
	protected AABB getBoundingBoxForCulling(ShipEntity entity, float partialTicks) {
		double r = type.length / 2.0 + 2.0;
		return super.getBoundingBoxForCulling(entity, partialTicks).inflate(r, 10.0, r);
	}

	@Override
	protected float getFlipDegrees() {
		return 0.0F;
	}

	@Override
	protected boolean shouldShowName(ShipEntity entity, double distanceToCameraSq) {
		return false;
	}
}
