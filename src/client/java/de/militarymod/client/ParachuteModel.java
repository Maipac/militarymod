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
 * Round parachute: a stepped dome made of two square stacks (one turned by 45 degrees, so the outline is an octagon), eight lines
 * that meet at the harness, and a crate for cargo. The renderer draws it at twice the size, one model unit is 1/8 block. The
 * model's origin is at the jumper's feet. Texture 256 x 128: stripes of cloth in the upper zone (y 0-59), dark lines and a
 * wooden crate below (see tools/gen_transport.py).
 */
public class ParachuteModel extends EntityModel<ParachuteRenderState> {
	public static final ModelLayerLocation LAYER = new ModelLayerLocation(MilitaryMod.id("parachute"), "main");
	private static final float S = 8.0F;
	private static final int CLOTH = 0;
	private static final int LINE = 64;
	private static final int WOOD = 96;
	/** The canopy is built around this height (blocks above the feet), and the lines meet at the harness. */
	private static final float CANOPY_Y = 5.0F;
	private static final float HARNESS_Y = 1.7F;
	private static final int LINES = 8;

	private final ModelPart[] canopy = new ModelPart[2];
	private final ModelPart crate;

	public ParachuteModel(ModelPart root) {
		super(root);
		this.canopy[0] = root.getChild("canopy0");
		this.canopy[1] = root.getChild("canopy1");
		this.crate = root.getChild("crate");
	}

	/** One tier of the dome, centred on x/z = 0, between the heights y0 and y1 (blocks above the feet) and {@code size} blocks wide. */
	private static CubeListBuilder tier(CubeListBuilder b, float y0, float y1, float size) {
		return b.texOffs(0, CLOTH).addBox(-size * S / 2.0F, (CANOPY_Y - y1) * S, -size * S / 2.0F, size * S, (y1 - y0) * S, size * S);
	}

	private static CubeListBuilder dome() {
		CubeListBuilder b = CubeListBuilder.create();
		tier(b, 4.3F, 4.7F, 6.0F);
		tier(b, 4.7F, 5.1F, 5.1F);
		tier(b, 5.1F, 5.4F, 3.4F);
		tier(b, 5.4F, 5.6F, 1.3F);
		return b;
	}

	public static LayerDefinition createLayer() {
		MeshDefinition mesh = new MeshDefinition();
		PartDefinition root = mesh.getRoot();
		float pivot = 24.0F - CANOPY_Y * S;
		root.addOrReplaceChild("canopy0", dome(), PartPose.offset(0.0F, pivot, 0.0F));
		root.addOrReplaceChild("canopy1", dome(), PartPose.offsetAndRotation(0.0F, pivot, 0.0F, 0.0F, Mth.PI / 4.0F, 0.0F));
		// the lines run from the harness up to the rim of the canopy (a radius of about 2.8 blocks at 4.4 blocks height)
		float run = 2.8F;
		float rise = 4.4F - HARNESS_Y;
		float length = (float) Math.sqrt(run * run + rise * rise);
		float lean = (float) Math.atan2(run, rise);
		for (int i = 0; i < LINES; i++) {
			PartDefinition line = root.addOrReplaceChild("line" + i, CubeListBuilder.create(),
				PartPose.offsetAndRotation(0.0F, 24.0F - HARNESS_Y * S, 0.0F, 0.0F, i * Mth.TWO_PI / LINES, 0.0F));
			line.addOrReplaceChild("rope", CubeListBuilder.create().texOffs(0, LINE).addBox(-0.15F, -length * S, -0.15F, 0.3F, length * S, 0.3F),
				PartPose.rotation(0.0F, 0.0F, lean));
		}
		// the cargo crate: a box with its lid and two straps
		root.addOrReplaceChild("crate", CubeListBuilder.create()
			.texOffs(0, WOOD).addBox(-0.6F * S, 24.0F - 1.1F * S, -0.6F * S, 1.2F * S, 1.1F * S, 1.2F * S)
			.texOffs(0, LINE).addBox(-0.65F * S, 24.0F - 1.1F * S, -0.1F * S, 1.3F * S, 1.1F * S, 0.2F * S)
			.texOffs(0, LINE).addBox(-0.1F * S, 24.0F - 1.1F * S, -0.65F * S, 0.2F * S, 1.1F * S, 1.3F * S), PartPose.ZERO);
		return LayerDefinition.create(mesh, 256, 128);
	}

	@Override
	public void setupAnim(ParachuteRenderState state) {
		super.setupAnim(state);
		this.crate.visible = state.crate;
		// the canopy fills with air: it starts small and low and opens within half a second
		float open = Mth.clamp(state.open, 0.0F, 1.0F);
		float wide = Mth.lerp(open, 0.3F, 1.0F);
		float high = Mth.lerp(open, 0.55F, 1.0F);
		for (ModelPart part : canopy) {
			part.xScale = wide;
			part.zScale = wide;
			part.yScale = high;
		}
	}
}
