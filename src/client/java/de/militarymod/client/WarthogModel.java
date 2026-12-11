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
 * Close air support aircraft in the spirit of the A-10: a stout fuselage with the two engines up on the rear flanks,
 * big straight wings with down-turned tips, a twin tail, a bubble canopy and the huge rotary cannon in the nose. The
 * stores hang under the wings and show only while they are loaded. Rendered at the normal scale (16 model units = 1
 * block), nose towards -Z.
 *
 * <p>Boxes are written in blocks in the aircraft's own frame (x to the left, y up from the ground, z forward, the same
 * frame the entity uses for the pilot's eye and the muzzle) and converted by {@link #box}. Like the helicopter the
 * texture has horizontal zones, and a box takes its look from the zone its texture offset points into
 * (tools/gen_warthog.py): camouflage, dark metal, glass and light grey.
 */
public class WarthogModel extends EntityModel<JetRenderState> {
	public static final ModelLayerLocation LAYER = new ModelLayerLocation(MilitaryMod.id("warthog"), "main");

	// first texture row of each zone
	private static final int CAMO = 0;
	private static final int DARK = 112;
	private static final int GLASS = 184;
	private static final int LIGHT = 224;

	private final ModelPart gear;
	private final ModelPart barrels;
	private final ModelPart[] rocketPods = new ModelPart[2];
	private final ModelPart[] bombRacks = new ModelPart[4];
	private final ModelPart[] mavericks = new ModelPart[2];

	public WarthogModel(ModelPart root) {
		super(root);
		this.gear = root.getChild("gear");
		this.barrels = root.getChild("barrels");
		for (int i = 0; i < rocketPods.length; i++) {
			rocketPods[i] = root.getChild("rockets_" + i);
		}
		for (int i = 0; i < bombRacks.length; i++) {
			bombRacks[i] = root.getChild("bombs_" + i);
		}
		for (int i = 0; i < mavericks.length; i++) {
			mavericks[i] = root.getChild("mavericks_" + i);
		}
	}

	/** A box in blocks: (x, y, z) is the corner with the lowest x, y and z, (w, h, d) the size to the left, up and forwards. */
	private static CubeListBuilder box(CubeListBuilder b, int zone, float x, float y, float z, float w, float h, float d) {
		return b.texOffs(0, zone).addBox(x * 16.0F, 24.0F - (y + h) * 16.0F, -(z + d) * 16.0F, w * 16.0F, h * 16.0F, d * 16.0F);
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
		// fuselage, nose and the housing of the cannon
		box(body, CAMO, -0.5F, 0.85F, -3.5F, 1.0F, 1.0F, 6.0F);
		box(body, CAMO, -0.45F, 0.85F, 2.5F, 0.9F, 0.85F, 2.1F);
		box(body, DARK, -0.3F, 0.95F, 4.6F, 0.6F, 0.6F, 0.5F);
		// bubble canopy: base plate, glass, rear frame and windshield post
		box(body, CAMO, -0.5F, 1.85F, 0.9F, 1.0F, 0.1F, 2.5F);
		box(body, GLASS, -0.4F, 1.95F, 1.3F, 0.8F, 0.5F, 1.9F);
		box(body, CAMO, -0.35F, 1.95F, 0.9F, 0.7F, 0.45F, 0.4F);
		box(body, DARK, -0.4F, 1.95F, 3.2F, 0.8F, 0.3F, 0.2F);
		// spine and tail cone
		box(body, CAMO, -0.3F, 1.85F, -3.4F, 0.6F, 0.2F, 4.3F);
		box(body, CAMO, -0.35F, 1.0F, -5.2F, 0.7F, 0.75F, 1.75F);
		box(body, CAMO, -0.25F, 1.1F, -6.0F, 0.5F, 0.55F, 0.85F);
		// the two engines on the rear flanks, with dark intakes and exhausts
		pair(body, CAMO, 0.45F, 1.5F, -4.2F, 0.95F, 0.9F, 3.5F);
		pair(body, DARK, 0.5F, 1.55F, -0.7F, 0.85F, 0.8F, 0.15F);
		pair(body, DARK, 0.55F, 1.6F, -4.45F, 0.75F, 0.7F, 0.25F);
		// straight wings: inner and outer panels, down-turned tips, flaps and ailerons on the trailing edge
		pair(body, CAMO, 0.5F, 1.0F, -1.4F, 2.5F, 0.22F, 3.0F);
		pair(body, CAMO, 3.0F, 1.0F, -1.0F, 2.7F, 0.2F, 2.2F);
		pair(body, CAMO, 5.7F, 0.8F, -0.8F, 0.3F, 0.4F, 1.8F);
		pair(body, DARK, 0.6F, 1.02F, -1.6F, 2.3F, 0.18F, 0.2F);
		pair(body, DARK, 3.0F, 1.02F, -1.2F, 2.6F, 0.16F, 0.2F);
		// main landing gear pods under the wings
		pair(body, CAMO, 1.5F, 0.75F, -0.6F, 0.6F, 0.45F, 1.6F);
		// tail plane with the two fins at its ends
		box(body, CAMO, -2.4F, 1.5F, -5.4F, 4.8F, 0.14F, 1.5F);
		pair(body, CAMO, 2.15F, 1.5F, -5.4F, 0.18F, 1.75F, 1.4F);
		root.addOrReplaceChild("body", body, PartPose.ZERO);

		// the rotating cluster of cannon barrels, turning around the nose (z = 5.1 blocks, y = 1.25 blocks)
		root.addOrReplaceChild("barrels", CubeListBuilder.create()
			.texOffs(0, DARK).addBox(-1.5F, -1.5F, -14.0F, 3.0F, 3.0F, 14.0F)
			.texOffs(0, DARK).addBox(-1.0F, -4.5F, -14.0F, 2.0F, 2.0F, 14.0F)
			.texOffs(0, DARK).addBox(-1.0F, 2.5F, -14.0F, 2.0F, 2.0F, 14.0F)
			.texOffs(0, DARK).addBox(2.5F, -1.0F, -14.0F, 2.0F, 2.0F, 14.0F)
			.texOffs(0, DARK).addBox(-4.5F, -1.0F, -14.0F, 2.0F, 2.0F, 14.0F),
			PartPose.offset(0.0F, 24.0F - 1.25F * 16.0F, -5.1F * 16.0F));

		// landing gear: nose wheel and two main wheels
		CubeListBuilder legs = CubeListBuilder.create();
		box(legs, DARK, -0.05F, 0.22F, 2.4F, 0.1F, 0.65F, 0.1F);
		box(legs, DARK, -0.14F, 0.0F, 2.31F, 0.28F, 0.28F, 0.28F);
		pair(legs, DARK, 1.74F, 0.2F, 0.15F, 0.12F, 0.6F, 0.12F);
		pair(legs, DARK, 1.6F, 0.0F, 0.0F, 0.4F, 0.4F, 0.42F);
		root.addOrReplaceChild("gear", legs, PartPose.ZERO);

		// rocket pods under the wings: the inner pair first, the outer pair with more than seven rockets
		float[] podX = {3.3F, 5.1F};
		for (int i = 0; i < podX.length; i++) {
			CubeListBuilder pods = CubeListBuilder.create();
			pair(pods, DARK, podX[i], 0.58F, -0.4F, 0.4F, 0.38F, 1.3F);
			pair(pods, LIGHT, podX[i] + 0.09F, 0.64F, 0.9F, 0.22F, 0.26F, 0.25F);
			root.addOrReplaceChild("rockets_" + i, pods, PartPose.ZERO);
		}
		// bombs: two racks per wing, one bomb in front and one behind on each, every group stands for two bombs
		float[] bombX = {2.4F, 2.4F, 4.1F, 4.1F};
		float[] bombZ = {0.0F, -1.15F, 0.0F, -1.15F};
		for (int i = 0; i < bombX.length; i++) {
			CubeListBuilder bomb = CubeListBuilder.create();
			pair(bomb, CAMO, bombX[i], 0.66F, bombZ[i], 0.26F, 0.28F, 1.05F);
			pair(bomb, LIGHT, bombX[i] + 0.04F, 0.7F, bombZ[i] - 0.2F, 0.18F, 0.2F, 0.2F);
			root.addOrReplaceChild("bombs_" + i, bomb, PartPose.ZERO);
		}
		// Maverick missiles: one pair near the fuselage, one pair out on the wing
		float[] mavX = {0.9F, 4.7F};
		for (int i = 0; i < mavX.length; i++) {
			CubeListBuilder missile = CubeListBuilder.create();
			pair(missile, LIGHT, mavX[i], 0.6F, -0.5F, 0.2F, 0.22F, 1.4F);
			pair(missile, DARK, mavX[i] + 0.03F, 0.64F, 0.9F, 0.14F, 0.14F, 0.25F);
			root.addOrReplaceChild("mavericks_" + i, missile, PartPose.ZERO);
		}
		return LayerDefinition.create(mesh, 256, 256);
	}

	@Override
	public void setupAnim(JetRenderState state) {
		super.setupAnim(state);
		this.gear.visible = state.gearDown;
		this.barrels.zRot = state.gunAngle * (float) (Math.PI / 180.0);
		rocketPods[0].visible = state.rockets > 0;
		rocketPods[1].visible = state.rockets > 7;
		for (int i = 0; i < bombRacks.length; i++) {
			bombRacks[i].visible = state.bombs > i * 2;
		}
		mavericks[0].visible = state.missiles > 0;
		mavericks[1].visible = state.missiles > 2;
	}
}
