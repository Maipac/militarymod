package de.militarymod.client;

import net.minecraft.client.renderer.entity.state.LivingEntityRenderState;

public class ConvoyRenderState extends LivingEntityRenderState {
	/** Turret yaw relative to the hull, degrees. */
	public float turretYaw;
	/** Elevation of the gun / launcher above the horizon, degrees. */
	public float gunPitch;
	/** Radar dish rotation, radians. */
	public float dishSpin;
	/** 0 = radar mast stowed, 1 = fully up. */
	public float mast = 1.0F;
	/** 1 = the shot has just gone off, 0 = barrel back in battery. */
	public float recoil;
}
