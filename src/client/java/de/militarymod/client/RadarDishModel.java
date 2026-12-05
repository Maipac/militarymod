package de.militarymod.client;

import de.militarymod.MilitaryMod;
import net.minecraft.client.model.Model;
import net.minecraft.client.model.geom.ModelLayerLocation;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.model.geom.PartPose;
import net.minecraft.client.model.geom.builders.CubeListBuilder;
import net.minecraft.client.model.geom.builders.LayerDefinition;
import net.minecraft.client.model.geom.builders.MeshDefinition;
import net.minecraft.client.model.geom.builders.PartDefinition;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.util.Unit;

/** Rotating radar antenna on top of the radar station (rendered unflipped, +Y up, facing +Z). */
public class RadarDishModel extends Model<Unit> {
	public static final ModelLayerLocation LAYER = new ModelLayerLocation(MilitaryMod.id("radar_dish"), "main");

	public RadarDishModel(ModelPart root) {
		super(root, RenderTypes::entityCutout);
	}

	public static LayerDefinition createLayer() {
		MeshDefinition mesh = new MeshDefinition();
		PartDefinition root = mesh.getRoot();
		root.addOrReplaceChild("mount", CubeListBuilder.create()
			.texOffs(0, 0).addBox(-1.5F, 0.0F, -1.5F, 3.0F, 4.0F, 3.0F), PartPose.ZERO);
		root.addOrReplaceChild("dish", CubeListBuilder.create()
			// reflector
			.texOffs(0, 8).addBox(-11.0F, -4.0F, 0.0F, 22.0F, 9.0F, 1.0F)
			.texOffs(0, 20).addBox(-13.0F, -3.0F, -1.0F, 2.0F, 7.0F, 1.0F)
			.texOffs(0, 20).addBox(11.0F, -3.0F, -1.0F, 2.0F, 7.0F, 1.0F)
			// feed horn arm
			.texOffs(12, 0).addBox(-0.5F, -0.5F, -7.0F, 1.0F, 1.0F, 7.0F)
			.texOffs(30, 0).addBox(-1.5F, -1.5F, -9.0F, 3.0F, 3.0F, 2.0F), PartPose.offsetAndRotation(0.0F, 7.0F, 0.0F, -0.3F, 0.0F, 0.0F));
		return LayerDefinition.create(mesh, 64, 32);
	}
}
