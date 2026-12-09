package de.militarymod.client;

import de.militarymod.entity.DroneEntity;
import de.militarymod.network.ModNetworking;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.minecraft.client.Minecraft;
import net.minecraft.client.Options;
import net.minecraft.world.entity.Entity;

/**
 * Client side of piloting a drone: the camera moves into the drone, the player's own body stands still (vanilla
 * does that for every camera that is not the player) and every tick the keys and the view direction go to the server.
 */
public final class DroneClient {
	private static int droneId = -1;
	private static int waiting;

	private DroneClient() {}

	/** Is the player looking through a drone right now (or about to)? */
	public static boolean controlling() {
		return droneId >= 0;
	}

	public static void onLink(ModNetworking.DroneLinkPayload payload) {
		Minecraft mc = Minecraft.getInstance();
		if (payload.entityId() < 0) {
			reset(mc);
			return;
		}
		droneId = payload.entityId();
		waiting = 0;
		DroneEntity.clientDroneId = droneId;
		DroneEntity.clientPilot = mc.player;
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
		ClientPlayNetworking.send(new ModNetworking.DroneInputPayload(droneId, mc.player.getYRot(), mc.player.getXRot(), keys));
	}
}
