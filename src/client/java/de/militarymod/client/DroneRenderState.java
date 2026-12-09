package de.militarymod.client;

import net.minecraft.client.renderer.entity.state.LivingEntityRenderState;

public class DroneRenderState extends LivingEntityRenderState {
	public float rotor;
	public boolean kamikaze;
	/** Nose-down lean while flying forwards, roll while flying sideways (degrees). */
	public float tiltX;
	public float tiltZ;
}
