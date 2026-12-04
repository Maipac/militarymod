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

/** Box model of a main battle tank (front = -Z). */
public class TankModel extends EntityModel<TankRenderState> {
	public static final ModelLayerLocation LAYER = new ModelLayerLocation(MilitaryMod.id("tank"), "main");
	private final ModelPart turret;
	private final ModelPart barrel;

	public TankModel(ModelPart root) {
		super(root);
		this.turret = root.getChild("turret");
		this.barrel = this.turret.getChild("barrel");
	}

	public static LayerDefinition createLayer() {
		MeshDefinition mesh = new MeshDefinition();
		PartDefinition root = mesh.getRoot();
		// tracks (ground 0..14 px)
		root.addOrReplaceChild("left_track", CubeListBuilder.create().texOffs(0, 0).addBox(-24.0F, 10.0F, -32.0F, 10.0F, 14.0F, 64.0F), PartPose.ZERO);
		root.addOrReplaceChild("right_track", CubeListBuilder.create().texOffs(0, 0).mirror().addBox(14.0F, 10.0F, -32.0F, 10.0F, 14.0F, 64.0F), PartPose.ZERO);
		// hull
		root.addOrReplaceChild("hull", CubeListBuilder.create()
			.texOffs(0, 80).addBox(-24.0F, 4.0F, -30.0F, 48.0F, 6.0F, 60.0F)
			.texOffs(0, 150).addBox(-14.0F, 10.0F, -28.0F, 28.0F, 10.0F, 56.0F)
			.texOffs(150, 80).addBox(-20.0F, 2.0F, 18.0F, 40.0F, 2.0F, 10.0F), PartPose.ZERO);
		// turret, rotates around its own vertical axis
		PartDefinition turret = root.addOrReplaceChild("turret", CubeListBuilder.create()
			.texOffs(150, 0).addBox(-12.0F, -10.0F, -12.0F, 24.0F, 10.0F, 24.0F)
			.texOffs(220, 150).addBox(-4.0F, -12.0F, 0.0F, 8.0F, 2.0F, 8.0F)
			.texOffs(150, 100).addBox(-14.0F, -8.0F, 6.0F, 28.0F, 6.0F, 10.0F), PartPose.offset(0.0F, 4.0F, 2.0F));
		turret.addOrReplaceChild("barrel", CubeListBuilder.create()
			.texOffs(150, 40).addBox(-2.0F, -2.0F, -36.0F, 4.0F, 4.0F, 34.0F)
			.texOffs(0, 220).addBox(-3.0F, -3.0F, -40.0F, 6.0F, 6.0F, 5.0F)
			.texOffs(40, 220).addBox(-4.0F, -4.0F, -4.0F, 8.0F, 8.0F, 4.0F), PartPose.offset(0.0F, -5.0F, -12.0F));
		return LayerDefinition.create(mesh, 256, 256);
	}

	@Override
	public void setupAnim(TankRenderState state) {
		super.setupAnim(state);
		this.turret.yRot = -state.turretYaw * ((float) Math.PI / 180.0F);
		this.barrel.xRot = -state.barrelPitch * ((float) Math.PI / 180.0F);
	}
}
