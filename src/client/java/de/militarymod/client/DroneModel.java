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
 * Quadcopter: flat body with a camera gimbal under the nose, crossed arms with four spinning rotors, two skids.
 * The kamikaze version carries a warhead on its nose. Nose towards -Z, skids touching y = 24.
 * UV regions of the 64x64 texture (tools/gen_textures_v15.py): paint at (0,0), dark parts at (0,16), rotor
 * blades at (0,32), camera lens at (40,16), warhead at (0,40).
 */
public class DroneModel extends EntityModel<DroneRenderState> {
	public static final ModelLayerLocation LAYER = new ModelLayerLocation(MilitaryMod.id("drone"), "main");
	private static final String[] ROTORS = {"rotor_fl", "rotor_fr", "rotor_bl", "rotor_br"};
	private final ModelPart[] rotors = new ModelPart[4];
	private final ModelPart warhead;

	public DroneModel(ModelPart root) {
		super(root);
		for (int i = 0; i < 4; i++) {
			rotors[i] = root.getChild(ROTORS[i]);
		}
		this.warhead = root.getChild("warhead");
	}

	public static LayerDefinition createLayer() {
		MeshDefinition mesh = new MeshDefinition();
		PartDefinition root = mesh.getRoot();
		root.addOrReplaceChild("body", CubeListBuilder.create()
			.texOffs(0, 0).addBox(-3.0F, 18.0F, -4.0F, 6.0F, 3.0F, 8.0F)
			.texOffs(0, 0).addBox(-2.5F, 16.0F, -3.0F, 5.0F, 2.0F, 6.0F)
			// battery pack and the camera gimbal
			.texOffs(0, 16).addBox(-2.0F, 21.0F, 0.0F, 4.0F, 1.5F, 4.0F)
			.texOffs(0, 16).addBox(-1.5F, 21.0F, -5.5F, 3.0F, 3.0F, 3.0F)
			.texOffs(40, 16).addBox(-1.0F, 21.5F, -6.5F, 2.0F, 2.0F, 1.0F)
			// skids
			.texOffs(0, 16).addBox(-5.0F, 23.0F, -4.0F, 1.0F, 1.0F, 8.0F)
			.texOffs(0, 16).addBox(4.0F, 23.0F, -4.0F, 1.0F, 1.0F, 8.0F)
			.texOffs(0, 16).addBox(-5.0F, 21.0F, -2.0F, 1.0F, 2.0F, 1.0F)
			.texOffs(0, 16).addBox(4.0F, 21.0F, -2.0F, 1.0F, 2.0F, 1.0F), PartPose.ZERO);
		root.addOrReplaceChild("arms", CubeListBuilder.create()
			.texOffs(0, 16).addBox(-8.0F, 19.5F, -0.75F, 16.0F, 1.5F, 1.5F)
			.texOffs(0, 16).addBox(-0.75F, 19.5F, -8.0F, 1.5F, 1.5F, 16.0F), PartPose.rotation(0.0F, (float) Math.PI / 4.0F, 0.0F));
		root.addOrReplaceChild("warhead", CubeListBuilder.create()
			.texOffs(0, 40).addBox(-2.0F, 19.0F, -10.0F, 4.0F, 4.0F, 6.0F)
			.texOffs(0, 40).addBox(-1.0F, 20.0F, -11.5F, 2.0F, 2.0F, 1.5F), PartPose.ZERO);
		float d = 5.7F;
		float[][] at = {{-d, -d}, {d, -d}, {-d, d}, {d, d}};
		for (int i = 0; i < 4; i++) {
			root.addOrReplaceChild(ROTORS[i], CubeListBuilder.create()
				.texOffs(0, 16).addBox(-1.0F, 0.0F, -1.0F, 2.0F, 2.5F, 2.0F)
				.texOffs(0, 32).addBox(-3.5F, -1.0F, -0.5F, 7.0F, 0.5F, 1.0F)
				.texOffs(0, 32).addBox(-0.5F, -1.0F, -3.5F, 1.0F, 0.5F, 7.0F), PartPose.offset(at[i][0], 18.0F, at[i][1]));
		}
		return LayerDefinition.create(mesh, 64, 64);
	}

	@Override
	public void setupAnim(DroneRenderState state) {
		super.setupAnim(state);
		for (int i = 0; i < 4; i++) {
			float dir = (i == 0 || i == 3) ? 1.0F : -1.0F;
			rotors[i].yRot = (float) Math.toRadians(state.rotor) * dir;
		}
		this.warhead.visible = state.kamikaze;
	}
}
