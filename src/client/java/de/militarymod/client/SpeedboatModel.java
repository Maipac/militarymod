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
import net.minecraft.client.renderer.entity.state.BoatRenderState;

/**
 * The speedboat: long axis along X with the bow at +X, drawn in the way the boat renderer expects (the vanilla boat
 * model has the same frame: the hull bottom is at y = 6 px, up is -Y). Texture 256 x 160 (tools/gen_speedboat.py)
 * with five colour zones of 32 px: white (0), orange (32), dark grey (64), glass (96) and navy (128).
 */
public class SpeedboatModel extends EntityModel<BoatRenderState> {
	public static final ModelLayerLocation LAYER = new ModelLayerLocation(MilitaryMod.id("speedboat"), "main");

	private static final int WHITE = 0;
	private static final int ORANGE = 32;
	private static final int DARK = 64;
	private static final int GLASS = 96;
	private static final int NAVY = 128;

	public SpeedboatModel(ModelPart root) {
		super(root);
	}

	public static LayerDefinition createLayer() {
		MeshDefinition mesh = new MeshDefinition();
		PartDefinition root = mesh.getRoot();
		root.addOrReplaceChild("hull", CubeListBuilder.create()
			// the keel and the topsides, a bow that narrows in steps
			.texOffs(0, NAVY).addBox(-22.0F, 2.0F, -9.0F, 42.0F, 4.0F, 18.0F)
			.texOffs(0, NAVY).addBox(20.0F, 2.0F, -7.0F, 4.0F, 4.0F, 14.0F)
			.texOffs(0, WHITE).addBox(-22.0F, -3.0F, -10.0F, 42.0F, 5.0F, 20.0F)
			.texOffs(0, WHITE).addBox(20.0F, -3.0F, -8.0F, 5.0F, 5.0F, 16.0F)
			.texOffs(0, WHITE).addBox(25.0F, -2.0F, -5.0F, 4.0F, 4.0F, 10.0F)
			// the stripe along both sides (a little proud of the hull)
			.texOffs(0, ORANGE).addBox(-21.0F, -1.0F, -10.25F, 40.0F, 2.0F, 20.5F)
			// gunwale and transom around the cockpit
			.texOffs(0, WHITE).addBox(-22.0F, -6.0F, -10.0F, 32.0F, 3.0F, 2.0F)
			.texOffs(0, WHITE).addBox(-22.0F, -6.0F, 8.0F, 32.0F, 3.0F, 2.0F)
			.texOffs(0, WHITE).addBox(-22.0F, -6.0F, -8.0F, 2.0F, 3.0F, 16.0F)
			// foredeck
			.texOffs(0, WHITE).addBox(10.0F, -6.0F, -8.0F, 10.0F, 3.0F, 16.0F)
			.texOffs(0, WHITE).addBox(20.0F, -5.0F, -8.0F, 5.0F, 2.0F, 16.0F), PartPose.ZERO);
		root.addOrReplaceChild("cockpit", CubeListBuilder.create()
			// the two seats with backrests: driver in front, passenger behind
			.texOffs(0, DARK).addBox(1.0F, -6.0F, -6.0F, 6.0F, 3.0F, 12.0F)
			.texOffs(0, DARK).addBox(-2.0F, -10.0F, -6.0F, 2.0F, 5.0F, 12.0F)
			.texOffs(0, DARK).addBox(-13.0F, -6.0F, -7.0F, 7.0F, 3.0F, 14.0F)
			.texOffs(0, DARK).addBox(-16.0F, -11.0F, -7.0F, 2.0F, 6.0F, 14.0F)
			// the console with the wheel and the stripe on the foredeck
			.texOffs(0, DARK).addBox(9.0F, -9.0F, -4.0F, 3.0F, 3.0F, 8.0F)
			.texOffs(0, ORANGE).addBox(9.5F, -11.0F, -1.0F, 1.0F, 2.0F, 2.0F)
			.texOffs(0, ORANGE).addBox(12.0F, -6.5F, -2.0F, 8.0F, 0.5F, 4.0F), PartPose.ZERO);
		// the windscreen leans back a little
		root.addOrReplaceChild("windscreen", CubeListBuilder.create()
			.texOffs(0, GLASS).addBox(-0.5F, -8.0F, -8.0F, 1.0F, 8.0F, 16.0F)
			.texOffs(0, DARK).addBox(-1.0F, -9.0F, -8.5F, 2.0F, 1.0F, 17.0F)
			.texOffs(0, DARK).addBox(-1.0F, -8.0F, -8.5F, 2.0F, 8.0F, 0.5F)
			.texOffs(0, DARK).addBox(-1.0F, -8.0F, 8.0F, 2.0F, 8.0F, 0.5F), PartPose.offsetAndRotation(14.0F, -6.0F, 0.0F, 0.0F, 0.0F, 0.35F));
		// the outboard engine on the transom
		root.addOrReplaceChild("engine", CubeListBuilder.create()
			.texOffs(0, DARK).addBox(-28.0F, -3.0F, -3.0F, 6.0F, 9.0F, 6.0F)
			.texOffs(0, ORANGE).addBox(-28.0F, -6.0F, -3.0F, 6.0F, 3.0F, 6.0F)
			.texOffs(0, DARK).addBox(-27.0F, 6.0F, -1.0F, 4.0F, 5.0F, 2.0F)
			.texOffs(0, ORANGE).addBox(-28.0F, 10.0F, -3.0F, 1.0F, 4.0F, 6.0F), PartPose.ZERO);
		return LayerDefinition.create(mesh, 256, 160);
	}
}
