package de.militarymod.client;

import de.militarymod.missile.Satellite;
import de.militarymod.network.ModNetworking;
import de.militarymod.team.Team;
import java.util.List;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.minecraft.ChatFormatting;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.network.chat.Component;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.util.Util;
import org.jspecify.annotations.Nullable;

/**
 * Orbital weapons of the satellite terminal: every satellite in orbit with its owner and its state, and the two weapons
 * of a combat satellite or a space station (orbital laser, rod of god), fired at the target on the target memory.
 * A space station can also be boarded from here.
 */
public class OrbitScreen extends Screen {
	private static final int W = 400;
	private static final int ROWS = 8;
	private static final int ROW_H = 14;
	private static final int ARMED_LASER = 1;
	private static final int ARMED_ROD = 2;
	private static @Nullable Component status;
	private static int statusColor;
	private static long statusUntil;

	private ModNetworking.SpaceTracksPayload data;
	private long receivedAt = Util.getMillis();
	private int selected = -1;
	private int page;
	private int armed;
	private Button laser;
	private Button rod;
	private Button board;
	private Button up;
	private Button down;

	public OrbitScreen(ModNetworking.SpaceTracksPayload data) {
		super(Component.translatable("screen.militarymod.orbit"));
		this.data = data;
		this.selected = firstReady();
	}

	public void update(ModNetworking.SpaceTracksPayload payload) {
		this.data = payload;
		this.receivedAt = Util.getMillis();
		this.armed = 0;
		boolean stillThere = false;
		for (ModNetworking.SpaceTrack t : payload.tracks()) {
			stillThere |= t.id() == selected;
		}
		if (!stillThere) {
			selected = firstReady();
		}
	}

	static void onStatus(ModNetworking.SatelliteStatusPayload payload) {
		status = payload.message();
		statusColor = payload.ok() ? 0xFF60FF60 : 0xFFFF6060;
		statusUntil = Util.getMillis() + 10000L;
	}

	/** The pos of the terminal this screen belongs to. */
	boolean matches(ModNetworking.SpaceTracksPayload payload) {
		return payload.pos().equals(data.pos());
	}

	private List<ModNetworking.SpaceTrack> tracks() {
		return data.tracks();
	}

	private int firstReady() {
		for (ModNetworking.SpaceTrack t : tracks()) {
			if (isWeapon(t) && t.usable() && cooldownTicks(t) == 0) {
				return t.id();
			}
		}
		for (ModNetworking.SpaceTrack t : tracks()) {
			if (isWeapon(t) && t.usable()) {
				return t.id();
			}
		}
		return -1;
	}

	private static boolean isWeapon(ModNetworking.SpaceTrack t) {
		return Satellite.Kind.byId(t.kind()).canFire();
	}

	private static boolean isStation(ModNetworking.SpaceTrack t) {
		return t.kind() == Satellite.Kind.STATION.ordinal();
	}

	/** Ticks left until the satellite can fire, counted down on the client since the list arrived. */
	private int cooldownTicks(ModNetworking.SpaceTrack t) {
		long passed = (Util.getMillis() - receivedAt) / 50L;
		return (int) Math.max(0, t.cooldown() - passed);
	}

	private ModNetworking.@Nullable SpaceTrack selectedTrack() {
		for (ModNetworking.SpaceTrack t : tracks()) {
			if (t.id() == selected) {
				return t;
			}
		}
		return null;
	}

	// ------------------------------------------------------------------ layout

	private int left() {
		return (this.width - W) / 2;
	}

	private int top() {
		return (this.height - panelHeight()) / 2;
	}

	private int panelHeight() {
		return 36 + ROWS * ROW_H + 8 + 94;
	}

	private int listTop() {
		return top() + 34;
	}

	private int buttonsTop() {
		return listTop() + ROWS * ROW_H + 30;
	}

	@Override
	protected void init() {
		int l = left();
		int bt = buttonsTop();
		laser = this.addRenderableWidget(Button.builder(Component.translatable("screen.militarymod.orbit.laser"), b -> fire(ARMED_LASER))
			.bounds(l + 10, bt, 185, 20).build());
		rod = this.addRenderableWidget(Button.builder(Component.translatable("screen.militarymod.orbit.rod"), b -> fire(ARMED_ROD))
			.bounds(l + 205, bt, 185, 20).build());
		up = this.addRenderableWidget(Button.builder(Component.literal("▲"), b -> page = Math.max(0, page - 1))
			.bounds(l + W - 28, listTop(), 18, 18).build());
		down = this.addRenderableWidget(Button.builder(Component.literal("▼"), b -> page = Math.min(maxPage(), page + 1))
			.bounds(l + W - 28, listTop() + ROWS * ROW_H - 18, 18, 18).build());
		board = this.addRenderableWidget(Button.builder(Component.translatable("screen.militarymod.orbit.board"), b -> board())
			.bounds(l + 10, bt + 24, 380, 20).build());
		this.addRenderableWidget(Button.builder(Component.translatable("gui.back"), b -> this.onClose())
			.bounds(l + 10, bt + 48, 380, 20).build());
	}

	private void board() {
		ModNetworking.SpaceTrack t = selectedTrack();
		if (t != null && canBoard(t)) {
			ClientPlayNetworking.send(new ModNetworking.OrbitActionPayload(data.pos(), ModNetworking.ORBIT_BOARD, t.id()));
		}
	}

	private boolean canBoard(ModNetworking.SpaceTrack t) {
		return isStation(t) && t.usable() && data.aboard() < 0;
	}

	private int maxPage() {
		return Math.max(0, (tracks().size() - 1) / ROWS);
	}

	private void fire(int weapon) {
		ModNetworking.SpaceTrack t = selectedTrack();
		if (t == null || !canFire(t)) {
			return;
		}
		if (armed != weapon) {
			armed = weapon;
			return;
		}
		armed = 0;
		ClientPlayNetworking.send(new ModNetworking.OrbitActionPayload(data.pos(), weapon == ARMED_LASER ? ModNetworking.ORBIT_LASER : ModNetworking.ORBIT_ROD, t.id()));
	}

	private boolean canFire(ModNetworking.SpaceTrack t) {
		return isWeapon(t) && t.usable() && cooldownTicks(t) == 0 && data.hasTarget();
	}

	@Override
	public boolean mouseClicked(MouseButtonEvent event, boolean doubleClick) {
		int l = left();
		int lt = listTop();
		double mx = event.x();
		double my = event.y();
		if (mx >= l + 10 && mx < l + W - 32 && my >= lt && my < lt + ROWS * ROW_H) {
			int index = page * ROWS + (int) ((my - lt) / ROW_H);
			if (index < tracks().size()) {
				ModNetworking.SpaceTrack t = tracks().get(index);
				selected = t.id();
				armed = 0;
				Minecraft.getInstance().getSoundManager().play(SimpleSoundInstance.forUI(SoundEvents.UI_BUTTON_CLICK, 1.4F));
				return true;
			}
		}
		return super.mouseClicked(event, doubleClick);
	}

	// ------------------------------------------------------------------ drawing

	private static String clock(int ticks) {
		int seconds = (ticks + 19) / 20;
		return String.format("%d:%02d", seconds / 60, seconds % 60);
	}

	@Override
	public void extractRenderState(GuiGraphicsExtractor g, int mouseX, int mouseY, float a) {
		int l = left();
		int t0 = top();
		int h = panelHeight();
		int frame = 0xFF40B0E0;
		g.fill(l, t0, l + W, t0 + h, 0xE0081018);
		g.fill(l, t0, l + W, t0 + 1, frame);
		g.fill(l, t0 + h - 1, l + W, t0 + h, frame);
		g.fill(l, t0, l + 1, t0 + h, frame);
		g.fill(l + W - 1, t0, l + W, t0 + h, frame);
		g.centeredText(this.font, this.title, l + W / 2, t0 + 8, 0xFF70D0FF);

		// target line
		Component target = data.hasTarget()
			? Component.translatable("screen.militarymod.orbit.target", data.targetX(), data.targetZ())
			: Component.translatable("screen.militarymod.orbit.no_target");
		g.text(this.font, target, l + 10, t0 + 21, data.hasTarget() ? 0xFF60FF60 : 0xFFFF9060, false);

		List<ModNetworking.SpaceTrack> all = tracks();
		int lt = listTop();
		if (all.isEmpty()) {
			g.centeredText(this.font, Component.translatable("screen.militarymod.orbit.empty"), l + W / 2, lt + 40, 0xFF8090A0);
		}
		for (int i = 0; i < ROWS; i++) {
			int index = page * ROWS + i;
			if (index >= all.size()) {
				break;
			}
			ModNetworking.SpaceTrack t = all.get(index);
			int y = lt + i * ROW_H;
			boolean sel = t.id() == selected;
			boolean hover = mouseX >= l + 10 && mouseX < l + W - 32 && mouseY >= y && mouseY < y + ROW_H;
			if (sel) {
				g.fill(l + 10, y, l + W - 32, y + ROW_H - 1, 0x6040B0E0);
			} else if (hover) {
				g.fill(l + 10, y, l + W - 32, y + ROW_H - 1, 0x30FFFFFF);
			}
			Team team = Satellite.teamOf(t.team());
			g.fill(l + 14, y + 3, l + 22, y + 10, 0xFF000000 | (team == null ? 0x909090 : team.rgb()));
			boolean weapon = isWeapon(t);
			Component kind = Satellite.Kind.byId(t.kind()).displayName();
			Component owner = Satellite.teamName(t.team());
			Component name = Component.literal("SAT-" + t.id() + "  ").append(kind).append(Component.literal("  ")).append(owner);
			int color = t.usable() ? 0xFFFFFFFF : 0xFF808890;
			Component state;
			int stateColor;
			if (!t.usable()) {
				state = Component.translatable("screen.militarymod.orbit.foreign");
				stateColor = 0xFFFF7060;
			} else if (!weapon) {
				state = Component.translatable("screen.militarymod.orbit.recon");
				stateColor = 0xFF70D0FF;
			} else if (cooldownTicks(t) > 0) {
				state = Component.translatable("screen.militarymod.orbit.cooling", clock(cooldownTicks(t)));
				stateColor = 0xFFFFC060;
			} else {
				state = Component.translatable("screen.militarymod.orbit.ready");
				stateColor = 0xFF60FF60;
			}
			if (isStation(t) && t.usable()) {
				// the station shows its hull and how many people are aboard before the weapon state
				state = Component.translatable("screen.militarymod.orbit.station_state", t.hull(), t.crew()).append(Component.literal("  ")).append(state);
			}
			// a long state (stations show hull and crew) leaves no room for the owner's name: the colour square says it
			if (this.font.width(name) > W - 36 - this.font.width(state) - 28 - 8) {
				name = Component.literal("SAT-" + t.id() + "  ").append(kind);
			}
			g.text(this.font, name, l + 28, y + 3, color, false);
			g.text(this.font, state, l + W - 36 - this.font.width(state), y + 3, stateColor, false);
		}
		g.text(this.font, Component.translatable("screen.militarymod.orbit.page", page + 1, maxPage() + 1, all.size()), l + 10, lt + ROWS * ROW_H + 4, 0xFF8090A0, false);

		// buttons
		ModNetworking.SpaceTrack sel = selectedTrack();
		boolean can = sel != null && canFire(sel);
		laser.active = can;
		rod.active = can;
		board.active = sel != null && canBoard(sel);
		laser.setMessage(armed == ARMED_LASER ? Component.translatable("screen.militarymod.orbit.confirm").withStyle(ChatFormatting.RED, ChatFormatting.BOLD)
			: Component.translatable("screen.militarymod.orbit.laser"));
		rod.setMessage(armed == ARMED_ROD ? Component.translatable("screen.militarymod.orbit.confirm").withStyle(ChatFormatting.RED, ChatFormatting.BOLD)
			: Component.translatable("screen.militarymod.orbit.rod"));
		up.active = page > 0;
		down.active = page < maxPage();

		int sy = buttonsTop() - 12;
		Component hint = sel == null
			? Component.translatable("screen.militarymod.orbit.pick")
			: isStation(sel) && sel.usable() && data.aboard() >= 0 ? Component.translatable("screen.militarymod.orbit.aboard_hint")
			: !isWeapon(sel) ? Component.translatable("screen.militarymod.orbit.not_weapon")
			: !sel.usable() ? Component.translatable("screen.militarymod.orbit.foreign_hint")
			: !data.hasTarget() ? Component.translatable("screen.militarymod.orbit.target_hint")
			: cooldownTicks(sel) > 0 ? Component.translatable("screen.militarymod.orbit.cooling_hint", clock(cooldownTicks(sel)))
			: Component.translatable("screen.militarymod.orbit.fire_hint", "SAT-" + sel.id());
		if (status != null && Util.getMillis() < statusUntil) {
			g.text(this.font, this.font.plainSubstrByWidth(status.getString(), W - 20), l + 10, sy, statusColor, false);
		} else {
			g.text(this.font, this.font.plainSubstrByWidth(hint.getString(), W - 20), l + 10, sy, 0xFFB0C0D0, false);
		}
		super.extractRenderState(g, mouseX, mouseY, a);
	}

	@Override
	public boolean isPauseScreen() {
		return false;
	}
}
