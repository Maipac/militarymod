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

/** A torpedo with its nose along +Y (model units, rendered without the usual flip, like the missiles). The texture comes from tools/gen_asw_boat.py. */
public class TorpedoModel extends EntityModel<TorpedoRenderState> {
	public static final ModelLayerLocation LAYER = new ModelLayerLocation(MilitaryMod.id("torpedo"), "main");

	public TorpedoModel(ModelPart root) {
		super(root);
	}

	public static LayerDefinition createLayer() {
		MeshDefinition mesh = new MeshDefinition();
		PartDefinition root = mesh.getRoot();
		root.addOrReplaceChild("body", CubeListBuilder.create()
			// the round body is two crossed boxes
			.texOffs(0, 0).addBox(-3.0F, -15.0F, -2.0F, 6.0F, 30.0F, 4.0F)
			.texOffs(20, 0).addBox(-2.0F, -15.0F, -3.0F, 4.0F, 30.0F, 6.0F)
			// the warhead and the fuse
			.texOffs(40, 0).addBox(-2.0F, 15.0F, -2.0F, 4.0F, 4.0F, 4.0F)
			.texOffs(40, 8).addBox(-1.0F, 19.0F, -1.0F, 2.0F, 3.0F, 2.0F)
			// the fins and the screw
			.texOffs(0, 40).addBox(-6.0F, -15.0F, -0.5F, 12.0F, 6.0F, 1.0F)
			.texOffs(28, 40).addBox(-0.5F, -15.0F, -6.0F, 1.0F, 6.0F, 12.0F)
			.texOffs(0, 40).addBox(-2.5F, -17.0F, -0.5F, 5.0F, 2.0F, 1.0F)
			.texOffs(0, 40).addBox(-0.5F, -17.0F, -2.5F, 1.0F, 2.0F, 5.0F), PartPose.ZERO);
		return LayerDefinition.create(mesh, 64, 64);
	}
}
