package de.militarymod.client;

import de.militarymod.entity.HeavyBomberEntity;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.ai.attributes.AttributeInstance;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.Vec3;
import org.jspecify.annotations.Nullable;

/**
 * Camera aids for the heavy bomber. The bombs fall far below and ahead of the aircraft, so the impact marker of the
 * bomb sight is usually outside the picture of the normal chase camera. Two remedies:
 * <ul>
 *   <li>the mouse wheel pulls the chase camera further away (or closer),</li>
 *   <li>the bomb-sight camera hovers behind and above the bomber and looks down at the impact point; the mouse wheel
 *       changes how far it hovers. Steering still works as usual, the camera only follows.</li>
 * </ul>
 */
public final class BomberCamera {
	private static final double CHASE_MIN = 14.0;
	private static final double CHASE_MAX = 160.0;
	private static final double BACK_MIN = 20.0;
	private static final double BACK_MAX = 220.0;
	private static final double STEP = 1.15;
	/** Vanilla clamps the camera_distance attribute to this value, everything beyond is added by the camera mixin. */
	private static final double ATTRIBUTE_MAX = 32.0;
	/** Degrees the sight camera looks below the impact point, which lifts the impact point above the middle of the picture. */
	private static final double IMPACT_RAISE = 9.0;

	private static boolean sight;
	private static double chase = 34.0;
	private static double back = 70.0;

	/** Where the sight camera hangs and where it looks. */
	public record Pose(Vec3 position, float yRot, float xRot) {}

	private BomberCamera() {}

	/** The player is flying a heavy bomber. */
	public static boolean piloting(@Nullable Player player) {
		return player != null && player.getVehicle() instanceof HeavyBomberEntity jet && jet.getControllingPassenger() == player;
	}

	public static boolean sightOn() {
		return sight;
	}

	public static void toggle() {
		sight = !sight;
	}

	/** Current camera distance in blocks for the active mode (for the HUD). */
	public static int distance() {
		return (int) Math.round(sight ? back : chase);
	}

	/** Mouse wheel: up brings the camera closer, down pushes it away. */
	public static void scroll(double amount) {
		double factor = amount > 0 ? 1.0 / STEP : STEP;
		if (sight) {
			back = Mth.clamp(back * factor, BACK_MIN, BACK_MAX);
		} else {
			chase = Mth.clamp(chase * factor, CHASE_MIN, CHASE_MAX);
		}
	}

	/** Applies the chosen chase distance to the bomber the player is flying (this client's copy of the entity only). */
	static void tick(Minecraft mc) {
		LocalPlayer player = mc.player;
		if (!piloting(player)) {
			return;
		}
		AttributeInstance camera = ((HeavyBomberEntity) player.getVehicle()).getAttribute(Attributes.CAMERA_DISTANCE);
		double wanted = Math.min(chase, ATTRIBUTE_MAX);
		if (camera != null && Math.abs(camera.getBaseValue() - wanted) > 1.0E-3) {
			camera.setBaseValue(wanted);
		}
	}

	/** Blocks the chase camera has to be pushed back on top of what the vanilla attribute can express. */
	public static float extraChase(@Nullable Player player) {
		if (sight || !piloting(player)) {
			return 0.0F;
		}
		return (float) Math.max(0.0, chase - ATTRIBUTE_MAX);
	}

	/** The bomb-sight camera pose, or null while the normal camera is to be used. */
	public static @Nullable Pose pose(float partialTick) {
		Minecraft mc = Minecraft.getInstance();
		LocalPlayer player = mc.player;
		if (!sight || mc.level == null || !piloting(player)) {
			return null;
		}
		HeavyBomberEntity jet = (HeavyBomberEntity) player.getVehicle();
		if (jet.onGround() || jet.total() <= 0) {
			return null;
		}
		Vec3 impact = BombSight.impactPoint(jet.level(), jet, partialTick);
		if (impact == null) {
			return null;
		}
		Vec3 plane = jet.getPosition(partialTick).add(0.0, 1.5, 0.0);
		Vec3 flat = new Vec3(impact.x - plane.x, 0.0, impact.z - plane.z);
		Vec3 ahead = flat.lengthSqr() > 1.0E-3 ? flat.normalize() : Vec3.directionFromRotation(0.0F, jet.getYRot());
		// behind and above the bomber, on the side the bombs fall away from
		Vec3 camera = plane.subtract(ahead.scale(back)).add(0.0, back * 0.45, 0.0);
		// look a little towards the aircraft so that it stays in the picture at moderate altitude
		Vec3 aim = impact.add(plane.subtract(impact).scale(0.25));
		Vec3 look = aim.subtract(camera);
		float yaw = (float) Mth.wrapDegrees(Math.toDegrees(Math.atan2(-look.x, look.z)));
		// tilt the view further down so that the impact point sits in the upper half, clear of the bomb bay readout
		float pitch = (float) Math.min(89.0, -Math.toDegrees(Math.atan2(look.y, look.horizontalDistance())) + IMPACT_RAISE);
		return new Pose(camera, yaw, pitch);
	}
}
