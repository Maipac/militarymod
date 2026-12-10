package de.militarymod.client;

import de.militarymod.MilitaryMod;
import de.militarymod.entity.ArtilleryPieceEntity;
import net.minecraft.client.model.geom.ModelLayerLocation;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.MobRenderer;
import net.minecraft.resources.Identifier;
import net.minecraft.util.Mth;

public class ArtilleryRenderer extends MobRenderer<ArtilleryPieceEntity, ArtilleryRenderState, ArtilleryModel> {
	private final Identifier texture;

	public ArtilleryRenderer(EntityRendererProvider.Context context, ModelLayerLocation layer, boolean heavy, float shadow) {
		super(context, heavy ? ArtilleryModel.howitzer(context.bakeLayer(layer)) : ArtilleryModel.mortar(context.bakeLayer(layer)), shadow);
		this.texture = MilitaryMod.id("textures/entity/" + (heavy ? "howitzer" : "mortar") + ".png");
	}

	@Override
	public ArtilleryRenderState createRenderState() {
		return new ArtilleryRenderState();
	}

	@Override
	public Identifier getTextureLocation(ArtilleryRenderState state) {
		return texture;
	}

	@Override
	public void extractRenderState(ArtilleryPieceEntity entity, ArtilleryRenderState state, float partialTicks) {
		super.extractRenderState(entity, state, partialTicks);
		state.turretYaw = Mth.wrapDegrees(entity.aimYaw() - state.bodyRot);
		state.elevation = entity.elevation();
		state.recoil = Math.max(0.0F, entity.recoil() - partialTicks) / ArtilleryPieceEntity.RECOIL_TICKS;
	}

	@Override
	protected float getFlipDegrees() {
		return 0.0F;
	}
}
