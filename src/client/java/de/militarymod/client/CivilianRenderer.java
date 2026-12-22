package de.militarymod.client;

import de.militarymod.MilitaryMod;
import de.militarymod.entity.CivilianEntity;
import net.minecraft.client.model.HumanoidModel;
import net.minecraft.client.model.geom.ModelLayers;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.HumanoidMobRenderer;
import net.minecraft.resources.Identifier;

/** A person in everyday clothes; see tools/gen_civilians.py for the skins. */
public class CivilianRenderer extends HumanoidMobRenderer<CivilianEntity, CivilianRenderState, HumanoidModel<CivilianRenderState>> {
	private static final Identifier[] SKINS = new Identifier[CivilianEntity.SKINS];

	static {
		for (int i = 0; i < SKINS.length; i++) {
			SKINS[i] = MilitaryMod.id("textures/entity/civilian/civilian_" + i + ".png");
		}
	}

	public CivilianRenderer(EntityRendererProvider.Context context) {
		super(context, new HumanoidModel<>(context.bakeLayer(ModelLayers.ZOMBIE)), 0.5F);
	}

	@Override
	public CivilianRenderState createRenderState() {
		return new CivilianRenderState();
	}

	@Override
	public Identifier getTextureLocation(CivilianRenderState state) {
		return SKINS[state.skin];
	}

	@Override
	public void extractRenderState(CivilianEntity entity, CivilianRenderState state, float partialTicks) {
		super.extractRenderState(entity, state, partialTicks);
		state.skin = entity.skin();
	}
}
