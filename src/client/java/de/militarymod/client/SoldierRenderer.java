package de.militarymod.client;

import de.militarymod.MilitaryMod;
import de.militarymod.entity.SoldierEntity;
import de.militarymod.team.Team;
import net.minecraft.client.model.HumanoidModel;
import net.minecraft.client.model.geom.ModelLayers;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.HumanoidMobRenderer;
import net.minecraft.resources.Identifier;
import net.minecraft.world.entity.HumanoidArm;

/** Soldier in a team-coloured uniform, with the rifle held at the ready (and raised while aiming). */
public class SoldierRenderer extends HumanoidMobRenderer<SoldierEntity, SoldierRenderState, HumanoidModel<SoldierRenderState>> {
	public SoldierRenderer(EntityRendererProvider.Context context) {
		super(context, new HumanoidModel<>(context.bakeLayer(ModelLayers.ZOMBIE)), 0.5F);
	}

	@Override
	public SoldierRenderState createRenderState() {
		return new SoldierRenderState();
	}

	@Override
	public Identifier getTextureLocation(SoldierRenderState state) {
		Team team = state.team == null ? Team.RED : state.team;
		return MilitaryMod.id("textures/entity/soldier/" + team.getSerializedName() + "_" + state.role.getSerializedName() + ".png");
	}

	@Override
	public void extractRenderState(SoldierEntity entity, SoldierRenderState state, float partialTicks) {
		super.extractRenderState(entity, state, partialTicks);
		state.team = entity.team();
		state.role = entity.role();
		state.aiming = entity.aiming();
	}

	@Override
	protected HumanoidModel.ArmPose getArmPose(SoldierEntity soldier, HumanoidArm arm) {
		return soldier.aiming() ? HumanoidModel.ArmPose.CROSSBOW_HOLD : HumanoidModel.ArmPose.ITEM;
	}
}
