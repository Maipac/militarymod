package de.militarymod.client;

import com.mojang.blaze3d.vertex.PoseStack;
import de.militarymod.MilitaryMod;
import net.minecraft.client.model.EntityModel;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.entity.AbstractBoatRenderer;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.state.BoatRenderState;

/** The speedboat is drawn by the boat renderer with its own model and texture; the open hull needs no water patch. */
public class SpeedboatRenderer extends AbstractBoatRenderer {
	private final SpeedboatModel model;

	public SpeedboatRenderer(EntityRendererProvider.Context context) {
		super(context, MilitaryMod.id("textures/entity/speedboat.png"));
		this.model = new SpeedboatModel(context.bakeLayer(SpeedboatModel.LAYER));
	}

	@Override
	protected EntityModel<BoatRenderState> model() {
		return model;
	}

	@Override
	protected void submitTypeAdditions(BoatRenderState state, PoseStack poseStack, SubmitNodeCollector collector, int light) {
	}
}
