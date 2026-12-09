package de.militarymod.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import de.militarymod.MilitaryMod;
import de.militarymod.entity.DroneEntity;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.MobRenderer;
import net.minecraft.resources.Identifier;
import net.minecraft.util.Mth;
import net.minecraft.world.phys.Vec3;

/** Drone; leans into the direction it flies and spins its rotors. */
public class DroneRenderer extends MobRenderer<DroneEntity, DroneRenderState, DroneModel> {
	private static final Identifier RECON = MilitaryMod.id("textures/entity/recon_drone.png");
	private static final Identifier KAMIKAZE = MilitaryMod.id("textures/entity/kamikaze_drone.png");

	public DroneRenderer(EntityRendererProvider.Context context) {
		super(context, new DroneModel(context.bakeLayer(DroneModel.LAYER)), 0.2F);
	}

	@Override
	public DroneRenderState createRenderState() {
		return new DroneRenderState();
	}

	@Override
	public Identifier getTextureLocation(DroneRenderState state) {
		return state.kamikaze ? KAMIKAZE : RECON;
	}

	@Override
	public void extractRenderState(DroneEntity entity, DroneRenderState state, float partialTicks) {
		super.extractRenderState(entity, state, partialTicks);
		state.kamikaze = entity.kamikaze();
		state.rotor = Mth.lerp(partialTicks, entity.rotorO, entity.rotor);
		Vec3 v = entity.getDeltaMovement();
		double yaw = Math.toRadians(entity.getYRot());
		double forward = v.x * -Math.sin(yaw) + v.z * Math.cos(yaw);
		double left = v.x * Math.cos(yaw) + v.z * Math.sin(yaw);
		state.tiltX = (float) Mth.clamp(forward * 40.0, -22.0, 22.0);
		state.tiltZ = (float) Mth.clamp(left * 40.0, -22.0, 22.0);
	}

	@Override
	protected void setupRotations(DroneRenderState state, PoseStack poseStack, float bodyRot, float entityScale) {
		super.setupRotations(state, poseStack, bodyRot, entityScale);
		if (state.deathTime > 0.0F) {
			return;
		}
		poseStack.translate(0.0F, 0.1F, 0.0F);
		poseStack.rotateDegrees(Axis.XP, -state.tiltX);
		poseStack.rotateDegrees(Axis.ZP, state.tiltZ);
		poseStack.translate(0.0F, -0.1F, 0.0F);
	}

	@Override
	protected float getFlipDegrees() {
		return 0.0F;
	}
}
