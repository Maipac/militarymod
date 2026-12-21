package de.militarymod.client;

import net.minecraft.client.renderer.entity.state.LivingEntityRenderState;

public class ParachuteRenderState extends LivingEntityRenderState {
	/** A crate hangs under the canopy (otherwise a person does). */
	public boolean crate;
	/** How far the canopy has opened (0..1). */
	public float open = 1.0F;
}
