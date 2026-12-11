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
 * Falcon loitering drone: a small fixed-wing aircraft with a slim fuselage, swept wings with winglets, a fin and a
 * pusher propeller at the tail. Nose towards -Z, belly touching y = 24, about 2.7 blocks long and 2.8 blocks wide.
 * Texture (64x64, tools/gen_falcon.py): grey paint at y 0-31, dark metal at y 32-47, orange nose tip at y 48-63.
 * Every box takes its look from the zone its texture offset points into and has to fit into it.
 */
public class FalconModel extends EntityModel<FalconRenderState> {
	public static final ModelLayerLocation LAYER = new ModelLayerLocation(MilitaryMod.id("falcon_drone"), "main");
	private static final int PAINT = 0;
	private static final int DARK = 32;
	private static final int ACCENT = 48;
	private final ModelPart prop;
	private final ModelPart wingRight;
	private final ModelPart wingLeft;

	public FalconModel(ModelPart root) {
		super(root);
		this.prop = root.getChild("prop");
		this.wingRight = root.getChild("wing_right");
		this.wingLeft = root.getChild("wing_left");
	}

	public static LayerDefinition createLayer() {
		MeshDefinition mesh = new MeshDefinition();
		PartDefinition root = mesh.getRoot();
		root.addOrReplaceChild("body", CubeListBuilder.create()
			// fuselage, nose cone, orange nose tip, dorsal spine, tail boom
			.texOffs(0, PAINT).addBox(-3.0F, 16.0F, -12.0F, 6.0F, 6.0F, 26.0F)
			.texOffs(0, PAINT).addBox(-2.5F, 16.5F, -17.0F, 5.0F, 5.0F, 5.0F)
			.texOffs(0, ACCENT).addBox(-1.5F, 17.5F, -21.0F, 3.0F, 3.0F, 4.0F)
			.texOffs(0, PAINT).addBox(-1.5F, 14.0F, 0.0F, 3.0F, 2.0F, 12.0F)
			.texOffs(0, PAINT).addBox(-2.0F, 17.0F, 14.0F, 4.0F, 4.0F, 6.0F)
			// exhaust ring and the sensor ball under the nose
			.texOffs(0, DARK).addBox(-1.5F, 17.5F, 20.0F, 3.0F, 3.0F, 2.0F)
			.texOffs(0, DARK).addBox(-1.5F, 22.0F, -15.0F, 3.0F, 2.0F, 3.0F), PartPose.ZERO);
		// swept wings hinged at the fuselage (they fold up on the launch rail): three steps per side, a winglet at the tip
		root.addOrReplaceChild("wing_right", CubeListBuilder.create()
			.texOffs(0, PAINT).addBox(0.0F, -0.5F, -2.0F, 7.0F, 1.5F, 14.0F)
			.texOffs(0, PAINT).addBox(7.0F, -0.5F, 2.0F, 6.0F, 1.5F, 10.0F)
			.texOffs(0, PAINT).addBox(13.0F, -0.5F, 6.0F, 5.0F, 1.5F, 6.0F)
			.texOffs(0, PAINT).addBox(17.0F, -3.5F, 7.0F, 1.0F, 4.0F, 5.0F), PartPose.offset(3.0F, 19.0F, 0.0F));
		root.addOrReplaceChild("wing_left", CubeListBuilder.create()
			.texOffs(0, PAINT).addBox(-7.0F, -0.5F, -2.0F, 7.0F, 1.5F, 14.0F)
			.texOffs(0, PAINT).addBox(-13.0F, -0.5F, 2.0F, 6.0F, 1.5F, 10.0F)
			.texOffs(0, PAINT).addBox(-18.0F, -0.5F, 6.0F, 5.0F, 1.5F, 6.0F)
			.texOffs(0, PAINT).addBox(-18.0F, -3.5F, 7.0F, 1.0F, 4.0F, 5.0F), PartPose.offset(-3.0F, 19.0F, 0.0F));
		root.addOrReplaceChild("tail", CubeListBuilder.create()
			// fin in two steps and the small tailplanes
			.texOffs(0, PAINT).addBox(-0.5F, 9.0F, 13.0F, 1.0F, 7.0F, 7.0F)
			.texOffs(0, PAINT).addBox(-0.5F, 7.0F, 17.0F, 1.0F, 3.0F, 3.0F)
			.texOffs(0, PAINT).addBox(2.0F, 18.0F, 15.0F, 6.0F, 1.0F, 5.0F)
			.texOffs(0, PAINT).addBox(-8.0F, 18.0F, 15.0F, 6.0F, 1.0F, 5.0F), PartPose.ZERO);
		// pusher propeller behind the exhaust ring: hub and two crossed blades
		root.addOrReplaceChild("prop", CubeListBuilder.create()
			.texOffs(0, DARK).addBox(-1.0F, -1.0F, -1.0F, 2.0F, 2.0F, 2.0F)
			.texOffs(0, DARK).addBox(-0.5F, -6.0F, -0.25F, 1.0F, 12.0F, 0.5F)
			.texOffs(0, DARK).addBox(-6.0F, -0.5F, -0.25F, 12.0F, 1.0F, 0.5F), PartPose.offset(0.0F, 19.0F, 23.0F));
		return LayerDefinition.create(mesh, 64, 64);
	}

	@Override
	public void setupAnim(FalconRenderState state) {
		super.setupAnim(state);
		this.prop.zRot = (float) Math.toRadians(state.rotor);
		// the model is drawn upside down (y points down), so a negative angle lifts the right wing tip
		this.wingRight.zRot = -state.fold * 1.45F;
		this.wingLeft.zRot = state.fold * 1.45F;
	}
}
