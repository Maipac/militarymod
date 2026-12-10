package de.militarymod.client;

import net.minecraft.client.renderer.entity.state.LivingEntityRenderState;

public class ArtilleryRenderState extends LivingEntityRenderState {
	/** Barrel direction relative to the carriage, degrees. */
	public float turretYaw;
	/** Barrel elevation above the horizon, degrees. */
	public float elevation;
	/** 1 right after a shot, fading to 0. */
	public float recoil;
}
