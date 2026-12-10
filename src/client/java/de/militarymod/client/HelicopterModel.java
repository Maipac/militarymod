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
 * Attack helicopter with a tandem cockpit (gunner in front, pilot behind), stub wings with rocket pods and missile rails,
 * a chin cannon and a four-blade main rotor. Rendered at the normal scale (16 model units = 1 block), nose towards -Z.
 *
 * <p>Boxes are written in blocks in the helicopter's own frame (x to the left, y up from the ground, z forward, the same
 * frame the entity uses for seats and muzzles) and converted by {@link #box}. Like the convoy vehicles the texture has
 * horizontal zones, and a box takes its look from the zone its texture offset points into (tools/gen_helicopter.py):
 * camouflage, dark metal, glass and light grey.
 */
public class HelicopterModel extends EntityModel<HelicopterRenderState> {
	public static final ModelLayerLocation LAYER = new ModelLayerLocation(MilitaryMod.id("attack_helicopter"), "main");

	// first texture row of each zone
	private static final int CAMO = 0;
	private static final int DARK = 112;
	private static final int GLASS = 184;
	private static final int LIGHT = 224;

	private final ModelPart rotor;
	private final ModelPart tailRotor;
	private final ModelPart missiles;

	public HelicopterModel(ModelPart root) {
		super(root);
		this.rotor = root.getChild("rotor");
		this.tailRotor = root.getChild("tail_rotor");
		this.missiles = root.getChild("missiles");
	}

	/** A box in blocks: (x, y, z) is the corner with the lowest x, y and z, (w, h, d) the size to the left, up and forwards. */
	private static CubeListBuilder box(CubeListBuilder b, int zone, float x, float y, float z, float w, float h, float d) {
		return b.texOffs(0, zone).addBox(x * 16.0F, 24.0F - (y + h) * 16.0F, -(z + d) * 16.0F, w * 16.0F, h * 16.0F, d * 16.0F);
	}

	public static LayerDefinition createLayer() {
		MeshDefinition mesh = new MeshDefinition();
		PartDefinition root = mesh.getRoot();

		CubeListBuilder body = CubeListBuilder.create();
		// fuselage and nose
		box(body, CAMO, -0.7F, 0.55F, -1.6F, 1.4F, 0.85F, 3.5F);
		box(body, CAMO, -0.5F, 0.6F, 1.9F, 1.0F, 0.7F, 1.0F);
		box(body, DARK, -0.3F, 0.7F, 2.9F, 0.6F, 0.4F, 0.25F);
		// chin turret with the cannon
		box(body, DARK, -0.2F, 0.46F, 2.2F, 0.4F, 0.3F, 0.5F);
		box(body, DARK, -0.06F, 0.52F, 2.6F, 0.12F, 0.12F, 0.85F);
		// canopies: gunner in front, pilot behind
		box(body, GLASS, -0.45F, 1.3F, 1.1F, 0.9F, 0.3F, 1.2F);
		box(body, GLASS, -0.5F, 1.4F, -0.6F, 1.0F, 0.4F, 1.5F);
		// engine nacelles and the rotor mast
		box(body, DARK, 0.25F, 1.4F, -1.5F, 0.4F, 0.45F, 0.95F);
		box(body, DARK, -0.65F, 1.4F, -1.5F, 0.4F, 0.45F, 0.95F);
		box(body, DARK, -0.12F, 1.8F, -0.42F, 0.24F, 1.0F, 0.24F);
		// tail boom, fin and stabiliser
		box(body, CAMO, -0.18F, 1.0F, -4.0F, 0.36F, 0.42F, 2.4F);
		box(body, CAMO, -0.14F, 1.05F, -6.4F, 0.28F, 0.35F, 2.4F);
		box(body, CAMO, -0.06F, 1.05F, -6.6F, 0.12F, 1.2F, 0.9F);
		box(body, CAMO, -0.9F, 1.3F, -6.2F, 1.8F, 0.08F, 0.7F);
		// stub wings with the rocket pods
		box(body, CAMO, 0.7F, 0.95F, -0.9F, 1.25F, 0.1F, 0.9F);
		box(body, CAMO, -1.95F, 0.95F, -0.9F, 1.25F, 0.1F, 0.9F);
		box(body, DARK, 1.45F, 0.5F, -0.2F, 0.4F, 0.45F, 2.15F);
		box(body, DARK, -1.85F, 0.5F, -0.2F, 0.4F, 0.45F, 2.15F);
		// skids and their struts
		box(body, DARK, 0.74F, 0.0F, -1.9F, 0.2F, 0.14F, 4.0F);
		box(body, DARK, -0.94F, 0.0F, -1.9F, 0.2F, 0.14F, 4.0F);
		box(body, DARK, 0.7F, 0.14F, 1.2F, 0.12F, 0.45F, 0.12F);
		box(body, DARK, 0.7F, 0.14F, -1.0F, 0.12F, 0.45F, 0.12F);
		box(body, DARK, -0.82F, 0.14F, 1.2F, 0.12F, 0.45F, 0.12F);
		box(body, DARK, -0.82F, 0.14F, -1.0F, 0.12F, 0.45F, 0.12F);
		root.addOrReplaceChild("body", body, PartPose.ZERO);

		// four guided missiles hang under the wings while they are loaded
		CubeListBuilder rails = CubeListBuilder.create();
		box(rails, LIGHT, 0.95F, 0.78F, -0.5F, 0.2F, 0.17F, 1.4F);
		box(rails, LIGHT, 1.15F, 0.78F, -0.5F, 0.2F, 0.17F, 1.4F);
		box(rails, LIGHT, -1.15F, 0.78F, -0.5F, 0.2F, 0.17F, 1.4F);
		box(rails, LIGHT, -1.35F, 0.78F, -0.5F, 0.2F, 0.17F, 1.4F);
		root.addOrReplaceChild("missiles", rails, PartPose.ZERO);

		// main rotor: hub and four blades (two of them in a child part turned by 90 degrees, so every box stays short
		// enough for the dark zone of the texture), turning around the mast (z = -0.3 blocks, top at 2.9 blocks)
		PartDefinition rotor = root.addOrReplaceChild("rotor", CubeListBuilder.create()
			.texOffs(0, DARK).addBox(-3.0F, -2.0F, -3.0F, 6.0F, 3.0F, 6.0F)
			.texOffs(0, DARK).addBox(0.0F, -1.0F, -4.0F, 80.0F, 2.0F, 8.0F)
			.texOffs(0, DARK).addBox(-80.0F, -1.0F, -4.0F, 80.0F, 2.0F, 8.0F),
			PartPose.offset(0.0F, 24.0F - 2.9F * 16.0F, 0.3F * 16.0F));
		rotor.addOrReplaceChild("cross", CubeListBuilder.create()
			.texOffs(0, DARK).addBox(0.0F, -1.0F, -4.0F, 80.0F, 2.0F, 8.0F)
			.texOffs(0, DARK).addBox(-80.0F, -1.0F, -4.0F, 80.0F, 2.0F, 8.0F),
			PartPose.rotation(0.0F, (float) (Math.PI / 2.0), 0.0F));

		// tail rotor on the left side of the fin
		root.addOrReplaceChild("tail_rotor", CubeListBuilder.create()
			.texOffs(0, DARK).addBox(-0.5F, -11.0F, -1.5F, 1.0F, 22.0F, 3.0F)
			.texOffs(0, DARK).addBox(-0.5F, -1.5F, -11.0F, 1.0F, 3.0F, 22.0F),
			PartPose.offset(0.16F * 16.0F, 24.0F - 1.7F * 16.0F, 6.45F * 16.0F));
		return LayerDefinition.create(mesh, 256, 256);
	}

	@Override
	public void setupAnim(HelicopterRenderState state) {
		super.setupAnim(state);
		this.missiles.visible = state.missiles;
		this.rotor.yRot = state.rotorAngle * (float) (Math.PI / 180.0);
		this.tailRotor.xRot = state.rotorAngle * 2.2F * (float) (Math.PI / 180.0);
	}
}
