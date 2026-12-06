package de.militarymod.client;

import de.militarymod.MilitaryMod;
import net.minecraft.client.model.EntityModel;
import net.minecraft.client.model.geom.ModelLayerLocation;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.model.geom.PartPose;
import net.minecraft.client.model.geom.builders.CubeListBuilder;
import net.minecraft.client.model.geom.builders.LayerDefinition;
import net.minecraft.client.model.geom.builders.MeshDefinition;
import net.minecraft.client.model.geom.builders.PartDefinition;

/**
 * Two-seat strike fighter: long tandem canopy, big radome, conformal tanks and four cruise missiles under the wings.
 * Nose towards -Z, wheels touching y = 24. UV layout matches tools/gen_textures.py.
 */
public class StrikeJetModel extends EntityModel<JetRenderState> {
	public static final ModelLayerLocation LAYER = new ModelLayerLocation(MilitaryMod.id("strike_jet"), "main");
	private final ModelPart gear;
	private final ModelPart[] missiles = new ModelPart[4];

	public StrikeJetModel(ModelPart root) {
		super(root);
		this.gear = root.getChild("gear");
		for (int i = 0; i < missiles.length; i++) {
			missiles[i] = root.getChild("missile" + i);
		}
	}

	public static LayerDefinition createLayer() {
		MeshDefinition mesh = new MeshDefinition();
		PartDefinition root = mesh.getRoot();
		root.addOrReplaceChild("fuselage", CubeListBuilder.create()
			.texOffs(0, 0).addBox(-6.0F, 4.0F, -42.0F, 12.0F, 12.0F, 84.0F)
			// nose and the big radome of the ground-mapping radar
			.texOffs(0, 96).addBox(-4.0F, 5.5F, -56.0F, 8.0F, 8.0F, 14.0F)
			.texOffs(44, 96).addBox(-2.5F, 7.0F, -64.0F, 5.0F, 5.0F, 8.0F)
			// air intakes
			.texOffs(138, 96).addBox(-9.0F, 7.0F, -24.0F, 3.0F, 8.0F, 20.0F)
			.texOffs(138, 96).addBox(6.0F, 7.0F, -24.0F, 3.0F, 8.0F, 20.0F)
			// spine
			.texOffs(0, 127).addBox(-3.0F, 1.0F, -12.0F, 6.0F, 3.0F, 44.0F)
			// conformal fuel tanks
			.texOffs(100, 127).addBox(-9.0F, 11.0F, -4.0F, 3.0F, 5.0F, 34.0F)
			.texOffs(100, 127).addBox(6.0F, 11.0F, -4.0F, 3.0F, 5.0F, 34.0F), PartPose.ZERO);
		root.addOrReplaceChild("canopy", CubeListBuilder.create()
			.texOffs(70, 96).addBox(-4.0F, -1.0F, -40.0F, 8.0F, 5.0F, 26.0F), PartPose.ZERO);
		root.addOrReplaceChild("wings", CubeListBuilder.create()
			.texOffs(0, 174).addBox(-42.0F, 10.0F, -8.0F, 36.0F, 2.0F, 32.0F)
			.texOffs(0, 174).addBox(6.0F, 10.0F, -8.0F, 36.0F, 2.0F, 32.0F)
			// leading edge extensions
			.texOffs(136, 174).addBox(-10.0F, 10.0F, -24.0F, 4.0F, 2.0F, 16.0F)
			.texOffs(136, 174).addBox(6.0F, 10.0F, -24.0F, 4.0F, 2.0F, 16.0F)
			// pylons
			.texOffs(78, 208).addBox(-30.0F, 12.0F, -6.0F, 2.0F, 1.0F, 10.0F)
			.texOffs(78, 208).addBox(-20.0F, 12.0F, -6.0F, 2.0F, 1.0F, 10.0F)
			.texOffs(78, 208).addBox(18.0F, 12.0F, -6.0F, 2.0F, 1.0F, 10.0F)
			.texOffs(78, 208).addBox(28.0F, 12.0F, -6.0F, 2.0F, 1.0F, 10.0F), PartPose.ZERO);
		root.addOrReplaceChild("tail", CubeListBuilder.create()
			// horizontal stabilisers
			.texOffs(176, 174).addBox(-20.0F, 9.0F, 30.0F, 14.0F, 2.0F, 12.0F)
			.texOffs(176, 174).addBox(6.0F, 9.0F, 30.0F, 14.0F, 2.0F, 12.0F)
			// twin fins
			.texOffs(192, 0).addBox(-6.0F, -14.0F, 24.0F, 2.0F, 18.0F, 16.0F)
			.texOffs(192, 0).addBox(4.0F, -14.0F, 24.0F, 2.0F, 18.0F, 16.0F)
			// engine nozzles
			.texOffs(228, 0).addBox(-5.5F, 6.0F, 42.0F, 5.0F, 8.0F, 5.0F)
			.texOffs(228, 0).addBox(0.5F, 6.0F, 42.0F, 5.0F, 8.0F, 5.0F), PartPose.ZERO);
		root.addOrReplaceChild("gear", CubeListBuilder.create()
			// struts
			.texOffs(192, 34).addBox(-1.0F, 16.0F, -36.0F, 2.0F, 5.0F, 2.0F)
			.texOffs(192, 34).addBox(-11.0F, 16.0F, 8.0F, 2.0F, 5.0F, 2.0F)
			.texOffs(192, 34).addBox(9.0F, 16.0F, 8.0F, 2.0F, 5.0F, 2.0F)
			// wheels
			.texOffs(200, 34).addBox(-1.5F, 21.0F, -37.0F, 3.0F, 3.0F, 4.0F)
			.texOffs(200, 34).addBox(-12.0F, 20.0F, 7.0F, 4.0F, 4.0F, 4.0F)
			.texOffs(200, 34).addBox(8.0F, 20.0F, 7.0F, 4.0F, 4.0F, 4.0F), PartPose.ZERO);
		// cruise missiles: outer pair (0, 1) and inner pair (2, 3)
		float[] missileX = {-30.5F, 27.5F, -20.5F, 17.5F};
		for (int i = 0; i < 4; i++) {
			float x = missileX[i];
			root.addOrReplaceChild("missile" + i, CubeListBuilder.create()
				.texOffs(0, 208).addBox(x, 13.0F, -10.0F, 3.0F, 3.0F, 24.0F)
				.texOffs(54, 208).addBox(x - 3.0F, 14.0F, 9.0F, 9.0F, 1.0F, 3.0F), PartPose.ZERO);
		}
		return LayerDefinition.create(mesh, 256, 256);
	}

	@Override
	public void setupAnim(JetRenderState state) {
		super.setupAnim(state);
		this.gear.visible = state.gearDown;
		// the outer pair is fired first, alternating sides, like the server does
		missiles[0].visible = state.missiles > 2;
		missiles[1].visible = state.missiles > 3;
		missiles[2].visible = state.missiles > 0;
		missiles[3].visible = state.missiles > 1;
	}
}
