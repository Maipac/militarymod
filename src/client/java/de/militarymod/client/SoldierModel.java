package de.militarymod.client;

import de.militarymod.MilitaryMod;
import de.militarymod.entity.SoldierEntity;
import net.minecraft.client.model.HumanoidModel;
import net.minecraft.client.model.geom.ModelLayerLocation;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.model.geom.PartPose;
import net.minecraft.client.model.geom.builders.CubeDeformation;
import net.minecraft.client.model.geom.builders.CubeListBuilder;
import net.minecraft.client.model.geom.builders.LayerDefinition;
import net.minecraft.client.model.geom.builders.MeshDefinition;
import net.minecraft.client.model.geom.builders.PartDefinition;

/**
 * A humanoid with the gear of the special forces on top: night vision goggles, gas mask, shoulder plates, backpack with
 * radio, ammunition box and the railgunner's scope. Ordinary soldiers hide all of it. The extra boxes use the lower half of
 * the 64x64 skin, see tools/gen_special_forces.py.
 */
public class SoldierModel extends HumanoidModel<SoldierRenderState> {
	public static final ModelLayerLocation LAYER = new ModelLayerLocation(MilitaryMod.id("soldier"), "main");

	private final ModelPart goggles;
	private final ModelPart mask;
	private final ModelPart scope;
	private final ModelPart rightPlate;
	private final ModelPart leftPlate;
	private final ModelPart pack;
	private final ModelPart antenna;
	private final ModelPart ammoBox;

	public SoldierModel(ModelPart root) {
		super(root);
		ModelPart head = root.getChild("head");
		ModelPart body = root.getChild("body");
		this.goggles = head.getChild("goggles");
		this.mask = head.getChild("mask");
		this.scope = head.getChild("scope");
		this.rightPlate = root.getChild("right_arm").getChild("right_plate");
		this.leftPlate = root.getChild("left_arm").getChild("left_plate");
		this.pack = body.getChild("pack");
		this.antenna = body.getChild("antenna");
		this.ammoBox = body.getChild("ammo_box");
	}

	public static LayerDefinition createLayer() {
		MeshDefinition mesh = HumanoidModel.createMesh(CubeDeformation.NONE, 0.0F);
		PartDefinition root = mesh.getRoot();
		PartDefinition head = root.getChild("head");
		PartDefinition body = root.getChild("body");
		// the face is at z = -4; the eyes about 4 units below the top of the head
		head.addOrReplaceChild("goggles", CubeListBuilder.create()
			.texOffs(0, 32).addBox(-2.8F, -5.0F, -7.2F, 2, 2, 3)
			.texOffs(0, 32).addBox(0.8F, -5.0F, -7.2F, 2, 2, 3)
			.texOffs(12, 32).addBox(-1.0F, -7.0F, -5.2F, 2, 2, 1), PartPose.ZERO);
		head.addOrReplaceChild("mask", CubeListBuilder.create().texOffs(20, 32).addBox(-2.0F, -3.0F, -5.2F, 4, 3, 1), PartPose.ZERO);
		head.addOrReplaceChild("scope", CubeListBuilder.create().texOffs(0, 56).addBox(1.0F, -5.0F, -7.8F, 2, 2, 4), PartPose.ZERO);
		root.getChild("right_arm").addOrReplaceChild("right_plate",
			CubeListBuilder.create().texOffs(32, 32).addBox(-3.8F, -2.8F, -2.5F, 5, 3, 5), PartPose.ZERO);
		root.getChild("left_arm").addOrReplaceChild("left_plate",
			CubeListBuilder.create().texOffs(32, 32).mirror().addBox(-1.2F, -2.8F, -2.5F, 5, 3, 5), PartPose.ZERO);
		body.addOrReplaceChild("pack", CubeListBuilder.create().texOffs(0, 40).addBox(-3.0F, 1.0F, 2.0F, 6, 8, 3), PartPose.ZERO);
		body.addOrReplaceChild("antenna", CubeListBuilder.create().texOffs(20, 40).addBox(1.5F, -6.0F, 3.0F, 1, 7, 1), PartPose.ZERO);
		body.addOrReplaceChild("ammo_box", CubeListBuilder.create().texOffs(28, 40).addBox(-4.0F, 0.5F, 2.0F, 8, 9, 4), PartPose.ZERO);
		return LayerDefinition.create(mesh, 64, 64);
	}

	@Override
	public void setupAnim(SoldierRenderState state) {
		super.setupAnim(state);
		SoldierEntity.Role role = state.role;
		this.goggles.visible = role == SoldierEntity.Role.COMMANDO;
		this.mask.visible = role == SoldierEntity.Role.BREACHER;
		this.scope.visible = role == SoldierEntity.Role.RAILGUNNER;
		// on the general's skin the plates are golden epaulettes
		this.rightPlate.visible = this.leftPlate.visible = role == SoldierEntity.Role.BREACHER || role == SoldierEntity.Role.HEAVY
			|| state.general;
		this.pack.visible = role == SoldierEntity.Role.COMMANDO || role == SoldierEntity.Role.BREACHER
			|| role == SoldierEntity.Role.RAILGUNNER;
		this.antenna.visible = role == SoldierEntity.Role.COMMANDO;
		this.ammoBox.visible = role == SoldierEntity.Role.HEAVY;
	}
}
