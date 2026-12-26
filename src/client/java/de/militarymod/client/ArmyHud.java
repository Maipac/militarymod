package de.militarymod.client;

import de.militarymod.network.ArmyPayloads;
import java.util.List;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.network.chat.Component;
import net.minecraft.world.level.Level;
import org.jspecify.annotations.Nullable;

/** The general's corner of the screen: rank, army and the next place to take. The key O hides and shows it. */
final class ArmyHud {
	private static ArmyPayloads.@Nullable State state;
	private static boolean shown = true;

	private ArmyHud() {}

	static void update(ArmyPayloads.State next) {
		state = next;
	}

	static void clear() {
		state = null;
	}

	/** False if there is nothing to show (not in the Militärwelt). */
	static boolean toggle() {
		if (state == null) {
			return false;
		}
		shown = !shown;
		return true;
	}

	static void draw(GuiGraphicsExtractor g, Minecraft mc) {
		// vehicles have their own displays in this corner
		if (state == null || !shown || mc.player == null || mc.level == null || mc.level.dimension() != Level.OVERWORLD
			|| mc.player.getVehicle() != null || mc.getCameraEntity() != mc.player || mc.getDebugOverlay().showDebugScreen()) {
			return;
		}
		List<CornerHud.Line> lines = CornerHud.lines();
		lines.add(new CornerHud.Line(Component.translatable("hud.militarymod.army.rank", state.rank(), state.places()), 0xFFFFD060));
		lines.add(new CornerHud.Line(state.capacity() == 0 ? Component.translatable("hud.militarymod.army.troops_free", state.troops())
			: Component.translatable("hud.militarymod.army.troops", state.troops(), state.capacity()),
			state.capacity() > 0 && state.troops() >= state.capacity() ? 0xFFFF9070 : 0xFFFFFFFF));
		if (state.toNext() > 0) {
			lines.add(new CornerHud.Line(Component.translatable("hud.militarymod.army.next", state.toNext(), state.next()), 0xFFB0B0C0));
		}
		if (state.difficulty() >= 0) {
			double dx = state.x() - mc.player.getX();
			double dz = state.z() - mc.player.getZ();
			// compass: 0 north, going clockwise in eighths
			int heading = Math.floorMod((int) Math.round(Math.atan2(dx, -dz) / (Math.PI / 4.0)), 8);
			lines.add(new CornerHud.Line(Component.translatable("hud.militarymod.army.target", state.target()), 0xFF90E090));
			lines.add(new CornerHud.Line(Component.translatable("hud.militarymod.army.where", (int) Math.hypot(dx, dz),
				Component.translatable("compass." + heading),
				Component.translatable("hud.militarymod.army.difficulty." + state.difficulty())), 0xFF90E090));
		}
		CornerHud.draw(g, mc, CornerHud.Corner.TOP_LEFT, lines);
	}
}
