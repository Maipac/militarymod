package de.militarymod.client;

import com.mojang.blaze3d.vertex.PoseStack;
import de.militarymod.MilitaryMod;
import de.militarymod.entity.SoldierEntity;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.resources.Identifier;

/** The general: the soldier's model a size bigger, in a uniform of its own. */
public class GeneralRenderer extends SoldierRenderer {
	private static final Identifier TEXTURE = MilitaryMod.id("textures/entity/soldier/general.png");

	public GeneralRenderer(EntityRendererProvider.Context context) {
		super(context);
		this.shadowRadius = 0.6F;
	}

	@Override
	public Identifier getTextureLocation(SoldierRenderState state) {
		return TEXTURE;
	}

	@Override
	public void extractRenderState(SoldierEntity entity, SoldierRenderState state, float partialTicks) {
		super.extractRenderState(entity, state, partialTicks);
		state.general = true;
	}

	@Override
	protected void scale(SoldierRenderState state, PoseStack poseStack) {
		poseStack.scale(1.2F, 1.2F, 1.2F);
	}
}
