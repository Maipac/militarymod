package de.militarymod.client;

import de.militarymod.client.controller.ControllerInput;
import de.militarymod.client.controller.DroneControl;
import de.militarymod.entity.DroneEntity;
import de.militarymod.network.ModNetworking;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.minecraft.client.Minecraft;
import net.minecraft.client.Options;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;

/**
 * Client side of piloting a drone: the camera moves into the drone, the player's own body stands still (vanilla
 * does that for every camera that is not the player) and every tick the keys and the view direction go to the server.
 * A calibrated USB radio ({@link ControllerInput}) flies the drone as well: its sticks turn the view a little every
 * tick (after the tick, so that the camera glides) and go to the server as analog stick values.
 */
public final class DroneClient {
	private static int droneId = -1;
	private static int waiting;
	/** The turn the radio asks for this tick; applied to the view after the tick. */
	private static float pendingYaw;
	private static float pendingPitch;
	private static float pendingCameraPitch = Float.NaN;

	private DroneClient() {}

	/** Is the player looking through a drone right now (or about to)? */
	public static boolean controlling() {
		return droneId >= 0;
	}

	public static void onLink(ModNetworking.DroneLinkPayload payload) {
		Minecraft mc = Minecraft.getInstance();
		DroneAudio.onLink(payload.entityId() >= 0);
		if (payload.entityId() < 0) {
			reset(mc);
			return;
		}
		droneId = payload.entityId();
		waiting = 0;
		DroneEntity.clientDroneId = droneId;
		DroneEntity.clientPilot = mc.player;
		ControllerInput.resetLatches();
		DroneControl.reset();
		pendingYaw = 0.0F;
		pendingPitch = 0.0F;
		pendingCameraPitch = Float.NaN;
	}

	private static void reset(Minecraft mc) {
		droneId = -1;
		waiting = 0;
		DroneEntity.clientDroneId = -1;
		DroneEntity.clientPilot = null;
		if (mc.player != null && mc.getCameraEntity() instanceof DroneEntity) {
			mc.setCameraEntity(mc.player);
		}
	}

	/** The drone the player flies, once the camera sits in it. */
	public static DroneEntity drone(Minecraft mc) {
		return droneId >= 0 && mc.getCameraEntity() instanceof DroneEntity d && d.getId() == droneId ? d : null;
	}

	public static void tick(Minecraft mc) {
		if (droneId < 0) {
			return;
		}
		if (mc.player == null || mc.level == null) {
			droneId = -1;
			waiting = 0;
			DroneEntity.clientDroneId = -1;
			DroneEntity.clientPilot = null;
			return;
		}
		Entity e = mc.level.getEntity(droneId);
		if (e != null && !(e instanceof DroneEntity)) {
			reset(mc);
			return;
		}
		pendingYaw = 0.0F;
		pendingPitch = 0.0F;
		if (e == null || e.isRemoved()) {
			// the drone may not have been announced to this client yet
			if (++waiting > 100 || mc.getCameraEntity() == e) {
				reset(mc);
			}
			return;
		}
		if (mc.getCameraEntity() != e) {
			mc.setCameraEntity(e);
		}
		if (e instanceof DroneEntity drone) {
			DroneAudio.tick(mc, drone);
		}
		Options o = mc.options;
		int keys = 0;
		if (mc.gui.screen() == null) {
			keys |= o.keyUp.isDown() ? DroneEntity.KEY_FORWARD : 0;
			keys |= o.keyDown.isDown() ? DroneEntity.KEY_BACK : 0;
			keys |= o.keyLeft.isDown() ? DroneEntity.KEY_LEFT : 0;
			keys |= o.keyRight.isDown() ? DroneEntity.KEY_RIGHT : 0;
			keys |= o.keyJump.isDown() ? DroneEntity.KEY_UP : 0;
			keys |= o.keyShift.isDown() ? DroneEntity.KEY_DOWN : 0;
			keys |= o.keySprint.isDown() ? DroneEntity.KEY_BOOST : 0;
			// a quick click can be over between two ticks, so count the presses, not just the held state
			boolean fire = false;
			while (o.keyAttack.consumeClick()) {
				fire = true;
			}
			keys |= fire || o.keyAttack.isDown() ? DroneEntity.KEY_FIRE : 0;
		}
		// R: back to the own body (this also keeps the key from reloading the weapon in the hand)
		boolean exit = false;
		while (MilitaryModClient.reloadKey.consumeClick()) {
			exit = true;
		}
		if (exit) {
			keys |= DroneEntity.KEY_EXIT;
		}
		// the radio: sticks as analog values, the switch as a click, the turn of the view after this tick
		float fwd = 0.0F;
		float strafe = 0.0F;
		float up = 0.0F;
		boolean flip = ControllerInput.consumeTrigger();
		// (for a moment at the start of the link the radio is only watched: see ControllerInput.measuring)
		if (mc.gui.screen() == null && ControllerInput.active() && !ControllerInput.measuring() && e instanceof DroneEntity drone) {
			DroneControl.Command c = DroneControl.command(drone);
			fwd = c.fwd();
			strafe = c.strafe();
			up = c.up();
			pendingYaw = c.yawRate();
			pendingPitch = c.pitchRate();
			if (c.hasCameraPitch()) {
				pendingCameraPitch = c.cameraPitch();
			}
			if (drone.falcon()) {
				// do not wind the wished heading up far beyond what the falcon has turned yet
				float lead = Mth.wrapDegrees(mc.player.getYRot() - drone.getYRot());
				if (Math.abs(lead) > 100.0F && Math.signum(lead) == Math.signum(pendingYaw)) {
					pendingYaw = 0.0F;
				}
			}
			keys |= flip ? DroneEntity.KEY_FIRE : 0;
		}
		ClientPlayNetworking.send(new ModNetworking.DroneInputPayload(droneId, mc.player.getYRot(), mc.player.getXRot(), keys, fwd, strafe, up));
	}

	/**
	 * After the client tick: turns the view by what the radio asked for. This is done after the player's own tick so
	 * that the old and the new angle are both known and the camera glides between them (like a mouse turn does).
	 */
	public static void afterTick(Minecraft mc) {
		LocalPlayer p = mc.player;
		if (droneId < 0 || p == null) {
			pendingYaw = 0.0F;
			pendingPitch = 0.0F;
			pendingCameraPitch = Float.NaN;
			return;
		}
		if (pendingYaw != 0.0F) {
			p.setYRot(p.getYRot() + pendingYaw);
		}
		if (!Float.isNaN(pendingCameraPitch)) {
			// the camera knob: the view glides to the wished angle over a few ticks
			float diff = pendingCameraPitch - p.getXRot();
			p.setXRot(Mth.clamp(p.getXRot() + Mth.clamp(diff, -12.0F, 12.0F), -90.0F, 90.0F));
			if (Math.abs(diff) < 0.5F) {
				pendingCameraPitch = Float.NaN;
			}
		} else if (pendingPitch != 0.0F) {
			p.setXRot(Mth.clamp(p.getXRot() + pendingPitch, -90.0F, 90.0F));
		}
		pendingYaw = 0.0F;
		pendingPitch = 0.0F;
	}
}
