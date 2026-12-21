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

/** A naval mine round the origin (model units, +Y up, no flip): a rounded body, six horns and a short chain below. The texture comes from tools/gen_asw_boat.py. */
public class SeaMineModel extends EntityModel<SeaMineRenderState> {
	public static final ModelLayerLocation LAYER = new ModelLayerLocation(MilitaryMod.id("sea_mine"), "main");

	public SeaMineModel(ModelPart root) {
		super(root);
	}

	public static LayerDefinition createLayer() {
		MeshDefinition mesh = new MeshDefinition();
		PartDefinition root = mesh.getRoot();
		root.addOrReplaceChild("body", CubeListBuilder.create()
			// a rounded body: a cube and three boxes that stick out of its faces
			.texOffs(0, 0).addBox(-5.0F, -5.0F, -5.0F, 10.0F, 10.0F, 10.0F)
			.texOffs(40, 0).addBox(-6.0F, -4.0F, -4.0F, 12.0F, 8.0F, 8.0F)
			.texOffs(80, 0).addBox(-4.0F, -6.0F, -4.0F, 8.0F, 12.0F, 8.0F)
			.texOffs(0, 24).addBox(-4.0F, -4.0F, -6.0F, 8.0F, 8.0F, 12.0F)
			// the six contact horns
			.texOffs(50, 24).addBox(-1.0F, 6.0F, -1.0F, 2.0F, 3.0F, 2.0F)
			.texOffs(50, 24).addBox(-1.0F, -9.0F, -1.0F, 2.0F, 3.0F, 2.0F)
			.texOffs(50, 24).addBox(6.0F, -1.0F, -1.0F, 3.0F, 2.0F, 2.0F)
			.texOffs(50, 24).addBox(-9.0F, -1.0F, -1.0F, 3.0F, 2.0F, 2.0F)
			.texOffs(50, 24).addBox(-1.0F, -1.0F, 6.0F, 2.0F, 2.0F, 3.0F)
			.texOffs(50, 24).addBox(-1.0F, -1.0F, -9.0F, 2.0F, 2.0F, 3.0F)
			// the chain
			.texOffs(64, 24).addBox(-1.0F, -20.0F, -1.0F, 2.0F, 14.0F, 2.0F), PartPose.ZERO);
		return LayerDefinition.create(mesh, 128, 64);
	}
}
