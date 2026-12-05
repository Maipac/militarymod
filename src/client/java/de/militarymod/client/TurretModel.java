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

/** Rotating gun head of the sentry turret. Pivot at the origin, +Y up, barrels along +Z (rendered unflipped). */
public class TurretModel extends Model<Unit> {
	public static final ModelLayerLocation LAYER = new ModelLayerLocation(MilitaryMod.id("sentry_turret"), "main");

	public TurretModel(ModelPart root) {
		super(root, RenderTypes::entityCutout);
	}

	public static LayerDefinition createLayer() {
		MeshDefinition mesh = new MeshDefinition();
		PartDefinition root = mesh.getRoot();
		root.addOrReplaceChild("head", CubeListBuilder.create()
			// housing
			.texOffs(0, 0).addBox(-4.0F, -2.5F, -4.0F, 8.0F, 6.0F, 8.0F)
			// sensor on top
			.texOffs(32, 0).addBox(-1.5F, 3.5F, -2.0F, 3.0F, 2.0F, 3.0F)
			// ammo boxes on the sides
			.texOffs(0, 14).addBox(-6.5F, -2.0F, -3.0F, 2.5F, 4.0F, 5.0F)
			.texOffs(0, 14).addBox(4.0F, -2.0F, -3.0F, 2.5F, 4.0F, 5.0F)
			// twin barrels
			.texOffs(16, 14).addBox(-2.5F, -0.5F, 4.0F, 1.5F, 1.5F, 10.0F)
			.texOffs(16, 14).addBox(1.0F, -0.5F, 4.0F, 1.5F, 1.5F, 10.0F)
			// muzzle brakes
			.texOffs(42, 6).addBox(-3.0F, -1.0F, 13.0F, 2.5F, 2.5F, 2.0F)
			.texOffs(42, 6).addBox(0.5F, -1.0F, 13.0F, 2.5F, 2.5F, 2.0F), PartPose.ZERO);
		return LayerDefinition.create(mesh, 64, 32);
	}
}
