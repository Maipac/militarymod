package de.militarymod.client;

import de.militarymod.ModSounds;
import de.militarymod.entity.DroneEntity;
import net.minecraft.client.Minecraft;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.sounds.SoundEvent;

/** The beeps of the radio link in the pilot's ears: link up, signal weak (faster the weaker), signal lost, battery low. */
final class DroneAudio {
	/** The server warns at 80 % of the range as well. */
	private static final double WEAK_RATIO = 0.8;
	private static final double LOST_RATIO = 0.97;

	private static double lastRatio;
	private static int weakCooldown;
	private static boolean warnedLow;
	private static boolean warnedCritical;

	private DroneAudio() {}

	/** The server linked the player to a drone ({@code true}) or let go of the link ({@code false}). */
	static void onLink(boolean linked) {
		if (linked) {
			lastRatio = 0.0;
			weakCooldown = 0;
			warnedLow = false;
			warnedCritical = false;
			ui(ModSounds.DRONE_LINK_UP, 0.8F);
		} else if (lastRatio >= LOST_RATIO) {
			// the pilot did not let go: the drone flew out of the radio range
			ui(ModSounds.DRONE_LINK_LOST, 1.0F);
		}
		lastRatio = 0.0;
	}

	static void tick(Minecraft mc, DroneEntity drone) {
		if (mc.player == null) {
			return;
		}
		lastRatio = drone.linkDistance(mc.player) / drone.range();
		if (lastRatio > WEAK_RATIO) {
			if (--weakCooldown <= 0) {
				ui(ModSounds.DRONE_LINK_WEAK, lastRatio > 0.92 ? 1.0F : 0.7F);
				weakCooldown = lastRatio > 0.92 ? 25 : 60;
			}
		} else {
			weakCooldown = 0;
		}
		float battery = drone.battery() / (float) drone.maxBattery();
		if (battery <= 0.2F && !warnedLow && drone.battery() > 0) {
			warnedLow = true;
			ui(ModSounds.DRONE_BATTERY_LOW, 0.8F);
		}
		if (battery <= 0.08F && !warnedCritical && drone.battery() > 0) {
			warnedCritical = true;
			ui(ModSounds.DRONE_BATTERY_LOW, 1.0F);
		}
	}

	private static void ui(SoundEvent sound, float volume) {
		Minecraft.getInstance().getSoundManager().play(SimpleSoundInstance.forUI(sound, 1.0F, volume));
	}
}
