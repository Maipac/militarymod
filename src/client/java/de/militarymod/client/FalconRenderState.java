package de.militarymod.client;

import net.minecraft.client.renderer.entity.state.LivingEntityRenderState;

public class FalconRenderState extends LivingEntityRenderState {
	/** Propeller angle in degrees. */
	public float rotor;
	/** Bank angle into the turn in degrees. */
	public float roll;
	/** 0 = wings spread, 1 = folded up (on the launch rail). */
	public float fold;
}
