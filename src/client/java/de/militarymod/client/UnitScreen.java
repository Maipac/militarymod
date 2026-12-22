package de.militarymod.client;

import de.militarymod.network.UnitPayloads;
import de.militarymod.network.UnitPayloads.Action;
import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import java.util.Optional;
import java.util.UUID;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.minecraft.ChatFormatting;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;
import org.jspecify.annotations.Nullable;

/**
 * The menu of the units (key J): the player's units on the left; on the right the chosen one with its soldiers and their
 * posts, who could join, the orders and its base. The server holds all of it; every click is sent there.
 */
public class UnitScreen extends Screen {
	private static final int W = 380;
	private static final int H = 228;
	private static final int LIST_W = 100;
	private static final int ROW = 18;
	private static final int ROWS = 7;
	/** Units listed at once. */
	private static final int UNIT_ROWS = 8;

	private enum Tab { MEMBERS, RECRUIT, ORDERS, BASE }

	/** A list shown instead of the current tab to pick something from. */
	private enum Picker { NONE, POST, CITY, ESCORT }

	/** The tab stays when the menu is closed and opened again. */
	private static Tab tab = Tab.MEMBERS;

	private UnitPayloads.State state;
	private Picker picker = Picker.NONE;
	/** The member a post is picked for. */
	private @Nullable UUID picking;
	private int scroll;
	private int unitScroll;
	private @Nullable EditBox nameBox;
	private String nameDraft = "";
	private @Nullable UUID nameOf;
	/** Disbanding takes two clicks. */
	private boolean reallyDisband;
	private int ticks;
	/** Lines of text of the current page: x, y, colour. */
	private final List<Label> labels = new ArrayList<>();

	private record Label(Component text, int x, int y, int color, int width) {}

	public UnitScreen(UnitPayloads.State state) {
		super(Component.translatable("screen.militarymod.units"));
		this.state = state;
	}

	public void update(UnitPayloads.State next) {
		boolean same = next.selected().equals(state.selected()) && next.units().equals(state.units()) && next.recruits().equals(state.recruits())
			&& next.vehicles().equals(state.vehicles()) && next.cities().equals(state.cities()) && next.aim().equals(state.aim());
		if (!next.selected().equals(state.selected())) {
			picker = Picker.NONE;
			scroll = 0;
			reallyDisband = false;
		}
		state = next;
		if (!same) {
			rebuild();
		}
	}

	private void rebuild() {
		boolean typing = nameBox != null && nameBox.isFocused();
		this.rebuildWidgets();
		if (typing && nameBox != null) {
			this.setFocused(nameBox);
		}
	}

	private int left() {
		return (this.width - W) / 2;
	}

	private int top() {
		return (this.height - H) / 2;
	}

	private UnitPayloads.@Nullable Unit unit() {
		if (state.selected().isEmpty()) {
			return null;
		}
		for (UnitPayloads.Unit u : state.units()) {
			if (u.id().equals(state.selected().get())) {
				return u;
			}
		}
		return null;
	}

	// ------------------------------------------------------------------ sending

	private void send(Action action) {
		send(action, null, null, 0, 0, "");
	}

	private void send(Action action, @Nullable UUID subject, @Nullable UUID vehicle, int x, int z, String text) {
		ClientPlayNetworking.send(new UnitPayloads.Act(action.ordinal(), state.selected(), Optional.ofNullable(subject),
			Optional.ofNullable(vehicle), x, z, text));
	}

	private void select(@Nullable UUID unit) {
		ClientPlayNetworking.send(new UnitPayloads.Act(Action.SELECT.ordinal(), Optional.ofNullable(unit), Optional.empty(), Optional.empty(), 0, 0, ""));
	}

	@Override
	public void tick() {
		if (++ticks % 20 == 0) {
			send(Action.REFRESH);
		}
	}

	@Override
	public boolean isPauseScreen() {
		return false;
	}

	// ------------------------------------------------------------------ widgets

	private Button button(Component text, int x, int y, int w, Runnable onPress) {
		return this.addRenderableWidget(Button.builder(text, b -> onPress.run()).bounds(x, y, w, 16).build());
	}

	private Button button(String key, int x, int y, int w, Runnable onPress) {
		return button(Component.translatable(key), x, y, w, onPress);
	}

	private void label(Component text, int x, int y, int color, int width) {
		labels.add(new Label(text, x, y, color, width));
	}

	@Override
	protected void init() {
		labels.clear();
		nameBox = null;
		int l = left();
		int t = top();
		unitList(l + 6, t + 22);
		UnitPayloads.Unit unit = unit();
		int x = l + LIST_W + 12;
		int w = W - LIST_W - 18;
		if (unit == null) {
			List<Component> help = List.of(
				Component.translatable("screen.militarymod.units.help1"),
				Component.translatable("screen.militarymod.units.help2"),
				Component.translatable("screen.militarymod.units.help3"),
				Component.translatable("screen.militarymod.units.help4"),
				Component.translatable("screen.militarymod.units.help5"));
			for (int i = 0; i < help.size(); i++) {
				label(help.get(i), x, t + 30 + i * 14, 0xFFC0D0E0, w);
			}
			return;
		}
		header(unit, x, t, w);
		switch (tab) {
			case MEMBERS -> {
				if (picker == Picker.POST) {
					posts(unit, x, t + 78, w);
				} else {
					members(unit, x, t + 78, w);
				}
			}
			case RECRUIT -> recruits(x, t + 78, w);
			case ORDERS -> {
				if (picker == Picker.CITY) {
					cities(x, t + 78, w);
				} else if (picker == Picker.ESCORT) {
					escorts(unit, x, t + 78, w);
				} else {
					orders(x, t + 78, w);
				}
			}
			case BASE -> base(unit, x, t + 78, w);
		}
	}

	private void unitList(int x, int y) {
		int count = state.units().size() + 1; // the first line is "no unit"
		unitScroll = Math.max(0, Math.min(unitScroll, count - UNIT_ROWS));
		for (int i = 0; i < UNIT_ROWS && unitScroll + i < count; i++) {
			int index = unitScroll + i - 1;
			UUID id = index < 0 ? null : state.units().get(index).id();
			Component name = index < 0 ? Component.translatable("screen.militarymod.units.none")
				: Component.literal(state.units().get(index).name());
			boolean chosen = Objects.equals(id, state.selected().orElse(null));
			button(chosen ? Component.literal("▶ ").append(name).withStyle(ChatFormatting.AQUA) : name, x, y + i * ROW, LIST_W, () -> select(id));
		}
		button("screen.militarymod.units.new", x, top() + H - 22, LIST_W, () -> send(Action.CREATE));
	}

	private void header(UnitPayloads.Unit unit, int x, int t, int w) {
		if (!unit.id().equals(nameOf)) {
			nameOf = unit.id();
			nameDraft = unit.name();
		}
		nameBox = new EditBox(this.font, x, t + 22, w - 120, 16, Component.translatable("screen.militarymod.units.name"));
		nameBox.setMaxLength(32);
		nameBox.setValue(nameDraft);
		nameBox.setResponder(value -> nameDraft = value);
		this.addRenderableWidget(nameBox);
		button("screen.militarymod.units.rename", x + w - 116, t + 22, 54, () -> send(Action.RENAME, null, null, 0, 0, nameDraft));
		button(Component.translatable(reallyDisband ? "screen.militarymod.units.really" : "screen.militarymod.units.disband")
			.withStyle(ChatFormatting.RED), x + w - 58, t + 22, 58, () -> {
				if (reallyDisband) {
					send(Action.DISBAND);
				}
				reallyDisband = !reallyDisband;
				rebuild();
			});
		long alive = unit.members().stream().filter(m -> m.status() != UnitPayloads.FALLEN).count();
		label(Component.translatable("screen.militarymod.units.status", unit.order(), alive, unit.members().size()), x, t + 43, 0xFFFFE080, w);
		int tw = (w - 6) / 4;
		Tab[] tabs = Tab.values();
		for (int i = 0; i < tabs.length; i++) {
			Tab each = tabs[i];
			Component text = Component.translatable("screen.militarymod.units.tab." + each.name().toLowerCase(java.util.Locale.ROOT));
			Button b = button(text, x + i * (tw + 2), t + 56, tw, () -> {
				tab = each;
				picker = Picker.NONE;
				scroll = 0;
				rebuild();
			});
			b.active = tab != each || picker != Picker.NONE;
		}
	}

	/** Clamps the scroll position of a list of {@code size} entries shown {@code rows} at a time; returns how many to show. */
	private int window(int size, int rows) {
		scroll = Math.max(0, Math.min(scroll, size - rows));
		return Math.min(rows, size - scroll);
	}

	private void more(int size, int rows, int x, int y, int w) {
		if (size > rows) {
			label(Component.translatable("screen.militarymod.units.scroll", scroll + 1, scroll + rows, size), x, y, 0xFF8090A0, w);
		}
	}

	private static Component role(String role) {
		return Component.translatable("entity.militarymod.soldier." + role);
	}

	private static Component post(UnitPayloads.Member m) {
		if (m.vehicle().isEmpty()) {
			return Component.translatable("screen.militarymod.units.post.foot");
		}
		Component vehicle = Component.translatable(m.vehicle());
		return Component.translatable(m.driver() ? "screen.militarymod.units.post.driver" : "screen.militarymod.units.post.seat", vehicle);
	}

	private void members(UnitPayloads.Unit unit, int x, int y, int w) {
		List<UnitPayloads.Member> members = unit.members();
		if (members.isEmpty()) {
			label(Component.translatable("screen.militarymod.units.empty"), x, y + 4, 0xFF8090A0, w);
			label(Component.translatable("screen.militarymod.units.empty2"), x, y + 18, 0xFF8090A0, w);
			return;
		}
		int shown = window(members.size(), ROWS);
		for (int i = 0; i < shown; i++) {
			UnitPayloads.Member m = members.get(scroll + i);
			int ry = y + i * ROW;
			Component line;
			int color;
			if (m.status() == UnitPayloads.FALLEN) {
				line = Component.translatable("screen.militarymod.units.fallen", role(m.role()));
				color = 0xFFFF7070;
			} else {
				line = Component.translatable("screen.militarymod.units.member", role(m.role()), post(m));
				if (m.status() == UnitPayloads.AWAY) {
					line = Component.translatable("screen.militarymod.units.away", line);
					color = 0xFF8090A0;
				} else {
					color = m.health() < 40 ? 0xFFFFA060 : !m.vehicle().isEmpty() && !m.seated() ? 0xFFB0B0C8 : 0xFFFFFFFF;
				}
			}
			label(line, x, ry + 4, color, w - 68);
			if (m.status() != UnitPayloads.FALLEN) {
				button("screen.militarymod.units.post", x + w - 64, ry, 44, () -> {
					send(Action.SHOW, m.id(), null, 0, 0, "");
					picker = Picker.POST;
					picking = m.id();
					scroll = 0;
					rebuild();
				});
			}
			button(Component.literal("✕"), x + w - 18, ry, 18, () -> send(Action.REMOVE, m.id(), null, 0, 0, ""));
		}
		more(members.size(), ROWS, x, y + ROWS * ROW + 4, w);
	}

	private void back(int x, int y, int w) {
		button("gui.back", x + w - 60, y, 60, () -> {
			picker = Picker.NONE;
			scroll = 0;
			rebuild();
		});
	}

	private void posts(UnitPayloads.Unit unit, int x, int y, int w) {
		UnitPayloads.Member member = unit.members().stream().filter(m -> m.id().equals(picking)).findFirst().orElse(null);
		if (member == null) {
			picker = Picker.NONE;
			members(unit, x, y, w);
			return;
		}
		label(Component.translatable("screen.militarymod.units.post_for", role(member.role())), x, y + 4, 0xFF70D0FF, w - 64);
		back(x, y, w);
		int size = state.vehicles().size() + 1;
		int shown = window(size, ROWS - 1);
		for (int i = 0; i < shown; i++) {
			int index = scroll + i - 1;
			int ry = y + (i + 1) * ROW;
			UnitPayloads.Vehicle v = index < 0 ? null : state.vehicles().get(index);
			label(v == null ? Component.translatable("screen.militarymod.units.post.foot")
				: Component.translatable("screen.militarymod.units.vehicle", v.name(), v.distance(), v.taken(), v.seats()), x, ry + 4, 0xFFFFFFFF, w - 64);
			button("screen.militarymod.units.choose", x + w - 60, ry, 60, () -> {
				send(Action.POST, member.id(), v == null ? null : v.id(), 0, 0, "");
				picker = Picker.NONE;
				scroll = 0;
				rebuild();
			});
		}
		more(size, ROWS - 1, x, y + ROWS * ROW + 4, w);
	}

	private void recruits(int x, int y, int w) {
		long free = state.recruits().stream().filter(r -> r.unit().isEmpty()).count();
		Button all = button(Component.translatable("screen.militarymod.units.add_all", free), x, y, w, () -> send(Action.ADD_ALL));
		all.active = free > 0;
		if (state.recruits().isEmpty()) {
			label(Component.translatable("screen.militarymod.units.nobody"), x, y + ROW + 4, 0xFF8090A0, w);
			return;
		}
		int shown = window(state.recruits().size(), ROWS - 1);
		for (int i = 0; i < shown; i++) {
			UnitPayloads.Recruit r = state.recruits().get(scroll + i);
			int ry = y + (i + 1) * ROW;
			label(r.unit().isEmpty() ? Component.translatable("screen.militarymod.units.recruit", role(r.role()), r.distance())
				: Component.translatable("screen.militarymod.units.recruit_other", role(r.role()), r.distance(), r.unit()),
				x, ry + 4, r.unit().isEmpty() ? 0xFFFFFFFF : 0xFFB0B0C8, w - 26);
			button(Component.literal("+"), x + w - 20, ry, 20, () -> send(Action.ADD, r.id(), null, 0, 0, ""));
		}
		more(state.recruits().size(), ROWS - 1, x, y + ROWS * ROW + 4, w);
	}

	private void orders(int x, int y, int w) {
		int half = (w - 4) / 2;
		int right = x + half + 4;
		button("screen.militarymod.units.follow", x, y, half, () -> send(Action.FOLLOW));
		button("screen.militarymod.units.hold", right, y, half, () -> send(Action.HOLD));
		button("screen.militarymod.units.guard", x, y + ROW, half, () -> send(Action.GUARD));
		button("screen.militarymod.units.assault", right, y + ROW, half, () -> send(Action.ASSAULT));
		button("screen.militarymod.units.defend", x, y + 2 * ROW, half, () -> send(Action.DEFEND));
		Button city = button("screen.militarymod.units.cities", right, y + 2 * ROW, half, () -> pick(Picker.CITY));
		city.active = !state.cities().isEmpty();
		button("screen.militarymod.units.mount", x, y + 3 * ROW, half, () -> send(Action.MOUNT));
		button("screen.militarymod.units.dismount", right, y + 3 * ROW, half, () -> send(Action.DISMOUNT));
		button("screen.militarymod.units.escort", x, y + 4 * ROW, half, () -> pick(Picker.ESCORT));
		button("screen.militarymod.units.go_home", right, y + 4 * ROW, half, () -> send(Action.GO_HOME));
		label(state.aim().<Component>map(p -> Component.translatable("screen.militarymod.units.aim", p.getX(), p.getY(), p.getZ()))
			.orElseGet(() -> Component.translatable("screen.militarymod.units.no_aim")), x, y + 5 * ROW + 6, 0xFF90E090, w);
		label(Component.translatable("screen.militarymod.units.aim_hint"), x, y + 6 * ROW + 2, 0xFF8090A0, w);
	}

	private void pick(Picker what) {
		picker = what;
		scroll = 0;
		rebuild();
	}

	private void cities(int x, int y, int w) {
		label(Component.translatable("screen.militarymod.units.which_city"), x, y + 4, 0xFF70D0FF, w - 64);
		back(x, y, w);
		int shown = window(state.cities().size(), ROWS - 1);
		for (int i = 0; i < shown; i++) {
			UnitPayloads.City c = state.cities().get(scroll + i);
			int ry = y + (i + 1) * ROW;
			label(Component.translatable("screen.militarymod.units.city", c.name(), c.distance(), Component.translatable("compass." + c.heading())),
				x, ry + 4, c.enemy() ? 0xFFFF7070 : 0xFFFFFFFF, w - 76);
			button(c.enemy() ? "screen.militarymod.units.conquer" : "screen.militarymod.units.defend_city", x + w - 72, ry, 72, () -> {
				send(Action.CITY, null, null, c.x(), c.z(), "");
				picker = Picker.NONE;
				rebuild();
			});
		}
		more(state.cities().size(), ROWS - 1, x, y + ROWS * ROW + 4, w);
	}

	private void escorts(UnitPayloads.Unit unit, int x, int y, int w) {
		label(Component.translatable("screen.militarymod.units.which_escort"), x, y + 4, 0xFF70D0FF, w - 64);
		back(x, y, w);
		// not the unit's own vehicles
		List<UnitPayloads.Vehicle> vehicles = state.vehicles().stream().filter(v -> !v.aircraft() && !v.own()).toList();
		if (vehicles.isEmpty()) {
			label(Component.translatable("screen.militarymod.units.no_vehicle"), x, y + ROW + 4, 0xFF8090A0, w);
		}
		int shown = window(vehicles.size(), ROWS - 1);
		for (int i = 0; i < shown; i++) {
			UnitPayloads.Vehicle v = vehicles.get(scroll + i);
			int ry = y + (i + 1) * ROW;
			label(Component.translatable("screen.militarymod.units.escort_entry", v.name(), v.distance()), x, ry + 4, 0xFFFFFFFF, w - 76);
			button("screen.militarymod.units.follow_it", x + w - 72, ry, 72, () -> {
				send(Action.ESCORT, null, v.id(), 0, 0, "");
				picker = Picker.NONE;
				rebuild();
			});
		}
		more(vehicles.size(), ROWS - 1, x, y + ROWS * ROW + 4, w);
	}

	private void base(UnitPayloads.Unit unit, int x, int y, int w) {
		label(unit.home().<Component>map(p -> Component.translatable("screen.militarymod.units.home", p.getX(), p.getY(), p.getZ()))
			.orElseGet(() -> Component.translatable("screen.militarymod.units.no_home")), x, y + 4, 0xFFFFFFFF, w);
		int half = (w - 4) / 2;
		button("screen.militarymod.units.set_home", x, y + ROW, half, () -> send(Action.SET_HOME));
		Button go = button("screen.militarymod.units.go_home", x + half + 4, y + ROW, half, () -> send(Action.GO_HOME));
		go.active = unit.home().isPresent();

		// the fallen, counted by kind
		java.util.Map<String, Integer> fallen = new java.util.LinkedHashMap<>();
		for (UnitPayloads.Member m : unit.members()) {
			if (m.status() == UnitPayloads.FALLEN) {
				fallen.merge(m.role(), 1, Integer::sum);
			}
		}
		net.minecraft.network.chat.MutableComponent list = Component.empty();
		fallen.forEach((name, count) -> {
			if (!list.getSiblings().isEmpty()) {
				list.append(", ");
			}
			list.append(count + "× ").append(role(name));
		});
		label(fallen.isEmpty() ? Component.translatable("screen.militarymod.units.none_fallen")
			: Component.translatable("screen.militarymod.units.fallen_list", list), x, y + 2 * ROW + 8, fallen.isEmpty() ? 0xFF90E090 : 0xFFFF9060, w);
		Button reinforce = button("screen.militarymod.units.reinforce", x, y + 3 * ROW + 6, w, () -> send(Action.REINFORCE));
		reinforce.active = !fallen.isEmpty() && unit.atHome();
		label(Component.translatable(!fallen.isEmpty() && !unit.atHome() ? "screen.militarymod.units.not_home" : "screen.militarymod.units.reinforce_hint1"),
			x, y + 4 * ROW + 10, !fallen.isEmpty() && !unit.atHome() ? 0xFFFF9060 : 0xFF8090A0, w);
		label(Component.translatable("screen.militarymod.units.reinforce_hint2"), x, y + 5 * ROW + 6, 0xFF8090A0, w);
	}

	@Override
	public boolean mouseScrolled(double mouseX, double mouseY, double scrollX, double scrollY) {
		int step = scrollY > 0 ? -1 : scrollY < 0 ? 1 : 0;
		if (step == 0) {
			return false;
		}
		if (mouseX < left() + LIST_W + 8) {
			unitScroll += step;
		} else {
			scroll += step;
		}
		rebuild();
		return true;
	}

	// ------------------------------------------------------------------ drawing

	@Override
	public void extractRenderState(GuiGraphicsExtractor g, int mouseX, int mouseY, float a) {
		int l = left();
		int t = top();
		int frame = 0xFF40B0E0;
		g.fill(l, t, l + W, t + H, 0xE0081018);
		g.fill(l, t, l + W, t + 1, frame);
		g.fill(l, t + H - 1, l + W, t + H, frame);
		g.fill(l, t, l + 1, t + H, frame);
		g.fill(l + W - 1, t, l + W, t + H, frame);
		g.fill(l + LIST_W + 9, t + 18, l + LIST_W + 10, t + H - 4, 0x6040B0E0);
		g.centeredText(this.font, this.title, l + W / 2, t + 8, 0xFF70D0FF);
		for (Label line : labels) {
			String text = line.text().getString();
			if (this.font.width(text) > line.width()) {
				text = this.font.plainSubstrByWidth(text, line.width() - this.font.width("…")) + "…";
			}
			g.text(this.font, text, line.x(), line.y(), line.color(), false);
		}
		super.extractRenderState(g, mouseX, mouseY, a);
	}
}
