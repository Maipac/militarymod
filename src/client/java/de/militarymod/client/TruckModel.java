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

/** Eight-wheeled missile truck with a cab at the front (-Z) and a launch rail hinged at the rear. */
public class TruckModel extends EntityModel<TruckRenderState> {
	public static final ModelLayerLocation LAYER = new ModelLayerLocation(MilitaryMod.id("missile_truck"), "main");
	private final ModelPart rail;

	public TruckModel(ModelPart root) {
		super(root);
		this.rail = root.getChild("rail");
	}

	public static LayerDefinition createLayer() {
		MeshDefinition mesh = new MeshDefinition();
		PartDefinition root = mesh.getRoot();
		CubeListBuilder wheels = CubeListBuilder.create();
		for (int z : new int[] {-32, -18, 12, 26}) {
			wheels.texOffs(0, 0).addBox(-17.0F, 14.0F, z - 5.0F, 4.0F, 10.0F, 10.0F);
			wheels.texOffs(0, 0).addBox(13.0F, 14.0F, z - 5.0F, 4.0F, 10.0F, 10.0F);
		}
		root.addOrReplaceChild("wheels", wheels, PartPose.ZERO);
		root.addOrReplaceChild("chassis", CubeListBuilder.create()
			.texOffs(0, 30).addBox(-15.0F, 9.0F, -44.0F, 30.0F, 5.0F, 82.0F), PartPose.ZERO);
		root.addOrReplaceChild("cab", CubeListBuilder.create()
			.texOffs(0, 120).addBox(-15.0F, -8.0F, -44.0F, 30.0F, 17.0F, 16.0F)
			.texOffs(100, 120).addBox(-14.0F, -2.0F, -28.0F, 28.0F, 11.0F, 6.0F), PartPose.ZERO);
		// hinged launch rail, pivot at the rear end of the chassis
		root.addOrReplaceChild("rail", CubeListBuilder.create()
			.texOffs(0, 160).addBox(-12.0F, -2.0F, -66.0F, 24.0F, 2.0F, 66.0F)
			.texOffs(180, 160).addBox(-13.0F, -6.0F, -6.0F, 2.0F, 6.0F, 6.0F)
			.texOffs(180, 160).addBox(11.0F, -6.0F, -6.0F, 2.0F, 6.0F, 6.0F), PartPose.offset(0.0F, 8.0F, 34.0F));
		return LayerDefinition.create(mesh, 256, 256);
	}

	@Override
	public void setupAnim(TruckRenderState state) {
		super.setupAnim(state);
		this.rail.xRot = -state.erect * ((float) Math.PI / 2.0F);
	}
}
