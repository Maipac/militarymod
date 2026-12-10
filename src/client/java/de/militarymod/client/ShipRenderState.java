package de.militarymod.client;

import net.minecraft.client.renderer.entity.state.LivingEntityRenderState;

public class ShipRenderState extends LivingEntityRenderState {
	/** Gun turret and anti-aircraft mount, relative to the hull (degrees; pitch positive = down). */
	public float turretYaw;
	public float turretPitch;
	public float aaYaw;
	public float aaPitch;
	/** Aircraft in the hangar (carrier): that many are parked on the deck. */
	public int hangar;
}
