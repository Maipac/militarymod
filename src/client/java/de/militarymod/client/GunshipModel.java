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
 * Four-engine high-wing gunship. Rendered at twice the usual scale (8 model units = 1 block); nose towards -Z,
 * the side guns on +X (the aircraft's left), wheels touching y = 24.
 */
public class GunshipModel extends EntityModel<GunshipRenderState> {
	public static final ModelLayerLocation LAYER = new ModelLayerLocation(MilitaryMod.id("gunship"), "main");
	public static final float RENDER_SCALE = 2.0F;
	private static final float[] ENGINE_X = {-72.0F, -36.0F, 36.0F, 72.0F};
	private final ModelPart gear;
	private final ModelPart rockets;
	private final ModelPart[] props = new ModelPart[4];

	public GunshipModel(ModelPart root) {
		super(root);
		this.gear = root.getChild("gear");
		this.rockets = root.getChild("rockets");
		for (int i = 0; i < props.length; i++) {
			props[i] = root.getChild("prop" + i);
		}
	}

	public static LayerDefinition createLayer() {
		MeshDefinition mesh = new MeshDefinition();
		PartDefinition root = mesh.getRoot();

		CubeListBuilder fuselage = CubeListBuilder.create();
		for (int z = -88; z < 88; z += 44) {
			fuselage.texOffs(0, 0).addBox(-12.0F, -8.0F, z, 24.0F, 26.0F, 44.0F);
		}
		fuselage
			// nose, radome and cockpit glazing
			.texOffs(0, 72).addBox(-10.0F, -4.0F, -100.0F, 20.0F, 20.0F, 12.0F)
			.texOffs(64, 72).addBox(-7.0F, 0.0F, -106.0F, 14.0F, 14.0F, 6.0F)
			.texOffs(104, 72).addBox(-10.0F, -11.0F, -92.0F, 20.0F, 4.0F, 12.0F)
			// upswept tail cone
			.texOffs(0, 104).addBox(-10.0F, -8.0F, 88.0F, 20.0F, 16.0F, 24.0F)
			.texOffs(88, 104).addBox(-6.0F, -8.0F, 112.0F, 12.0F, 8.0F, 8.0F);
		root.addOrReplaceChild("fuselage", fuselage, PartPose.ZERO);

		root.addOrReplaceChild("tail", CubeListBuilder.create()
			.texOffs(176, 0).addBox(-1.5F, -60.0F, 92.0F, 3.0F, 52.0F, 32.0F)
			.texOffs(0, 146).addBox(2.0F, -8.0F, 104.0F, 46.0F, 3.0F, 20.0F)
			.texOffs(0, 146).addBox(-48.0F, -8.0F, 104.0F, 46.0F, 3.0F, 20.0F), PartPose.ZERO);

		CubeListBuilder wing = CubeListBuilder.create();
		for (int x = -120; x < 120; x += 60) {
			wing.texOffs(0, 170).addBox(x, -12.0F, -24.0F, 60.0F, 4.0F, 32.0F);
		}
		for (float x : ENGINE_X) {
			wing.texOffs(136, 104).addBox(x - 5.0F, -10.0F, -36.0F, 10.0F, 12.0F, 36.0F);
		}
		root.addOrReplaceChild("wing", wing, PartPose.ZERO);

		for (int i = 0; i < ENGINE_X.length; i++) {
			root.addOrReplaceChild("prop" + i, CubeListBuilder.create()
				.texOffs(184, 170).addBox(-1.0F, -14.0F, -0.5F, 2.0F, 28.0F, 1.0F)
				.texOffs(192, 170).addBox(-14.0F, -1.0F, -0.5F, 28.0F, 2.0F, 1.0F), PartPose.offset(ENGINE_X[i], -4.0F, -37.0F));
		}

		root.addOrReplaceChild("guns", CubeListBuilder.create()
			// 25 mm Gatling ahead of the wing
			.texOffs(44, 208).addBox(12.0F, 4.0F, -60.0F, 4.0F, 6.0F, 6.0F)
			.texOffs(0, 208).addBox(16.0F, 6.0F, -58.5F, 14.0F, 3.0F, 3.0F)
			// 40 mm Bofors behind the wing
			.texOffs(110, 208).addBox(12.0F, 2.0F, 30.0F, 6.0F, 8.0F, 8.0F)
			.texOffs(66, 208).addBox(18.0F, 4.5F, 32.5F, 16.0F, 3.0F, 3.0F)
			// 105 mm howitzer at the rear
			.texOffs(206, 208).addBox(12.0F, 0.0F, 58.0F, 8.0F, 12.0F, 12.0F)
			.texOffs(140, 208).addBox(20.0F, 3.0F, 61.0F, 22.0F, 6.0F, 6.0F)
			// sensor turret under the nose
			.texOffs(0, 222).addBox(6.0F, 18.0F, -76.0F, 8.0F, 6.0F, 8.0F), PartPose.ZERO);

		root.addOrReplaceChild("rockets", CubeListBuilder.create()
			.texOffs(118, 234).addBox(88.0F, -8.0F, -20.0F, 4.0F, 4.0F, 16.0F)
			.texOffs(118, 234).addBox(-92.0F, -8.0F, -20.0F, 4.0F, 4.0F, 16.0F), PartPose.ZERO);

		root.addOrReplaceChild("gear", CubeListBuilder.create()
			// sponsons with the main gear
			.texOffs(34, 222).addBox(12.0F, 10.0F, -12.0F, 4.0F, 8.0F, 24.0F)
			.texOffs(34, 222).addBox(-16.0F, 10.0F, -12.0F, 4.0F, 8.0F, 24.0F)
			.texOffs(92, 226).addBox(12.0F, 18.0F, -10.0F, 4.0F, 6.0F, 8.0F)
			.texOffs(92, 226).addBox(12.0F, 18.0F, 2.0F, 4.0F, 6.0F, 8.0F)
			.texOffs(92, 226).addBox(-16.0F, 18.0F, -10.0F, 4.0F, 6.0F, 8.0F)
			.texOffs(92, 226).addBox(-16.0F, 18.0F, 2.0F, 4.0F, 6.0F, 8.0F)
			// nose gear
			.texOffs(92, 226).addBox(-2.0F, 18.0F, -88.0F, 4.0F, 6.0F, 8.0F), PartPose.ZERO);
		return LayerDefinition.create(mesh, 256, 256);
	}

	@Override
	public void setupAnim(GunshipRenderState state) {
		super.setupAnim(state);
		this.gear.visible = state.gearDown;
		this.rockets.visible = state.rockets;
		for (int i = 0; i < props.length; i++) {
			// outer and inner engines turn in opposite directions
			props[i].zRot = (i % 2 == 0 ? 1.0F : -1.0F) * state.propAngle;
		}
	}
}
