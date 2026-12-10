package de.militarymod.client;

import de.militarymod.missile.MissileType;
import net.minecraft.client.renderer.entity.state.LivingEntityRenderState;

public class TruckRenderState extends LivingEntityRenderState {
	/** 0 = rail lowered, 1 = vertical. */
	public float erect;
	public final MissileType[] slots = {MissileType.NONE, MissileType.NONE};
	/** A falcon drone lies on the rail. */
	public final boolean[] drones = new boolean[2];
}
