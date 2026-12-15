package de.militarymod.client;

import de.militarymod.missile.MissileType;
import net.minecraft.client.renderer.entity.state.EntityRenderState;

public class MissileRenderState extends EntityRenderState {
	public float yRot;
	public float xRot;
	public MissileType type = MissileType.CRUISE;
	/** An air-to-air missile: slimmer than the surface-to-air one. */
	public boolean slim;
}
