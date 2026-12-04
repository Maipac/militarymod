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

/** Long-range missile, nose along +Y (model units, rendered without the usual flip). */
public class MissileModel extends EntityModel<MissileRenderState> {
	public static final ModelLayerLocation LAYER = new ModelLayerLocation(MilitaryMod.id("long_range_missile"), "main");

	public MissileModel(ModelPart root) {
		super(root);
	}

	public static LayerDefinition createLayer() {
		MeshDefinition mesh = new MeshDefinition();
		PartDefinition root = mesh.getRoot();
		root.addOrReplaceChild("body", CubeListBuilder.create()
			// main body
			.texOffs(0, 0).addBox(-3.0F, -16.0F, -3.0F, 6.0F, 36.0F, 6.0F)
			// nose cone
			.texOffs(24, 0).addBox(-2.0F, 20.0F, -2.0F, 4.0F, 5.0F, 4.0F)
			.texOffs(24, 9).addBox(-1.0F, 25.0F, -1.0F, 2.0F, 3.0F, 2.0F)
			// fins
			.texOffs(0, 44).addBox(-7.0F, -16.0F, -0.5F, 14.0F, 8.0F, 1.0F)
			.texOffs(30, 42).addBox(-0.5F, -16.0F, -7.0F, 1.0F, 8.0F, 14.0F)
			// nozzle
			.texOffs(24, 16).addBox(-2.0F, -19.0F, -2.0F, 4.0F, 3.0F, 4.0F), PartPose.ZERO);
		return LayerDefinition.create(mesh, 64, 64);
	}
}
