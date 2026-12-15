package de.militarymod.client;

import de.militarymod.MilitaryMod;
import net.minecraft.client.model.Model;
import net.minecraft.client.model.geom.ModelLayerLocation;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.model.geom.PartPose;
import net.minecraft.client.model.geom.builders.CubeListBuilder;
import net.minecraft.client.model.geom.builders.LayerDefinition;
import net.minecraft.client.model.geom.builders.MeshDefinition;
import net.minecraft.client.model.geom.builders.PartDefinition;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.util.Unit;

/**
 * The turning part of the long-range radar: a turntable with a post and a big stepped-bowl dish with its feed horn on top of
 * the tower (rendered unflipped, +Y up, the dish opens towards -Z). Pivot of the model: the middle of the tower's top.
 * The cube list is mirrored in tools/gen_long_radar.py (DISH, FEED_ROD, HORN, MOUNT), which paints the 128x208 texture and builds the
 * inventory model: keep the three in step. Every cube of a texture band starts at the band's corner.
 */
public class LongRadarModel extends Model<Unit> {
	public static final ModelLayerLocation LAYER = new ModelLayerLocation(MilitaryMod.id("long_radar"), "main");
	/** Height of the dish pivot over the top of the tower, in pixels. */
	static final float PIVOT_Y = 26.0F;
	/** The dish looks a little upwards (radians). */
	static final float TILT = 22.5F * (float) Math.PI / 180.0F;

	/** Rows of the 128x208 texture, each 40 high: light dish panels, dark steel, orange horn, mid grey inner dish, red/white rim. */
	private static final int BAND_DISH = 0;
	private static final int BAND_MOUNT = 40;
	private static final int BAND_HORN = 80;
	private static final int BAND_INNER = 128;
	private static final int BAND_RIM = 168;

	public LongRadarModel(ModelPart root) {
		super(root, RenderTypes::entityCutout);
	}

	public static LayerDefinition createLayer() {
		MeshDefinition mesh = new MeshDefinition();
		PartDefinition root = mesh.getRoot();
		root.addOrReplaceChild("mount", CubeListBuilder.create()
			.texOffs(0, BAND_MOUNT).addBox(-5.0F, 0.0F, -5.0F, 10.0F, 2.0F, 10.0F)
			.texOffs(0, BAND_MOUNT).addBox(-2.0F, 2.0F, -2.0F, 4.0F, 24.0F, 4.0F), PartPose.ZERO);
		CubeListBuilder dish = CubeListBuilder.create()
			// apex plate
			.texOffs(0, BAND_INNER).addBox(-4.0F, -4.0F, -4.0F, 8.0F, 8.0F, 2.0F);
		// five rings of the bowl, each 8 larger and 2 further to the front than the one before
		int[][] rings = {{16, 8}, {24, 16}, {32, 24}, {40, 32}, {48, 40}};
		for (int k = 1; k <= rings.length; k++) {
			int outer = rings[k - 1][0];
			int inner = rings[k - 1][1];
			float o = outer / 2.0F;
			float i = inner / 2.0F;
			float t = o - i;
			float z = -4.0F - 2.0F * k;
			int band = k == 1 ? BAND_INNER : k == rings.length ? BAND_RIM : BAND_DISH;
			dish.texOffs(0, band).addBox(-o, i, z, outer, t, 2.0F)
				.texOffs(0, band).addBox(-o, -o, z, outer, t, 2.0F)
				.texOffs(0, band).addBox(-o, -i, z, t, inner, 2.0F)
				.texOffs(0, band).addBox(i, -i, z, t, inner, 2.0F);
		}
		// feed horn on its rod, the rod held by two struts across the rim plane
		dish.texOffs(0, BAND_MOUNT).addBox(-0.5F, -0.5F, -26.0F, 1.0F, 1.0F, 24.0F)
			.texOffs(0, BAND_MOUNT).addBox(-24.0F, -0.5F, -15.0F, 48.0F, 1.0F, 1.0F)
			.texOffs(0, BAND_MOUNT).addBox(-0.5F, -24.0F, -15.0F, 1.0F, 48.0F, 1.0F)
			.texOffs(0, BAND_HORN).addBox(-2.5F, -2.5F, -29.0F, 5.0F, 5.0F, 3.0F);
		root.addOrReplaceChild("dish", dish, PartPose.offsetAndRotation(0.0F, PIVOT_Y, 0.0F, TILT, 0.0F, 0.0F));
		return LayerDefinition.create(mesh, 128, 208);
	}
}
