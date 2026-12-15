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
 * Air superiority fighter in the spirit of the F-22: a long, flat, angular fuselage with chined nose, shoulder intakes,
 * a cropped-diamond wing, all-moving tail planes and two fins canted outwards. Everything sits close to the fuselage,
 * the missiles are carried inside. Rendered at the normal scale (16 model units = 1 block), nose towards -Z.
 *
 * <p>Boxes are written in blocks in the aircraft's own frame (x to the left, y up from the ground, z forward, the same
 * frame the entity uses for the pilot's eye) and converted by {@link #box}. Like the other aircraft the texture has
 * horizontal zones, and a box takes its look from the zone its texture offset points into (tools/gen_raptor.py): grey
 * low-visibility paint, dark metal, glass and light grey.
 */
public class RaptorModel extends EntityModel<JetRenderState> {
	public static final ModelLayerLocation LAYER = new ModelLayerLocation(MilitaryMod.id("raptor"), "main");

	// first texture row of each zone
	private static final int CAMO = 0;
	private static final int DARK = 112;
	private static final int GLASS = 184;
	private static final int LIGHT = 224;

	private final ModelPart gear;

	public RaptorModel(ModelPart root) {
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
		// fuselage: tail section, middle, nose, and the dark radome in front of the radar
		box(body, CAMO, -0.55F, 0.8F, -4.0F, 1.1F, 0.8F, 4.4F);
		box(body, CAMO, -0.45F, 0.85F, 0.4F, 0.9F, 0.72F, 2.3F);
		box(body, CAMO, -0.34F, 0.9F, 2.7F, 0.68F, 0.5F, 1.3F);
		box(body, DARK, -0.18F, 0.95F, 4.0F, 0.36F, 0.36F, 0.8F);
		// the wide, flat lower body that blends into the wings, and the spine on top
		box(body, CAMO, -0.9F, 0.75F, -3.2F, 1.8F, 0.45F, 3.4F);
		box(body, CAMO, -0.4F, 1.5F, -3.5F, 0.8F, 0.18F, 3.2F);
		// the two engines at the back with their flat dark nozzles
		pair(body, CAMO, 0.4F, 0.75F, -4.8F, 0.68F, 0.72F, 1.8F);
		pair(body, DARK, 0.45F, 0.8F, -5.3F, 0.58F, 0.54F, 0.5F);
		// shoulder intakes with dark mouths
		pair(body, CAMO, 0.45F, 0.72F, -0.5F, 0.55F, 0.55F, 1.5F);
		pair(body, DARK, 0.48F, 0.76F, 1.0F, 0.48F, 0.47F, 0.1F);
		// bubble canopy: frame, glass and the fairing behind it
		box(body, CAMO, -0.4F, 1.36F, 1.2F, 0.8F, 0.14F, 2.1F);
		box(body, GLASS, -0.34F, 1.48F, 1.45F, 0.68F, 0.3F, 1.55F);
		box(body, CAMO, -0.36F, 1.48F, 1.0F, 0.72F, 0.26F, 0.45F);
		// cropped-diamond wings: root, middle and tip panels with the dark flaps on the trailing edge
		pair(body, CAMO, 0.5F, 0.85F, -3.4F, 1.6F, 0.14F, 3.5F);
		pair(body, CAMO, 2.1F, 0.85F, -3.0F, 1.1F, 0.12F, 2.6F);
		pair(body, CAMO, 3.2F, 0.85F, -2.55F, 0.7F, 0.1F, 1.5F);
		pair(body, DARK, 0.55F, 0.86F, -3.6F, 1.5F, 0.09F, 0.2F);
		pair(body, DARK, 2.15F, 0.86F, -3.2F, 1.0F, 0.08F, 0.2F);
		// all-moving tail planes
		pair(body, CAMO, 0.55F, 0.95F, -5.2F, 1.5F, 0.1F, 1.5F);
		pair(body, CAMO, 2.05F, 0.95F, -4.7F, 0.6F, 0.09F, 0.9F);
		root.addOrReplaceChild("body", body, PartPose.ZERO);

		// the two fins, canted outwards: boxes in model units around the foot of each fin (x = +-0.85, y = 1.55, z = -4.6 blocks)
		root.addOrReplaceChild("fin_left", CubeListBuilder.create()
			.texOffs(0, CAMO).addBox(-0.8F, -22.0F, -12.0F, 1.6F, 22.0F, 24.0F),
			PartPose.offsetAndRotation(0.85F * 16.0F, 24.0F - 1.55F * 16.0F, 4.6F * 16.0F, 0.0F, 0.0F, 0.42F));
		root.addOrReplaceChild("fin_right", CubeListBuilder.create()
			.texOffs(0, CAMO).addBox(-0.8F, -22.0F, -12.0F, 1.6F, 22.0F, 24.0F),
			PartPose.offsetAndRotation(-0.85F * 16.0F, 24.0F - 1.55F * 16.0F, 4.6F * 16.0F, 0.0F, 0.0F, -0.42F));

		// landing gear: nose wheel and two main wheels
		CubeListBuilder legs = CubeListBuilder.create();
		box(legs, DARK, -0.05F, 0.2F, 2.2F, 0.1F, 0.6F, 0.1F);
		box(legs, DARK, -0.12F, 0.0F, 2.12F, 0.24F, 0.26F, 0.26F);
		pair(legs, DARK, 0.9F, 0.2F, -1.4F, 0.1F, 0.6F, 0.1F);
		pair(legs, DARK, 0.83F, 0.0F, -1.52F, 0.24F, 0.3F, 0.34F);
		root.addOrReplaceChild("gear", legs, PartPose.ZERO);
		return LayerDefinition.create(mesh, 256, 256);
	}

	@Override
	public void setupAnim(JetRenderState state) {
		super.setupAnim(state);
		this.gear.visible = state.gearDown;
	}
}
