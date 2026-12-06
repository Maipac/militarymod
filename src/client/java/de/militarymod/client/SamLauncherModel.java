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
 * Turntable of the SAM site with the raised four-tube launcher and the search radar on its mast.
 * Pivot at the turntable centre, +Y up, launcher pointing along +Z (rendered unflipped).
 */
public class SamLauncherModel extends Model<SamSiteRenderer.State> {
	public static final ModelLayerLocation LAYER = new ModelLayerLocation(MilitaryMod.id("sam_site"), "main");
	private final ModelPart launcher;
	private final ModelPart radar;
	private final ModelPart[] tubes = new ModelPart[4];

	public SamLauncherModel(ModelPart root) {
		super(root, RenderTypes::entityCutout);
		this.launcher = root.getChild("launcher");
		this.radar = root.getChild("radar");
		for (int i = 0; i < tubes.length; i++) {
			tubes[i] = launcher.getChild("tube" + i);
		}
	}

	public static LayerDefinition createLayer() {
		MeshDefinition mesh = new MeshDefinition();
		PartDefinition root = mesh.getRoot();
		root.addOrReplaceChild("turntable", CubeListBuilder.create()
			.texOffs(0, 0).addBox(-6.0F, 0.0F, -6.0F, 12.0F, 2.0F, 12.0F)
			// cheeks holding the launcher's trunnions
			.texOffs(0, 14).addBox(-6.5F, 2.0F, -1.5F, 1.5F, 6.0F, 5.0F)
			.texOffs(0, 14).addBox(5.0F, 2.0F, -1.5F, 1.5F, 6.0F, 5.0F)
			// radar mast at the back
			.texOffs(14, 14).addBox(-0.75F, 2.0F, -6.0F, 1.5F, 9.0F, 1.5F), PartPose.ZERO);
		root.addOrReplaceChild("radar", CubeListBuilder.create()
			.texOffs(22, 14).addBox(-4.0F, -2.5F, -0.5F, 8.0F, 5.0F, 1.0F), PartPose.offset(0.0F, 12.0F, -5.25F));
		PartDefinition launcher = root.addOrReplaceChild("launcher", CubeListBuilder.create()
			.texOffs(0, 26).addBox(-4.75F, -1.0F, -7.0F, 9.5F, 1.0F, 14.0F), PartPose.offset(0.0F, 5.5F, 1.0F));
		float[][] at = {{-4.5F, 0.0F}, {0.5F, 0.0F}, {-4.5F, 3.6F}, {0.5F, 3.6F}};
		for (int i = 0; i < 4; i++) {
			launcher.addOrReplaceChild("tube" + i, CubeListBuilder.create()
				.texOffs(0, 42).addBox(at[i][0], at[i][1], -7.0F, 4.0F, 3.5F, 14.0F), PartPose.ZERO);
		}
		return LayerDefinition.create(mesh, 64, 64);
	}

	@Override
	public void setupAnim(SamSiteRenderer.State state) {
		super.setupAnim(state);
		launcher.xRot = -state.pitch * Mth.DEG_TO_RAD;
		radar.yRot = (state.radar - state.yaw) * Mth.DEG_TO_RAD;
		for (int i = 0; i < tubes.length; i++) {
			tubes[i].visible = state.loaded > i;
		}
	}
}
