package de.militarymod.client.controller;

import de.militarymod.entity.DroneEntity;
import net.minecraft.util.Mth;

/**
 * What the radio sticks mean for each kind of drone (mode 2: throttle and rudder left, elevator and aileron right).
 * <ul>
 * <li><b>reconnaissance drone</b> (quadcopter): throttle climbs and descends (middle = hold height), rudder turns,
 * elevator flies forward and back, aileron slides sideways, the CH5 knob tilts the camera;</li>
 * <li><b>kamikaze drone</b> (FPV): throttle is the speed (bottom = hover), rudder turns, elevator tilts the nose,
 * aileron slides sideways, and the drone flies where the nose points;</li>
 * <li><b>falcon</b> (aeroplane): throttle sets the speed (bottom brakes, middle cruises, top boosts), aileron and
 * rudder turn, elevator tilts the nose.</li>
 * </ul>
 * The CH6 switch fires: it marks a target (reconnaissance) or sets the warhead off.
 * <p>
 * The throttle stick does not spring back, so it rests wherever it was left, mostly at the bottom. A drone that
 * obeyed it from the first moment would sink or race away without a touch. So the throttle is <b>locked</b> at the
 * start of every link: the reconnaissance drone and the falcon ignore it until it has been in the middle third once,
 * the kamikaze drone until it has been at the bottom once.
 */
public final class DroneControl {
	/** Everything the server and the camera need from the radio for one tick. */
	public record Command(float fwd, float strafe, float up, float yawRate, float pitchRate, float cameraPitch) {
		public static final Command NONE = new Command(0.0F, 0.0F, 0.0F, 0.0F, 0.0F, Float.NaN);

		public boolean hasCameraPitch() {
			return !Float.isNaN(cameraPitch);
		}
	}

	private static final float RECON_TURN = 6.0F;
	private static final float KAMIKAZE_TURN = 7.0F;
	private static final float KAMIKAZE_PITCH = 5.0F;
	private static final float FALCON_TURN = 4.0F;
	private static final float FALCON_RUDDER = 2.5F;
	private static final float FALCON_PITCH = 3.0F;
	/** The most the falcon's nose may be asked to turn per tick: it turns at least 5.5 degrees per tick at top speed. */
	private static final float FALCON_MAX_TURN = 5.0F;
	private static final CameraKnob KNOB = new CameraKnob();
	private static final Throttle THROTTLE = new Throttle();

	private DroneControl() {}

	/** A new link: the knob only counts once it has been turned, and the throttle is locked. */
	public static void reset() {
		KNOB.reset();
		THROTTLE.reset();
	}

	/** Is the throttle still locked (so that the HUD can say what to do)? */
	public static boolean throttleLocked() {
		return THROTTLE.locked();
	}

	/** The word of the HUD hint for the locked throttle: where the stick has to go. */
	public static String unlockHint(DroneEntity drone) {
		return drone.kamikaze() ? "hud.militarymod.drone.radio_gas_low" : "hud.militarymod.drone.radio_gas_mid";
	}

	public static Command command(DroneEntity drone) {
		float sens = ControllerInput.calibration().sensitivity;
		float throttle = THROTTLE.use(drone.kamikaze(), ControllerInput.value(Channel.THROTTLE));
		float yaw = ControllerInput.value(Channel.YAW);
		float pitch = ControllerInput.value(Channel.PITCH);
		float roll = ControllerInput.value(Channel.ROLL);
		if (drone.falcon()) {
			float turn = Mth.clamp((roll * FALCON_TURN + yaw * FALCON_RUDDER) * sens, -FALCON_MAX_TURN, FALCON_MAX_TURN);
			return new Command(throttle, 0.0F, 0.0F, turn, Mth.clamp(pitch * FALCON_PITCH * sens, -FALCON_PITCH * 1.5F, FALCON_PITCH * 1.5F), Float.NaN);
		}
		if (drone.kamikaze()) {
			return new Command((throttle + 1.0F) / 2.0F, -roll, 0.0F, yaw * KAMIKAZE_TURN * sens, pitch * KAMIKAZE_PITCH * sens, Float.NaN);
		}
		return new Command(pitch, -roll, Throttle.hover(throttle), yaw * RECON_TURN * sens, 0.0F, cameraPitch());
	}

	private static float cameraPitch() {
		if (!ControllerInput.calibration().assigned(Channel.CAMERA)) {
			return Float.NaN;
		}
		return KNOB.pitch(ControllerInput.value(Channel.CAMERA));
	}
}
