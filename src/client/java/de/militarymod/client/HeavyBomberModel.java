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
import net.minecraft.util.Mth;

/**
 * Four-engine heavy bomber with a glazed nose, high wings and a long bomb bay. The renderer draws it at twice the
 * size, so one model unit is 1/8 block. Nose towards -Z, wheels touching y = 24.
 * UV regions (tools/gen_textures_v15.py): paint at (0,0), glass at (0,92), dark parts at (0,138), tail fin at (130,92),
 * tyres at (0,186), struts at (60,186), propeller blades at (100,186).
 */
public class HeavyBomberModel extends EntityModel<JetRenderState> {
	public static final ModelLayerLocation LAYER = new ModelLayerLocation(MilitaryMod.id("heavy_bomber"), "main");
	/** Engine positions (x), at the front of the nacelles. */
	private static final float[] ENGINE_X = {-84.0F, -40.0F, 40.0F, 84.0F};
	private final ModelPart gear;
	private final ModelPart[] props = new ModelPart[4];

	public HeavyBomberModel(ModelPart root) {
		super(root);
		this.gear = root.getChild("gear");
		for (int i = 0; i < props.length; i++) {
			props[i] = root.getChild("prop" + i);
		}
	}

	public static LayerDefinition createLayer() {
		MeshDefinition mesh = new MeshDefinition();
		PartDefinition root = mesh.getRoot();
		root.addOrReplaceChild("fuselage", CubeListBuilder.create()
			// glazed bombardier nose, front, middle, rear fuselage and tail cone
			.texOffs(0, 92).addBox(-8.0F, -4.0F, -100.0F, 16.0F, 16.0F, 24.0F)
			.texOffs(0, 0).addBox(-12.0F, -8.0F, -76.0F, 24.0F, 24.0F, 56.0F)
			.texOffs(0, 0).addBox(-12.0F, -8.0F, -20.0F, 24.0F, 24.0F, 64.0F)
			.texOffs(0, 0).addBox(-10.0F, -6.0F, 44.0F, 20.0F, 20.0F, 44.0F)
			.texOffs(0, 0).addBox(-6.0F, -3.0F, 88.0F, 12.0F, 12.0F, 24.0F)
			// dorsal turret, belly radome, bomb bay doors
			.texOffs(0, 138).addBox(-4.0F, -12.0F, 0.0F, 8.0F, 4.0F, 10.0F)
			.texOffs(0, 138).addBox(-5.0F, 16.0F, -60.0F, 10.0F, 3.0F, 14.0F)
			.texOffs(0, 138).addBox(-8.0F, 16.0F, -12.0F, 16.0F, 1.0F, 44.0F), PartPose.ZERO);
		root.addOrReplaceChild("cockpit", CubeListBuilder.create()
			.texOffs(0, 92).addBox(-9.0F, -14.0F, -70.0F, 18.0F, 6.0F, 26.0F), PartPose.ZERO);
		root.addOrReplaceChild("wings", CubeListBuilder.create()
			.texOffs(0, 0).addBox(12.0F, -2.0F, -16.0F, 48.0F, 6.0F, 48.0F)
			.texOffs(0, 0).addBox(-60.0F, -2.0F, -16.0F, 48.0F, 6.0F, 48.0F)
			.texOffs(0, 0).addBox(60.0F, -1.0F, -8.0F, 48.0F, 5.0F, 36.0F)
			.texOffs(0, 0).addBox(-108.0F, -1.0F, -8.0F, 48.0F, 5.0F, 36.0F)
			.texOffs(0, 0).addBox(108.0F, 0.0F, 0.0F, 40.0F, 4.0F, 24.0F)
			.texOffs(0, 0).addBox(-148.0F, 0.0F, 0.0F, 40.0F, 4.0F, 24.0F), PartPose.ZERO);
		CubeListBuilder nacelles = CubeListBuilder.create();
		for (float x : ENGINE_X) {
			nacelles.texOffs(0, 0).addBox(x - 6.0F, 4.0F, -22.0F, 12.0F, 12.0F, 34.0F);
		}
		root.addOrReplaceChild("nacelles", nacelles, PartPose.ZERO);
		for (int i = 0; i < ENGINE_X.length; i++) {
			root.addOrReplaceChild("prop" + i, CubeListBuilder.create()
				.texOffs(100, 186).addBox(-1.0F, -14.0F, -0.5F, 2.0F, 28.0F, 1.0F)
				.texOffs(100, 186).addBox(-14.0F, -1.0F, -0.5F, 28.0F, 2.0F, 1.0F)
				.texOffs(0, 138).addBox(-2.5F, -2.5F, -1.5F, 5.0F, 5.0F, 2.0F), PartPose.offset(ENGINE_X[i], 10.0F, -23.0F));
		}
		root.addOrReplaceChild("tail", CubeListBuilder.create()
			.texOffs(0, 0).addBox(12.0F, 2.0F, 86.0F, 32.0F, 4.0F, 24.0F)
			.texOffs(0, 0).addBox(-44.0F, 2.0F, 86.0F, 32.0F, 4.0F, 24.0F)
			.texOffs(130, 92).addBox(-2.0F, -34.0F, 78.0F, 4.0F, 34.0F, 34.0F), PartPose.ZERO);
		root.addOrReplaceChild("gear", CubeListBuilder.create()
			// nose wheel and the two main gear legs
			.texOffs(60, 186).addBox(-1.0F, 16.0F, -60.0F, 2.0F, 6.0F, 2.0F)
			.texOffs(0, 186).addBox(-5.0F, 18.0F, -62.0F, 10.0F, 6.0F, 6.0F)
			.texOffs(60, 186).addBox(-26.0F, 4.0F, -1.0F, 2.0F, 10.0F, 2.0F)
			.texOffs(60, 186).addBox(24.0F, 4.0F, -1.0F, 2.0F, 10.0F, 2.0F)
			.texOffs(0, 186).addBox(-31.0F, 14.0F, -6.0F, 10.0F, 10.0F, 12.0F)
			.texOffs(0, 186).addBox(21.0F, 14.0F, -6.0F, 10.0F, 10.0F, 12.0F), PartPose.ZERO);
		return LayerDefinition.create(mesh, 256, 256);
	}

	@Override
	public void setupAnim(JetRenderState state) {
		super.setupAnim(state);
		this.gear.visible = state.gearDown;
		float spin = state.ageInTicks * (0.15F + state.speed * 0.9F);
		for (int i = 0; i < props.length; i++) {
			props[i].zRot = spin + i * 0.4F;
		}
	}
}
