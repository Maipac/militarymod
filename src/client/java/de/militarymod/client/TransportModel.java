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
 * Transport plane in the spirit of the C-130: a deep, boxy cargo fuselage with an upswept tail and a rear ramp, a high straight wing
 * with four turboprops and a tall fin. The renderer draws it at twice the size, so one model unit is 1/8 block and the texture
 * (512 x 512) has room for the long boxes. The plane faces towards -Z, the wheels touch y = 24.
 *
 * <p>Boxes are written in blocks in the aircraft's own frame (x to the left, y up from the ground, z forward, the same frame the
 * entity uses for its seats) and converted by {@link #box}. Like the other aircraft the texture has horizontal zones, and a box takes
 * its look from the zone its texture offset points into (tools/gen_transport.py): olive drab paint, dark metal, glass and light
 * grey.
 */
public class TransportModel extends EntityModel<JetRenderState> {
	public static final ModelLayerLocation LAYER = new ModelLayerLocation(MilitaryMod.id("transport_plane"), "main");

	/** Model units per block (the renderer scales the model by 2). */
	private static final float S = 8.0F;
	// first texture row of each zone
	private static final int CAMO = 0;
	private static final int DARK = 184;
	private static final int GLASS = 300;
	private static final int LIGHT = 360;

	/** Where the four engines are (x, in blocks) and where the propellers turn (y, z). */
	private static final float[] ENGINE_X = {12.2F, 5.0F, -5.0F, -12.2F};
	private static final float PROP_Y = 4.2F;
	private static final float PROP_Z = 3.65F;
	/** The ramp's hinge, on the floor at the back of the cargo bay, and how far the ramp turns. */
	private static final float HINGE_Y = 1.15F;
	private static final float HINGE_Z = -11.1F;
	private static final float RAMP_LENGTH = 2.6F;
	private static final float RAMP_OPEN_ANGLE = -1.75F;

	private final ModelPart gear;
	private final ModelPart ramp;
	private final ModelPart[] props = new ModelPart[4];

	public TransportModel(ModelPart root) {
		super(root);
		this.gear = root.getChild("gear");
		this.ramp = root.getChild("ramp");
		for (int i = 0; i < props.length; i++) {
			props[i] = root.getChild("prop" + i);
		}
	}

	/** A box in blocks: (x, y, z) is the corner with the lowest x, y and z, (w, h, d) the size to the left, up and forwards. */
	private static CubeListBuilder box(CubeListBuilder b, int zone, float x, float y, float z, float w, float h, float d) {
		return b.texOffs(0, zone).addBox(x * S, 24.0F - (y + h) * S, -(z + d) * S, w * S, h * S, d * S);
	}

	/** The same box on both sides of the aircraft: {@code x} is the lowest x of the left one (x >= 0). */
	private static void pair(CubeListBuilder b, int zone, float x, float y, float z, float w, float h, float d) {
		box(b, zone, x, y, z, w, h, d);
		box(b, zone, -x - w, y, z, w, h, d);
	}

	public static LayerDefinition createLayer() {
		MeshDefinition mesh = new MeshDefinition();
		PartDefinition root = mesh.getRoot();

		CubeListBuilder body = CubeListBuilder.create();
		// fuselage: the cargo bay, the flight deck, the nose with its dark radome, the upswept tail (the ramp closes the gap below it)
		box(body, CAMO, -2.2F, 1.1F, -11.0F, 4.4F, 4.0F, 18.0F);
		box(body, CAMO, -1.9F, 1.5F, 7.0F, 3.8F, 3.7F, 4.0F);
		box(body, CAMO, -1.4F, 1.9F, 11.0F, 2.8F, 2.9F, 1.6F);
		box(body, DARK, -0.9F, 2.3F, 12.6F, 1.8F, 2.0F, 1.0F);
		box(body, CAMO, -1.7F, 3.8F, -15.0F, 3.4F, 1.3F, 4.0F);
		box(body, CAMO, -1.0F, 4.1F, -18.0F, 2.0F, 1.0F, 3.0F);
		// the belly keel and the dark seam where the ramp door sits
		box(body, CAMO, -1.5F, 0.8F, -9.0F, 3.0F, 0.3F, 15.0F);
		box(body, DARK, -1.75F, 1.1F, -11.15F, 3.5F, 0.15F, 0.2F);
		// flight deck: windscreen, side windows and the raised canopy the pilots look out of
		box(body, GLASS, -1.7F, 3.6F, 10.9F, 3.4F, 1.1F, 0.25F);
		box(body, GLASS, -1.5F, 5.2F, 8.0F, 3.0F, 0.5F, 2.8F);
		pair(body, GLASS, 1.85F, 3.7F, 8.2F, 0.1F, 0.9F, 2.4F);
		box(body, CAMO, -1.9F, 5.2F, 7.0F, 3.8F, 0.3F, 1.0F);
		// paratroop doors on both sides, with dark frames
		pair(body, DARK, 2.2F, 1.9F, -9.4F, 0.06F, 2.5F, 3.2F);
		pair(body, GLASS, 2.2F, 3.3F, -8.8F, 0.08F, 0.6F, 0.6F);
		// the benches along the walls (seen from inside only)
		pair(body, DARK, 1.15F, 1.3F, -10.0F, 0.95F, 0.5F, 9.4F);
		pair(body, DARK, 1.95F, 1.8F, -10.0F, 0.15F, 1.4F, 9.4F);

		// high wing: centre section over the fuselage and three panels per side that taper towards the tip, flaps on the trailing edge
		box(body, CAMO, -2.2F, 5.1F, -3.2F, 4.4F, 0.4F, 5.8F);
		pair(body, CAMO, 2.2F, 4.9F, -3.2F, 7.8F, 0.55F, 5.8F);
		pair(body, CAMO, 10.0F, 4.95F, -2.7F, 7.0F, 0.5F, 4.8F);
		pair(body, CAMO, 17.0F, 5.0F, -2.2F, 2.7F, 0.45F, 3.2F);
		pair(body, DARK, 2.4F, 4.95F, -3.4F, 7.4F, 0.35F, 0.25F);
		pair(body, DARK, 10.2F, 5.0F, -2.9F, 6.6F, 0.3F, 0.25F);
		// engine nacelles with air scoops underneath, hung below the wing
		CubeListBuilder nacelles = CubeListBuilder.create();
		for (float x : ENGINE_X) {
			box(nacelles, CAMO, x - 0.65F, 3.55F, -2.4F, 1.3F, 1.35F, 6.05F);
			box(nacelles, DARK, x - 0.4F, 3.35F, 0.8F, 0.8F, 0.25F, 1.6F);
			box(nacelles, DARK, x - 0.5F, 3.7F, -2.55F, 1.0F, 0.9F, 0.2F);
		}
		root.addOrReplaceChild("nacelles", nacelles, PartPose.ZERO);

		// tail: fin with rudder, tailplanes
		box(body, CAMO, -0.2F, 5.1F, -17.2F, 0.4F, 3.2F, 4.4F);
		box(body, CAMO, -0.2F, 8.3F, -16.8F, 0.4F, 1.7F, 2.8F);
		box(body, DARK, -0.25F, 5.3F, -17.35F, 0.5F, 4.5F, 0.2F);
		box(body, LIGHT, -0.22F, 6.4F, -16.5F, 0.44F, 0.4F, 3.4F);
		pair(body, CAMO, 0.2F, 5.2F, -17.0F, 5.8F, 0.3F, 2.9F);
		pair(body, DARK, 0.4F, 5.25F, -17.15F, 5.4F, 0.25F, 0.2F);
		root.addOrReplaceChild("body", body, PartPose.ZERO);

		// propellers: hub and four blades, turning around their own axis
		for (int i = 0; i < ENGINE_X.length; i++) {
			root.addOrReplaceChild("prop" + i, CubeListBuilder.create()
				.texOffs(0, DARK).addBox(-0.8F, -15.0F, -0.4F, 1.6F, 30.0F, 0.8F)
				.texOffs(0, DARK).addBox(-15.0F, -0.8F, -0.4F, 30.0F, 1.6F, 0.8F)
				.texOffs(0, LIGHT).addBox(-0.8F, -15.0F, -0.45F, 1.6F, 3.0F, 0.9F)
				.texOffs(0, LIGHT).addBox(-0.8F, 12.0F, -0.45F, 1.6F, 3.0F, 0.9F)
				.texOffs(0, DARK).addBox(-2.0F, -2.0F, -3.4F, 4.0F, 4.0F, 3.6F),
				PartPose.offset(ENGINE_X[i] * S, 24.0F - PROP_Y * S, -PROP_Z * S));
		}

		// the rear ramp: hinged on the floor, a door standing up when shut and a ramp running down to the ground when open
		root.addOrReplaceChild("ramp", CubeListBuilder.create()
			.texOffs(0, CAMO).addBox(-1.7F * S, -RAMP_LENGTH * S, -1.0F, 3.4F * S, RAMP_LENGTH * S, 2.0F)
			.texOffs(0, DARK).addBox(-1.5F * S, -RAMP_LENGTH * S + 2.0F, -1.6F, 3.0F * S, RAMP_LENGTH * S - 4.0F, 0.6F),
			PartPose.offset(0.0F, 24.0F - HINGE_Y * S, -HINGE_Z * S));

		// landing gear: fairings on the fuselage with twin wheels, and the nose wheel
		CubeListBuilder legs = CubeListBuilder.create();
		pair(legs, CAMO, 2.2F, 0.9F, -4.6F, 0.8F, 2.3F, 5.2F);
		pair(legs, DARK, 2.3F, 0.0F, -4.1F, 0.7F, 1.0F, 1.5F);
		pair(legs, DARK, 2.3F, 0.0F, -2.3F, 0.7F, 1.0F, 1.5F);
		box(legs, DARK, -0.1F, 0.9F, 9.0F, 0.2F, 1.0F, 0.2F);
		box(legs, DARK, -0.45F, 0.0F, 8.7F, 0.9F, 0.95F, 0.8F);
		root.addOrReplaceChild("gear", legs, PartPose.ZERO);
		return LayerDefinition.create(mesh, 512, 512);
	}

	@Override
	public void setupAnim(JetRenderState state) {
		super.setupAnim(state);
		this.gear.visible = state.gearDown;
		this.ramp.xRot = Mth.lerp(state.ramp, 0.0F, RAMP_OPEN_ANGLE);
		float spin = state.ageInTicks * (0.12F + state.speed * 0.7F);
		for (int i = 0; i < props.length; i++) {
			props[i].zRot = spin + i * 0.5F;
		}
	}
}
