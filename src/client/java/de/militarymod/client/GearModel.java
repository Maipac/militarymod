package de.militarymod.client;

import de.militarymod.MilitaryMod;
import java.util.Locale;
import net.minecraft.client.model.HumanoidModel;
import net.minecraft.client.model.geom.ModelLayerLocation;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.model.geom.PartPose;
import net.minecraft.client.model.geom.builders.CubeDeformation;
import net.minecraft.client.model.geom.builders.CubeListBuilder;
import net.minecraft.client.model.geom.builders.LayerDefinition;
import net.minecraft.client.model.geom.builders.MeshDefinition;
import net.minecraft.client.model.geom.builders.PartDefinition;
import net.minecraft.client.renderer.entity.state.HumanoidRenderState;

/**
 * The worn protective gear: a helmet, a plate carrier and night vision goggles as extra boxes on the head and body. The
 * skin is drawn by tools/gen_protective_gear.py. Every {@link Piece} has its own model that holds only its boxes.
 */
public class GearModel extends HumanoidModel<HumanoidRenderState> {
	/** Which piece a model shows. */
	public enum Piece {
		HELMET, HELMET_GOGGLES_UP, HELMET_GOGGLES_DOWN, GOGGLES_UP, GOGGLES_DOWN, VEST;

		final ModelLayerLocation layer = new ModelLayerLocation(MilitaryMod.id("protective_gear"), name().toLowerCase(Locale.ROOT));

		private boolean helmet() {
			return this == HELMET || this == HELMET_GOGGLES_UP || this == HELMET_GOGGLES_DOWN;
		}
	}

	public GearModel(ModelPart root) {
		super(root);
	}

	public static LayerDefinition createLayer(Piece piece) {
		MeshDefinition mesh = HumanoidModel.createMesh(CubeDeformation.NONE, 0.0F);
		PartDefinition root = mesh.getRoot();
		// only the extra boxes are drawn: the limbs and the plain head and body stay empty
		PartDefinition head = root.addOrReplaceChild("head", CubeListBuilder.create(), PartPose.ZERO);
		head.addOrReplaceChild("hat", CubeListBuilder.create(), PartPose.ZERO);
		PartDefinition body = root.addOrReplaceChild("body", CubeListBuilder.create(), PartPose.ZERO);
		root.addOrReplaceChild("right_arm", CubeListBuilder.create(), PartPose.offset(-5.0F, 2.0F, 0.0F));
		root.addOrReplaceChild("left_arm", CubeListBuilder.create(), PartPose.offset(5.0F, 2.0F, 0.0F));
		root.addOrReplaceChild("right_leg", CubeListBuilder.create(), PartPose.offset(-1.9F, 12.0F, 0.0F));
		root.addOrReplaceChild("left_leg", CubeListBuilder.create(), PartPose.offset(1.9F, 12.0F, 0.0F));

		// the face is at z = -4, the eyes are 3 to 4 units above the neck
		if (piece.helmet()) {
			head.addOrReplaceChild("helmet", CubeListBuilder.create()
				.texOffs(0, 0).addBox(-4.0F, -8.4F, -4.0F, 8, 3, 8, new CubeDeformation(0.7F, 0.6F, 0.7F))
				// a smaller cap on top rounds the shell off
				.texOffs(0, 40).addBox(-3.0F, -9.7F, -3.0F, 6, 1, 6, new CubeDeformation(0.2F, 0.0F, 0.2F))
				.texOffs(32, 0).addBox(-4.0F, -5.0F, 3.7F, 8, 3, 1, new CubeDeformation(0.7F, 0.1F, 0.1F))
				.texOffs(32, 4).addBox(-4.8F, -4.9F, -1.0F, 1, 2, 5, new CubeDeformation(0.05F))
				.texOffs(32, 4).mirror().addBox(3.8F, -4.9F, -1.0F, 1, 2, 5, new CubeDeformation(0.05F))
				.mirror(false)
				.texOffs(0, 11).addBox(-4.0F, -5.5F, -5.1F, 8, 1, 1, new CubeDeformation(0.7F, 0.0F, 0.0F))
				.texOffs(48, 4).addBox(-5.0F, -6.6F, -2.5F, 1, 1, 5)
				.texOffs(48, 4).mirror().addBox(4.0F, -6.6F, -2.5F, 1, 1, 5)
				.mirror(false)
				// the mount for the goggles
				.texOffs(42, 11).addBox(-1.0F, -8.3F, -5.5F, 2, 2, 1, new CubeDeformation(0.05F)), PartPose.ZERO);
		}
		if (piece == Piece.GOGGLES_UP || piece == Piece.GOGGLES_DOWN) {
			head.addOrReplaceChild("strap", CubeListBuilder.create()
				.texOffs(0, 16).addBox(-4.0F, -4.6F, -4.0F, 8, 1, 8, new CubeDeformation(0.55F, 0.0F, 0.55F)), PartPose.ZERO);
		}
		if (piece == Piece.HELMET_GOGGLES_DOWN || piece == Piece.GOGGLES_DOWN) {
			// switched on: the tubes sit in front of the eyes
			head.addOrReplaceChild("goggles_down", CubeListBuilder.create()
				.texOffs(18, 11).addBox(-2.9F, -4.7F, -7.6F, 2, 2, 3, new CubeDeformation(0.1F))
				.texOffs(18, 11).addBox(0.9F, -4.7F, -7.6F, 2, 2, 3, new CubeDeformation(0.1F))
				.texOffs(28, 11).addBox(-3.0F, -5.3F, -5.6F, 6, 1, 1)
				.texOffs(42, 11).addBox(-1.0F, -7.0F, -5.6F, 2, 2, 1), PartPose.ZERO);
		}
		if (piece == Piece.HELMET_GOGGLES_UP || piece == Piece.GOGGLES_UP) {
			// switched off: flipped up in front of the forehead, lenses pointing up and forward
			head.addOrReplaceChild("goggles_up", CubeListBuilder.create()
				.texOffs(18, 11).addBox(-2.9F, -1.0F, -4.0F, 2, 2, 3, new CubeDeformation(0.1F))
				.texOffs(18, 11).addBox(0.9F, -1.0F, -4.0F, 2, 2, 3, new CubeDeformation(0.1F))
				.texOffs(28, 11).addBox(-3.0F, -0.5F, -1.4F, 6, 1, 1), PartPose.offsetAndRotation(0.0F, -8.4F, -4.6F, -0.75F, 0.0F, 0.0F));
		}
		if (piece == Piece.VEST) {
			body.addOrReplaceChild("vest", CubeListBuilder.create()
				.texOffs(0, 26).addBox(-4.0F, 0.6F, -2.0F, 8, 10, 4, new CubeDeformation(0.6F, 0.4F, 0.6F))
				.texOffs(24, 26).addBox(-3.0F, 1.6F, -3.3F, 6, 6, 1)
				.texOffs(38, 26).addBox(-3.3F, 7.6F, -3.6F, 2, 3, 1)
				.texOffs(38, 26).addBox(-1.0F, 7.6F, -3.6F, 2, 3, 1)
				.texOffs(38, 26).addBox(1.3F, 7.6F, -3.6F, 2, 3, 1)
				.texOffs(24, 33).addBox(-3.0F, 1.4F, 2.3F, 6, 7, 1)
				.texOffs(44, 26).addBox(-3.8F, -0.5F, -3.0F, 2, 1, 6, new CubeDeformation(0.05F))
				.texOffs(44, 26).mirror().addBox(1.8F, -0.5F, -3.0F, 2, 1, 6, new CubeDeformation(0.05F)), PartPose.ZERO);
		}
		return LayerDefinition.create(mesh, 64, 64);
	}
}
