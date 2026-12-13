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
 * Stealth bomber in the spirit of the B-2: a flying wing without fuselage or tail, 20 blocks across. The planform is built
 * from ten slabs per side (one block wide each, the leading edge swept back, the trailing edge in the typical zigzag), the
 * centre is thick and the wings run out thin. Two dark inlets sit on top, behind the two small cockpit windows. Rendered
 * at the normal scale (16 model units = 1 block), nose towards -Z.
 *
 * <p>Boxes are written in blocks in the aircraft's own frame (x to the left, y up from the ground, z forward, the same
 * frame the entity uses for the pilot's eye) and converted by {@link #box}. The texture (512 x 512) has horizontal zones,
 * and a box takes its look from the zone its texture offset points into (tools/gen_stealth.py): coated dark grey, black
 * metal, glass and light grey.
 */
public class StealthBomberModel extends EntityModel<JetRenderState> {
	public static final ModelLayerLocation LAYER = new ModelLayerLocation(MilitaryMod.id("stealth_bomber"), "main");

	// first texture row of each zone
	private static final int CAMO = 0;
	private static final int DARK = 256;
	private static final int GLASS = 384;
	private static final int LIGHT = 448;

	private final ModelPart gear;

	public StealthBomberModel(ModelPart root) {
		super(root);
		this.gear = root.getChild("gear");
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
		// the flying wing: slab after slab from the centre outwards (x, y, z, width, height, depth)
		pair(body, CAMO, 0.00F, 0.95F, -5.70F, 1.0F, 1.05F, 10.74F);
		pair(body, CAMO, 1.00F, 0.95F, -5.40F, 1.0F, 0.96F, 9.72F);
		pair(body, CAMO, 2.00F, 0.95F, -5.00F, 1.0F, 0.82F, 8.60F);
		pair(body, CAMO, 3.00F, 0.95F, -4.40F, 1.0F, 0.64F, 7.28F);
		pair(body, CAMO, 4.00F, 0.95F, -4.70F, 1.0F, 0.50F, 6.86F);
		pair(body, CAMO, 5.00F, 0.95F, -4.40F, 1.0F, 0.40F, 5.84F);
		pair(body, CAMO, 6.00F, 0.95F, -4.00F, 1.0F, 0.32F, 4.72F);
		pair(body, CAMO, 7.00F, 0.95F, -3.50F, 1.0F, 0.26F, 3.50F);
		pair(body, CAMO, 8.00F, 0.95F, -3.00F, 1.0F, 0.21F, 2.28F);
		pair(body, CAMO, 9.00F, 0.95F, -2.50F, 1.0F, 0.17F, 1.06F);

		// cockpit hump with the two small dark windows on top
		box(body, CAMO, -0.7F, 2.0F, 2.2F, 1.4F, 0.22F, 1.8F);
		pair(body, GLASS, 0.15F, 2.2F, 3.0F, 0.45F, 0.08F, 0.8F);
		// the two engine inlets on top, in front of the exhaust slots at the trailing edge
		pair(body, DARK, 1.0F, 1.8F, 3.2F, 1.3F, 0.2F, 0.4F);
		pair(body, DARK, 0.6F, 1.98F, -4.4F, 1.5F, 0.06F, 0.5F);
		// bomb bay doors under the belly, nose gear door
		box(body, DARK, -0.9F, 0.92F, -1.0F, 1.8F, 0.04F, 3.6F);
		box(body, DARK, -0.35F, 0.92F, 3.0F, 0.7F, 0.04F, 0.9F);
		// wingtip lights
		pair(body, LIGHT, 9.8F, 1.05F, -1.3F, 0.15F, 0.1F, 0.25F);
		root.addOrReplaceChild("body", body, PartPose.ZERO);

		// landing gear: nose wheel and two main wheels
		CubeListBuilder legs = CubeListBuilder.create();
		box(legs, DARK, -0.06F, 0.28F, 3.3F, 0.12F, 0.68F, 0.12F);
		box(legs, DARK, -0.14F, 0.0F, 3.22F, 0.28F, 0.3F, 0.28F);
		pair(legs, DARK, 1.5F, 0.28F, -1.3F, 0.14F, 0.68F, 0.14F);
		pair(legs, DARK, 1.38F, 0.0F, -1.42F, 0.38F, 0.34F, 0.42F);
		root.addOrReplaceChild("gear", legs, PartPose.ZERO);
		return LayerDefinition.create(mesh, 512, 512);
	}

	@Override
	public void setupAnim(JetRenderState state) {
		super.setupAnim(state);
		this.gear.visible = state.gearDown;
	}
}
