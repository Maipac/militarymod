package de.militarymod;

import net.minecraft.core.Registry;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.Identifier;
import net.minecraft.sounds.SoundEvent;

/**
 * The mod's own sound events. The sound files are synthesised by {@code tools/gen_sounds.py} (nothing recorded, nothing
 * licensed); {@code sounds.json} maps these names to the files and sets how far each one carries.
 */
public final class ModSounds {
	// engine loops (client sound instances change their pitch and volume with the speed)
	public static final SoundEvent DRONE_RECON_LOOP = register("drone_recon_loop");
	public static final SoundEvent DRONE_KAMIKAZE_LOOP = register("drone_kamikaze_loop");
	public static final SoundEvent DRONE_FALCON_LOOP = register("drone_falcon_loop");
	public static final SoundEvent DRONE_WIND_LOOP = register("drone_wind_loop");
	public static final SoundEvent JET_ENGINE_LOOP = register("jet_engine_loop");
	public static final SoundEvent HELICOPTER_ROTOR_LOOP = register("helicopter_rotor_loop");
	public static final SoundEvent GUNSHIP_ENGINE_LOOP = register("gunship_engine_loop");

	// one-shots, played by the server
	public static final SoundEvent DRONE_SPIN_UP = register("drone_spin_up");
	public static final SoundEvent DRONE_ENGINE_START = register("drone_engine_start");
	public static final SoundEvent DRONE_SPIN_DOWN = register("drone_spin_down");
	public static final SoundEvent FALCON_BOOSTER = register("falcon_booster");
	public static final SoundEvent DRONE_HIT = register("drone_hit");
	public static final SoundEvent DRONE_CRASH = register("drone_crash");
	public static final SoundEvent DRONE_TARGET_MARK = register("drone_target_mark");
	public static final SoundEvent DRONE_WARHEAD_ARMED = register("drone_warhead_armed");

	// radio link warnings, played by the client of the pilot
	public static final SoundEvent DRONE_LINK_UP = register("drone_link_up");
	public static final SoundEvent DRONE_LINK_WEAK = register("drone_link_weak");
	public static final SoundEvent DRONE_LINK_LOST = register("drone_link_lost");
	public static final SoundEvent DRONE_BATTERY_LOW = register("drone_battery_low");

	private ModSounds() {}

	private static SoundEvent register(String name) {
		Identifier id = MilitaryMod.id(name);
		SoundEvent event = SoundEvent.createVariableRangeEvent(id);
		Registry.register(BuiltInRegistries.SOUND_EVENT, id, event);
		return event;
	}

	/** Loads the class, which registers the events. */
	public static void init() {}
}
