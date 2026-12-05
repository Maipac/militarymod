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

/** Twin-engine fighter jet, nose towards -Z, wheels touching y = 24. */
public class JetModel extends EntityModel<JetRenderState> {
	public static final ModelLayerLocation LAYER = new ModelLayerLocation(MilitaryMod.id("fighter_jet"), "main");
	private final ModelPart gear;
	private final ModelPart[] rockets = new ModelPart[4];
	private final ModelPart[] bombs = new ModelPart[2];

	public JetModel(ModelPart root) {
		super(root);
		this.gear = root.getChild("gear");
		for (int i = 0; i < rockets.length; i++) {
			rockets[i] = root.getChild("rocket" + i);
		}
		for (int i = 0; i < bombs.length; i++) {
			bombs[i] = root.getChild("bomb" + i);
		}
	}

	public static LayerDefinition createLayer() {
		MeshDefinition mesh = new MeshDefinition();
		PartDefinition root = mesh.getRoot();
		root.addOrReplaceChild("fuselage", CubeListBuilder.create()
			.texOffs(0, 0).addBox(-6.0F, 4.0F, -40.0F, 12.0F, 12.0F, 80.0F)
			// nose and radome
			.texOffs(0, 92).addBox(-4.0F, 6.0F, -52.0F, 8.0F, 8.0F, 12.0F)
			.texOffs(40, 92).addBox(-2.0F, 8.0F, -58.0F, 4.0F, 4.0F, 6.0F)
			// air intakes
			.texOffs(0, 150).addBox(-9.0F, 7.0F, -22.0F, 3.0F, 8.0F, 20.0F)
			.texOffs(0, 150).addBox(6.0F, 7.0F, -22.0F, 3.0F, 8.0F, 20.0F)
			// spine
			.texOffs(116, 92).addBox(-3.0F, 1.0F, -16.0F, 6.0F, 3.0F, 44.0F), PartPose.ZERO);
		root.addOrReplaceChild("canopy", CubeListBuilder.create()
			.texOffs(60, 92).addBox(-4.0F, -1.0F, -36.0F, 8.0F, 5.0F, 18.0F), PartPose.ZERO);
		root.addOrReplaceChild("wings", CubeListBuilder.create()
			.texOffs(0, 116).addBox(-38.0F, 10.0F, -8.0F, 32.0F, 2.0F, 28.0F)
			.texOffs(0, 116).addBox(6.0F, 10.0F, -8.0F, 32.0F, 2.0F, 28.0F)
			// leading edge extensions
			.texOffs(120, 116).addBox(-10.0F, 10.0F, -24.0F, 4.0F, 2.0F, 16.0F)
			.texOffs(120, 116).addBox(6.0F, 10.0F, -24.0F, 4.0F, 2.0F, 16.0F), PartPose.ZERO);
		root.addOrReplaceChild("tail", CubeListBuilder.create()
			// horizontal stabilisers
			.texOffs(160, 116).addBox(-20.0F, 9.0F, 28.0F, 14.0F, 2.0F, 12.0F)
			.texOffs(160, 116).addBox(6.0F, 9.0F, 28.0F, 14.0F, 2.0F, 12.0F)
			// twin fins
			.texOffs(200, 150).addBox(-6.0F, -14.0F, 22.0F, 2.0F, 18.0F, 16.0F)
			.texOffs(200, 150).addBox(4.0F, -14.0F, 22.0F, 2.0F, 18.0F, 16.0F)
			// engine nozzles
			.texOffs(160, 150).addBox(-5.5F, 6.0F, 40.0F, 5.0F, 8.0F, 5.0F)
			.texOffs(160, 150).addBox(0.5F, 6.0F, 40.0F, 5.0F, 8.0F, 5.0F), PartPose.ZERO);
		root.addOrReplaceChild("gear", CubeListBuilder.create()
			// struts
			.texOffs(60, 150).addBox(-1.0F, 16.0F, -34.0F, 2.0F, 5.0F, 2.0F)
			.texOffs(60, 150).addBox(-11.0F, 16.0F, 6.0F, 2.0F, 5.0F, 2.0F)
			.texOffs(60, 150).addBox(9.0F, 16.0F, 6.0F, 2.0F, 5.0F, 2.0F)
			// wheels
			.texOffs(70, 150).addBox(-1.5F, 21.0F, -35.0F, 3.0F, 3.0F, 4.0F)
			.texOffs(70, 150).addBox(-12.0F, 20.0F, 5.0F, 4.0F, 4.0F, 4.0F)
			.texOffs(70, 150).addBox(8.0F, 20.0F, 5.0F, 4.0F, 4.0F, 4.0F), PartPose.ZERO);
		float[] rocketX = {-30.0F, -24.0F, 22.0F, 28.0F};
		for (int i = 0; i < 4; i++) {
			root.addOrReplaceChild("rocket" + i, CubeListBuilder.create()
				.texOffs(90, 150).addBox(rocketX[i], 12.0F, -6.0F, 2.0F, 2.0F, 18.0F), PartPose.ZERO);
		}
		float[] bombX = {-17.0F, 14.0F};
		for (int i = 0; i < 2; i++) {
			root.addOrReplaceChild("bomb" + i, CubeListBuilder.create()
				.texOffs(130, 150).addBox(bombX[i], 12.0F, -2.0F, 3.0F, 3.0F, 12.0F), PartPose.ZERO);
		}
		return LayerDefinition.create(mesh, 256, 256);
	}

	@Override
	public void setupAnim(JetRenderState state) {
		super.setupAnim(state);
		this.gear.visible = state.gearDown;
		for (int i = 0; i < rockets.length; i++) {
			// four pods shown, each standing for two rockets
			rockets[i].visible = state.rockets > i * 2;
		}
		for (int i = 0; i < bombs.length; i++) {
			bombs[i].visible = state.bombs > i * 3;
		}
	}
}
