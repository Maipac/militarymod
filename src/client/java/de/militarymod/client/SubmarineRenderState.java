package de.militarymod.client;

import de.militarymod.entity.SubmarineEntity;
import net.minecraft.client.renderer.entity.state.LivingEntityRenderState;

public class SubmarineRenderState extends LivingEntityRenderState {
	/** How far each missile hatch is open (0..1) and the propeller's angle in degrees. */
	public final float[] hatch = new float[SubmarineEntity.TUBES];
	public float propeller;
}
