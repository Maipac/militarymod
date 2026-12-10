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
 * Box models of the mortar and the howitzer (front = -Z). The carriage stands still; the "turret" swings round
 * the vertical axis and carries the "barrel", which tips up and slides back in recoil. The texture regions in
 * tools/gen_textures_v15.py match the boxes below.
 */
public class ArtilleryModel extends EntityModel<ArtilleryRenderState> {
	public static final ModelLayerLocation MORTAR_LAYER = new ModelLayerLocation(MilitaryMod.id("mortar"), "main");
	public static final ModelLayerLocation HOWITZER_LAYER = new ModelLayerLocation(MilitaryMod.id("howitzer"), "main");
	private static final float DEG = (float) Math.PI / 180.0F;

	private final ModelPart turret;
	private final ModelPart barrel;
	private final float recoilTravel;
	private final float barrelRestZ;

	public ArtilleryModel(ModelPart root, float recoilTravel) {
		super(root);
		this.turret = root.getChild("turret");
		this.barrel = this.turret.getChild("barrel");
		this.recoilTravel = recoilTravel;
		this.barrelRestZ = this.barrel.z;
	}

	public static ArtilleryModel mortar(ModelPart root) {
		return new ArtilleryModel(root, 5.0F);
	}

	public static ArtilleryModel howitzer(ModelPart root) {
		return new ArtilleryModel(root, 9.0F);
	}

	public static LayerDefinition createMortarLayer() {
		MeshDefinition mesh = new MeshDefinition();
		PartDefinition root = mesh.getRoot();
		root.addOrReplaceChild("base", CubeListBuilder.create().texOffs(0, 0).addBox(-7.0F, 22.0F, -7.0F, 14.0F, 2.0F, 14.0F), PartPose.ZERO);
		// bipod: the legs hang from the mount and spread out
		root.addOrReplaceChild("left_leg", CubeListBuilder.create().texOffs(0, 16).addBox(-1.0F, 0.0F, -1.0F, 2.0F, 12.0F, 2.0F),
			PartPose.offsetAndRotation(-3.0F, 14.0F, 0.0F, 0.0F, 0.0F, 0.5F));
		root.addOrReplaceChild("right_leg", CubeListBuilder.create().texOffs(8, 16).addBox(-1.0F, 0.0F, -1.0F, 2.0F, 12.0F, 2.0F),
			PartPose.offsetAndRotation(3.0F, 14.0F, 0.0F, 0.0F, 0.0F, -0.5F));
		PartDefinition turret = root.addOrReplaceChild("turret", CubeListBuilder.create().texOffs(16, 16).addBox(-3.0F, -4.0F, -3.0F, 6.0F, 4.0F, 6.0F),
			PartPose.offset(0.0F, 20.0F, 0.0F));
		turret.addOrReplaceChild("barrel", CubeListBuilder.create()
			.texOffs(0, 26).addBox(-1.5F, -1.5F, -22.0F, 3.0F, 3.0F, 24.0F)
			.texOffs(0, 54).addBox(-2.5F, -2.5F, -24.0F, 5.0F, 5.0F, 3.0F)
			.texOffs(20, 54).addBox(-2.0F, -2.0F, 2.0F, 4.0F, 4.0F, 3.0F), PartPose.offset(0.0F, -3.0F, 0.0F));
		return LayerDefinition.create(mesh, 64, 64);
	}

	public static LayerDefinition createHowitzerLayer() {
		MeshDefinition mesh = new MeshDefinition();
		PartDefinition root = mesh.getRoot();
		root.addOrReplaceChild("left_wheel", CubeListBuilder.create().texOffs(0, 0).addBox(-17.0F, 4.0F, -10.0F, 3.0F, 20.0F, 20.0F), PartPose.ZERO);
		root.addOrReplaceChild("right_wheel", CubeListBuilder.create().texOffs(0, 0).mirror().addBox(14.0F, 4.0F, -10.0F, 3.0F, 20.0F, 20.0F), PartPose.ZERO);
		root.addOrReplaceChild("carriage", CubeListBuilder.create().texOffs(0, 42).addBox(-11.0F, 14.0F, -10.0F, 22.0F, 6.0F, 20.0F), PartPose.ZERO);
		// the trails lie on the ground behind the gun and spread apart
		root.addOrReplaceChild("left_trail", CubeListBuilder.create().texOffs(0, 70).addBox(-2.0F, -1.5F, 0.0F, 4.0F, 3.0F, 26.0F),
			PartPose.offsetAndRotation(-5.0F, 22.0F, 8.0F, 0.0F, -0.35F, 0.0F));
		root.addOrReplaceChild("right_trail", CubeListBuilder.create().texOffs(0, 70).addBox(-2.0F, -1.5F, 0.0F, 4.0F, 3.0F, 26.0F),
			PartPose.offsetAndRotation(5.0F, 22.0F, 8.0F, 0.0F, 0.35F, 0.0F));
		PartDefinition turret = root.addOrReplaceChild("turret", CubeListBuilder.create()
			.texOffs(64, 86).addBox(-6.0F, -5.0F, -6.0F, 12.0F, 5.0F, 12.0F)
			.texOffs(64, 70).addBox(-11.0F, -12.0F, -8.0F, 22.0F, 12.0F, 2.0F), PartPose.offset(0.0F, 14.0F, 0.0F));
		turret.addOrReplaceChild("barrel", CubeListBuilder.create()
			.texOffs(0, 100).addBox(-4.0F, -4.0F, -10.0F, 8.0F, 8.0F, 20.0F)
			.texOffs(48, 0).addBox(-2.5F, -2.5F, -44.0F, 5.0F, 5.0F, 34.0F)
			.texOffs(88, 42).addBox(-4.0F, -4.0F, -50.0F, 8.0F, 8.0F, 6.0F)
			.texOffs(60, 100).addBox(-3.5F, -3.5F, 10.0F, 7.0F, 7.0F, 8.0F), PartPose.offset(0.0F, -5.0F, -2.0F));
		return LayerDefinition.create(mesh, 128, 128);
	}

	@Override
	public void setupAnim(ArtilleryRenderState state) {
		super.setupAnim(state);
		this.turret.yRot = state.turretYaw * DEG;
		this.barrel.xRot = -state.elevation * DEG;
		this.barrel.z = this.barrelRestZ + state.recoil * recoilTravel;
	}
}
