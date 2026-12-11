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
import net.minecraft.util.Mth;

/**
 * Turntable of the C-RAM: radome behind the gun, the gun raised between two cheeks with a six-barrel cluster that spins
 * while it fires. Pivot at the turntable centre, +Y up, barrels along +Z (rendered unflipped).
 * The cube list is mirrored in tools/gen_cram.py, which paints the 64x64 texture: keep the two in step.
 */
public class CramModel extends Model<CramRenderer.State> {
	public static final ModelLayerLocation LAYER = new ModelLayerLocation(MilitaryMod.id("cram"), "main");
	/** The six outer barrels sit on a circle of this radius (pixels) around the axis. */
	private static final float BARREL_RADIUS = 2.2F;
	private final ModelPart gun;
	private final ModelPart barrels;

	public CramModel(ModelPart root) {
		super(root, RenderTypes::entityCutout);
		this.gun = root.getChild("gun");
		this.barrels = gun.getChild("barrels");
	}

	public static LayerDefinition createLayer() {
		MeshDefinition mesh = new MeshDefinition();
		PartDefinition root = mesh.getRoot();
		root.addOrReplaceChild("mount", CubeListBuilder.create()
			// turntable plate
			.texOffs(0, 0).addBox(-6.0F, 0.0F, -6.0F, 12.0F, 2.0F, 12.0F)
			// cheeks holding the gun's trunnions
			.texOffs(0, 14).addBox(-7.0F, 2.0F, -3.0F, 2.0F, 9.0F, 8.0F)
			.texOffs(0, 14).addBox(5.0F, 2.0F, -3.0F, 2.0F, 9.0F, 8.0F)
			// radome behind the gun, with its cap
			.texOffs(22, 14).addBox(-3.0F, 2.0F, -9.0F, 6.0F, 7.0F, 6.0F)
			.texOffs(46, 14).addBox(-2.0F, 9.0F, -8.0F, 4.0F, 2.0F, 4.0F), PartPose.ZERO);
		PartDefinition gun = root.addOrReplaceChild("gun", CubeListBuilder.create()
			// housing with the feed drum below it
			.texOffs(0, 31).addBox(-4.0F, -3.5F, -5.0F, 8.0F, 7.0F, 10.0F)
			.texOffs(36, 31).addBox(-3.0F, -6.5F, -4.0F, 6.0F, 3.0F, 8.0F)
			// hub in front of the housing and the muzzle ring
			.texOffs(0, 48).addBox(-3.0F, -3.0F, 5.0F, 6.0F, 6.0F, 2.0F)
			.texOffs(42, 48).addBox(-3.5F, -3.5F, 16.0F, 7.0F, 7.0F, 2.0F), PartPose.offset(0.0F, 8.0F, 0.0F));
		CubeListBuilder cluster = CubeListBuilder.create().texOffs(16, 48).addBox(-1.0F, -1.0F, 7.0F, 2.0F, 2.0F, 11.0F);
		for (int i = 0; i < 6; i++) {
			float a = i * Mth.PI / 3.0F;
			cluster.texOffs(16, 48).addBox(Mth.cos(a) * BARREL_RADIUS - 1.0F, Mth.sin(a) * BARREL_RADIUS - 1.0F, 7.0F, 2.0F, 2.0F, 11.0F);
		}
		gun.addOrReplaceChild("barrels", cluster, PartPose.ZERO);
		return LayerDefinition.create(mesh, 64, 64);
	}

	@Override
	public void setupAnim(CramRenderer.State state) {
		super.setupAnim(state);
		gun.xRot = -state.pitch * Mth.DEG_TO_RAD;
		barrels.zRot = state.spin * Mth.DEG_TO_RAD;
	}
}
