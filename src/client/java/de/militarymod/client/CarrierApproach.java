package de.militarymod.client;

import de.militarymod.entity.ShipEntity;
import de.militarymod.network.ModNetworking;
import java.util.HashMap;
import java.util.Iterator;
import java.util.Map;
import net.minecraft.client.Camera;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.network.chat.Component;
import net.minecraft.world.phys.Vec3;
import org.joml.Vector3fc;

/**
 * Landing aid for pilots who come in towards a carrier: a marker on the middle of the flight deck and a status line with
 * the distance, the height over the deck and the speed relative to the ship. The server does the sums (it knows who may
 * land and whether the hangar has room), so what is shown always matches what the arresting gear will do.
 */
final class CarrierApproach {
	/** A carrier that has not reported for this many ticks is forgotten. */
	private static final int EXPIRE = 25;

	private record Report(ModNetworking.CarrierApproachPayload payload, long tick) {}

	private static final Map<Integer, Report> reports = new HashMap<>();

	private CarrierApproach() {}

	static void onApproach(ModNetworking.CarrierApproachPayload payload) {
		Minecraft mc = Minecraft.getInstance();
		reports.put(payload.shipId(), new Report(payload, mc.level != null ? mc.level.getGameTime() : 0L));
	}

	private static int color(int state) {
		return switch (state) {
			case ShipEntity.LAND_CLEAR -> 0xFF60FF60;
			case ShipEntity.LAND_FAST, ShipEntity.LAND_HIGH, ShipEntity.LAND_LOW -> 0xFFFFA040;
			case ShipEntity.LAND_FULL, ShipEntity.LAND_FOREIGN -> 0xFFFF5050;
			default -> 0xFF60E0FF;
		};
	}

	static void draw(GuiGraphicsExtractor g, Minecraft mc, float partialTick) {
		if (mc.player == null || mc.level == null || reports.isEmpty()) {
			return;
		}
		long now = mc.level.getGameTime();
		ModNetworking.CarrierApproachPayload nearest = null;
		double best = Double.MAX_VALUE;
		for (Iterator<Report> it = reports.values().iterator(); it.hasNext();) {
			Report r = it.next();
			if (now - r.tick > EXPIRE) {
				it.remove();
				continue;
			}
			double d = r.payload.deck().distanceToSqr(mc.player.position());
			if (d < best) {
				best = d;
				nearest = r.payload;
			}
		}
		if (nearest == null) {
			return;
		}
		Vec3 deck = nearest.deck();
		int state = nearest.state();
		int color = color(state);
		int distance = (int) Math.round(Math.sqrt(Math.pow(deck.x - mc.player.getX(), 2) + Math.pow(deck.z - mc.player.getZ(), 2)));
		double limit = mc.player.getVehicle() instanceof de.militarymod.entity.AttackHelicopterEntity ? ShipEntity.RECOVERY_SPEED_HELI : ShipEntity.RECOVERY_SPEED;
		int max = (int) Math.round(limit * 72.0);
		Component text = Component.translatable("hud.militarymod.land", distance, Math.round(nearest.above()),
			Math.round(nearest.relSpeed() * 72.0F), max, Component.translatable("hud.militarymod.land.state." + state));
		int w = g.guiWidth();
		int h = g.guiHeight();
		int tw = mc.font.width(text);
		int tx = (w - tw) / 2;
		g.fill(tx - 4, 22, tx + tw + 4, 36, 0x90000000);
		g.text(mc.font, text, tx, 25, color, true);

		// marker on the deck
		Camera camera = mc.gameRenderer.mainCamera();
		Vec3 toDeck = deck.subtract(camera.position());
		Vector3fc forward = camera.forwardVector();
		if (toDeck.x * forward.x() + toDeck.y * forward.y() + toDeck.z * forward.z() <= 0.5) {
			return; // behind the camera
		}
		Vec3 ndc = mc.gameRenderer.projectPointToScreen(deck);
		int x = (int) Math.round((ndc.x + 1.0) * 0.5 * w);
		int y = (int) Math.round((1.0 - ndc.y) * 0.5 * h);
		if (x < 0 || x >= w || y < 0 || y >= h) {
			x = Math.max(8, Math.min(w - 9, x));
			y = Math.max(44, Math.min(h - 9, y));
		}
		// a bracket around the deck, a dot in the middle
		for (int i = -9; i <= 9; i++) {
			if (Math.abs(i) >= 4) {
				g.fill(x + i, y - 9, x + i + 1, y - 8, color);
				g.fill(x + i, y + 9, x + i + 1, y + 10, color);
				g.fill(x - 9, y + i, x - 8, y + i + 1, color);
				g.fill(x + 9, y + i, x + 10, y + i + 1, color);
			}
		}
		g.fill(x - 1, y - 1, x + 2, y + 2, color);
		g.text(mc.font, Component.translatable("hud.militarymod.land.deck", distance), x + 13, y - 4, color, true);
	}
}
