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
 * High-altitude spy plane: slim fuselage with a long tail boom, huge straight glider wings, a belly camera bay,
 * bicycle landing gear and two wing-tip pogo wheels. Nose towards -Z, wheels touching y = 24.
 * UV regions (tools/gen_textures_v15.py): paint at (0,0), canopy glass at (0,64), dark parts at (0,90),
 * tyres at (0,128), struts at (60,128), tail fin at (130,64).
 */
public class SpyPlaneModel extends EntityModel<JetRenderState> {
	public static final ModelLayerLocation LAYER = new ModelLayerLocation(MilitaryMod.id("spy_plane"), "main");
	private static final int PAINT_U = 0;
	private static final int PAINT_V = 0;
	private final ModelPart gear;

	public SpyPlaneModel(ModelPart root) {
		super(root);
		this.gear = root.getChild("gear");
	}

	public static LayerDefinition createLayer() {
		MeshDefinition mesh = new MeshDefinition();
		PartDefinition root = mesh.getRoot();
		root.addOrReplaceChild("fuselage", CubeListBuilder.create()
			// main fuselage, nose and tail boom
			.texOffs(PAINT_U, PAINT_V).addBox(-4.0F, 7.0F, -34.0F, 8.0F, 8.0F, 48.0F)
			.texOffs(PAINT_U, PAINT_V).addBox(-3.0F, 8.0F, -46.0F, 6.0F, 6.0F, 12.0F)
			.texOffs(PAINT_U, PAINT_V).addBox(-3.0F, 8.0F, 14.0F, 6.0F, 6.0F, 44.0F)
			// dorsal spine
			.texOffs(PAINT_U, PAINT_V).addBox(-2.0F, 5.0F, -14.0F, 4.0F, 2.0F, 40.0F)
			// radome at the tip of the nose, sensor blister on the spine, belly camera bay, engine nozzle
			.texOffs(0, 90).addBox(-2.0F, 9.0F, -54.0F, 4.0F, 4.0F, 8.0F)
			.texOffs(0, 90).addBox(-2.0F, 3.0F, -6.0F, 4.0F, 2.0F, 8.0F)
			.texOffs(0, 90).addBox(-3.0F, 15.0F, -22.0F, 6.0F, 3.0F, 16.0F)
			.texOffs(0, 90).addBox(-2.0F, 9.0F, 58.0F, 4.0F, 4.0F, 4.0F)
			// air intakes
			.texOffs(0, 90).addBox(-7.0F, 8.0F, -14.0F, 3.0F, 6.0F, 14.0F)
			.texOffs(0, 90).addBox(4.0F, 8.0F, -14.0F, 3.0F, 6.0F, 14.0F), PartPose.ZERO);
		root.addOrReplaceChild("canopy", CubeListBuilder.create()
			.texOffs(0, 64).addBox(-3.0F, 3.0F, -34.0F, 6.0F, 4.0F, 16.0F), PartPose.ZERO);
		root.addOrReplaceChild("wings", CubeListBuilder.create()
			// inner wing panels
			.texOffs(PAINT_U, PAINT_V).addBox(-40.0F, 9.0F, -8.0F, 36.0F, 2.0F, 20.0F)
			.texOffs(PAINT_U, PAINT_V).addBox(4.0F, 9.0F, -8.0F, 36.0F, 2.0F, 20.0F)
			// long, narrow outer panels
			.texOffs(PAINT_U, PAINT_V).addBox(-72.0F, 9.0F, -4.0F, 32.0F, 2.0F, 12.0F)
			.texOffs(PAINT_U, PAINT_V).addBox(40.0F, 9.0F, -4.0F, 32.0F, 2.0F, 12.0F)
			// drooped wing tips
			.texOffs(PAINT_U, PAINT_V).addBox(-74.0F, 10.0F, -3.0F, 2.0F, 2.0F, 10.0F)
			.texOffs(PAINT_U, PAINT_V).addBox(72.0F, 10.0F, -3.0F, 2.0F, 2.0F, 10.0F), PartPose.ZERO);
		root.addOrReplaceChild("tail", CubeListBuilder.create()
			.texOffs(PAINT_U, PAINT_V).addBox(-18.0F, 9.0F, 46.0F, 15.0F, 2.0F, 11.0F)
			.texOffs(PAINT_U, PAINT_V).addBox(3.0F, 9.0F, 46.0F, 15.0F, 2.0F, 11.0F)
			.texOffs(130, 64).addBox(-1.0F, -6.0F, 46.0F, 2.0F, 14.0F, 14.0F), PartPose.ZERO);
		root.addOrReplaceChild("gear", CubeListBuilder.create()
			// bicycle gear: one main gear behind the camera bay, one under the tail boom
			.texOffs(60, 128).addBox(-1.0F, 15.0F, -3.0F, 2.0F, 6.0F, 2.0F)
			.texOffs(60, 128).addBox(-1.0F, 14.0F, 22.0F, 2.0F, 6.0F, 2.0F)
			.texOffs(0, 128).addBox(-2.0F, 20.0F, -4.0F, 4.0F, 4.0F, 4.0F)
			.texOffs(0, 128).addBox(-2.0F, 20.0F, 21.0F, 4.0F, 4.0F, 4.0F)
			// pogo outriggers that hold the wings up
			.texOffs(60, 128).addBox(-29.0F, 11.0F, 2.0F, 2.0F, 9.0F, 2.0F)
			.texOffs(60, 128).addBox(27.0F, 11.0F, 2.0F, 2.0F, 9.0F, 2.0F)
			.texOffs(0, 128).addBox(-30.0F, 20.0F, 1.0F, 4.0F, 4.0F, 4.0F)
			.texOffs(0, 128).addBox(26.0F, 20.0F, 1.0F, 4.0F, 4.0F, 4.0F), PartPose.ZERO);
		return LayerDefinition.create(mesh, 256, 256);
	}

	@Override
	public void setupAnim(JetRenderState state) {
		super.setupAnim(state);
		this.gear.visible = state.gearDown;
	}
}
