package de.militarymod.client;

import net.minecraft.client.renderer.entity.state.EntityRenderState;

public class OrbitalBeamRenderState extends EntityRenderState {
	public int kind;
	public int phase;
	/** Ticks since the phase began, with the part of the current tick. */
	public float phaseTicks;
}
