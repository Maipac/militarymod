package de.militarymod.client;

import de.militarymod.entity.AttackHelicopterEntity;
import de.militarymod.entity.FighterJetEntity;
import de.militarymod.entity.GunshipEntity;
import de.militarymod.entity.HeavyBomberEntity;
import java.util.HashMap;
import java.util.Map;
import net.minecraft.client.Minecraft;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.AttributeInstance;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ai.attributes.DefaultAttributes;
import net.minecraft.world.entity.player.Player;
import org.jspecify.annotations.Nullable;

/**
 * Mouse wheel zoom of the chase camera while flying an aircraft (every jet, the helicopter and the gunship from the
 * pilot seat): up brings the camera closer, down pushes it away. Each kind of aircraft keeps its own distance until
 * the game is closed, and starts at the distance it always had.
 */
public final class ChaseZoom {
	private static final double MAX = 160.0;
	private static final double STEP = 1.15;
	/** Vanilla clamps the camera_distance attribute to this value, everything beyond is added by the camera mixin. */
	private static final double ATTRIBUTE_MAX = 32.0;
	/** The heavy bomber starts further out than its attribute says, so that more of the ground below is in view. */
	private static final double BOMBER_START = 34.0;
	private static final double BOMBER_MIN = 14.0;

	private static final Map<EntityType<?>, Double> CHOSEN = new HashMap<>();

	private ChaseZoom() {}

	/** The aircraft the player is flying from the pilot seat, or null. */
	private static @Nullable LivingEntity aircraft(@Nullable Player player) {
		if (player == null) {
			return null;
		}
		Entity vehicle = player.getVehicle();
		if (vehicle instanceof FighterJetEntity jet && jet.getControllingPassenger() == player) {
			return jet;
		}
		// the server flies these two, so they have no controlling passenger: ask for the seat
		if (vehicle instanceof AttackHelicopterEntity heli && heli.seatOf(player) == AttackHelicopterEntity.SEAT_PILOT) {
			return heli;
		}
		if (vehicle instanceof GunshipEntity gunship && gunship.seatOf(player) == GunshipEntity.SEAT_PILOT) {
			return gunship;
		}
		return null;
	}

	/** True if the wheel belongs to the camera. In first person it stays with the hotbar (except in the heavy bomber). */
	public static boolean takesWheel(Minecraft mc) {
		LivingEntity aircraft = aircraft(mc.player);
		return aircraft != null && (aircraft instanceof HeavyBomberEntity || !mc.options.getCameraType().isFirstPerson());
	}

	/** Mouse wheel: up brings the camera closer, down pushes it away. */
	public static void scroll(@Nullable Player player, double amount) {
		LivingEntity aircraft = aircraft(player);
		if (aircraft == null) {
			return;
		}
		double min = aircraft instanceof HeavyBomberEntity ? BOMBER_MIN : start(aircraft) * 0.5;
		double factor = amount > 0 ? 1.0 / STEP : STEP;
		CHOSEN.put(aircraft.getType(), Mth.clamp(distance(aircraft) * factor, min, MAX));
	}

	static double distance(LivingEntity aircraft) {
		Double chosen = CHOSEN.get(aircraft.getType());
		return chosen != null ? chosen : start(aircraft);
	}

	@SuppressWarnings("unchecked")
	private static double start(LivingEntity aircraft) {
		if (aircraft instanceof HeavyBomberEntity) {
			return BOMBER_START;
		}
		EntityType<? extends LivingEntity> type = (EntityType<? extends LivingEntity>) aircraft.getType();
		return DefaultAttributes.getSupplier(type).getBaseValue(Attributes.CAMERA_DISTANCE);
	}

	/** Applies the chosen distance to the aircraft the player is flying (this client's copy of the entity only). */
	static void tick(Minecraft mc) {
		LivingEntity aircraft = aircraft(mc.player);
		if (aircraft == null) {
			return;
		}
		AttributeInstance camera = aircraft.getAttribute(Attributes.CAMERA_DISTANCE);
		double wanted = Math.min(distance(aircraft), ATTRIBUTE_MAX);
		if (camera != null && Math.abs(camera.getBaseValue() - wanted) > 1.0E-3) {
			camera.setBaseValue(wanted);
		}
	}

	/** Blocks the chase camera has to be pushed back on top of what the vanilla attribute can express. */
	public static float extra(@Nullable Player player) {
		LivingEntity aircraft = aircraft(player);
		if (aircraft == null || BomberCamera.sightOn() && aircraft instanceof HeavyBomberEntity) {
			return 0.0F;
		}
		return (float) Math.max(0.0, distance(aircraft) - ATTRIBUTE_MAX);
	}
}
