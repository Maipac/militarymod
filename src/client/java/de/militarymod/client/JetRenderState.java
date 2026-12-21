package de.militarymod.client;

import net.minecraft.client.renderer.entity.state.LivingEntityRenderState;

public class JetRenderState extends LivingEntityRenderState {
	public float roll;
	/** Blocks per tick the aircraft moves (propeller speed). */
	public float speed;
	public boolean gearDown = true;
	public int rockets;
	public int bombs;
	public int missiles;
	/** Angle of the rotary cannon's barrel cluster (degrees). */
	public float gunAngle;
	/** How far the transport plane's rear ramp is open (0..1). */
	public float ramp;
}
