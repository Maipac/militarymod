package de.militarymod.client;

import com.mojang.blaze3d.platform.InputConstants;
import de.militarymod.MilitaryMod;
import de.militarymod.network.MapPayloads;
import de.militarymod.team.Team;
import de.militarymod.world.Territory;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import java.util.stream.Collectors;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.minecraft.ChatFormatting;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.client.renderer.texture.DynamicTexture;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.player.Player;
import org.jspecify.annotations.Nullable;

/**
 * The map (key M): the whole region with its cities, bases, outposts and harbours in the colours of whoever holds them, and the
 * player's units with their bases. Drag to move, scroll to zoom, click a place for details and to send a unit there.
 */
public class TerritoryScreen extends Screen {
	private static final Identifier IMAGE = MilitaryMod.id("territory_map");
	private static final int SIDE = 150;
	/** Units listed at once. */
	private static final int UNIT_ROWS = 4;
	/** Above this many screen pixels per block every place is named. */
	private static final double NAMES = 0.11;

	/** The ground of the map that is open, once the server has drawn it. */
	private static MapPayloads.@Nullable Ground ground;
	private static @Nullable DynamicTexture texture;
	private static int textureSize;
	/** Set by the key, so that the next answer of the server opens the map. */
	private static boolean awaiting;

	private MapPayloads.State state;
	/** Middle of the view in blocks, and screen pixels per block. */
	private double camX;
	private double camZ;
	private double scale;
	private @Nullable String selected;
	private @Nullable UUID unit;
	private int unitScroll;
	private boolean dragging;
	private double dragged;
	private int ticks;

	private TerritoryScreen(MapPayloads.State state) {
		super(Component.translatable("screen.militarymod.map"));
		this.state = state;
	}

	// ------------------------------------------------------------------ what the server sends

	static void request() {
		awaiting = true;
		ground = null;
		send(MapPayloads.Action.OPEN, "", null);
	}

	static void onGround(MapPayloads.Ground next) {
		if (next.samples().length != next.size() * next.size()) {
			return;
		}
		ground = next;
		if (texture == null || textureSize != next.size()) {
			// registering a new one closes the old one
			texture = new DynamicTexture(() -> "militarymod territory map", next.size(), next.size(), true);
			textureSize = next.size();
			Minecraft.getInstance().getTextureManager().register(IMAGE, texture);
		}
		for (int z = 0; z < textureSize; z++) {
			for (int x = 0; x < textureSize; x++) {
				byte sample = next.samples()[z * textureSize + x];
				// a faint check pattern, so that the land does not look like one flat sheet
				texture.getPixels().setPixel(x, z, ground(sample, ((x >> 1) + (z >> 1) & 1) == 0));
			}
		}
		texture.upload();
	}

	static void onState(Minecraft mc, MapPayloads.State next) {
		if (mc.gui.screen() instanceof TerritoryScreen screen) {
			screen.update(next);
		} else if (awaiting && mc.gui.screen() == null) {
			mc.gui.setScreen(new TerritoryScreen(next));
		}
		awaiting = false;
	}

	private static void send(MapPayloads.Action action, String place, @Nullable UUID unit) {
		ClientPlayNetworking.send(new MapPayloads.Act(action.ordinal(), place, java.util.Optional.ofNullable(unit)));
	}

	private void update(MapPayloads.State next) {
		boolean same = next.places().equals(state.places()) && next.units().equals(state.units()) && next.searching() == state.searching();
		state = next;
		if (!same) {
			this.rebuildWidgets();
		}
	}

	// ------------------------------------------------------------------ the view

	private int mapLeft() {
		return 10;
	}

	private int mapTop() {
		return 10;
	}

	private int mapWidth() {
		return this.width - SIDE - 24;
	}

	private int mapHeight() {
		return this.height - 20;
	}

	private int sideLeft() {
		return this.width - SIDE - 8;
	}

	private boolean onMap(double x, double y) {
		return x >= mapLeft() && x < mapLeft() + mapWidth() && y >= mapTop() && y < mapTop() + mapHeight();
	}

	private int sx(double worldX) {
		return (int) Math.round(mapLeft() + mapWidth() / 2.0 + (worldX - camX) * scale);
	}

	private int sy(double worldZ) {
		return (int) Math.round(mapTop() + mapHeight() / 2.0 + (worldZ - camZ) * scale);
	}

	private double worldX(double screenX) {
		return camX + (screenX - mapLeft() - mapWidth() / 2.0) / scale;
	}

	private double worldZ(double screenY) {
		return camZ + (screenY - mapTop() - mapHeight() / 2.0) / scale;
	}

	/** Half the edge of what the server has drawn. */
	private static int reach() {
		return ground == null ? 4608 : ground.step() * ground.size() / 2;
	}

	private void zoom(double factor, double atX, double atY) {
		double wx = worldX(atX);
		double wz = worldZ(atY);
		double widest = Math.max(mapWidth(), mapHeight()) / (2.0 * reach());
		scale = Mth.clamp(scale * factor, widest, 1.2);
		// the spot under the mouse stays where it is
		camX = wx - (atX - mapLeft() - mapWidth() / 2.0) / scale;
		camZ = wz - (atY - mapTop() - mapHeight() / 2.0) / scale;
		clamp();
	}

	/** Keeps the view on the drawn part of the world. */
	private void clamp() {
		if (ground == null) {
			return;
		}
		double slackX = Math.max(0.0, reach() - mapWidth() / 2.0 / scale);
		double slackZ = Math.max(0.0, reach() - mapHeight() / 2.0 / scale);
		camX = Mth.clamp(camX, ground.x() - slackX, ground.x() + slackX);
		camZ = Mth.clamp(camZ, ground.z() - slackZ, ground.z() + slackZ);
	}

	// ------------------------------------------------------------------ widgets

	private MapPayloads.@Nullable Place place() {
		for (MapPayloads.Place p : state.places()) {
			if (p.id().equals(selected)) {
				return p;
			}
		}
		return null;
	}

	private MapPayloads.@Nullable Unit chosenUnit() {
		for (MapPayloads.Unit u : state.units()) {
			if (u.id().equals(unit)) {
				return u;
			}
		}
		return null;
	}

	@Override
	protected void init() {
		Player player = Minecraft.getInstance().player;
		if (scale == 0.0 && player != null) {
			camX = player.getX();
			camZ = player.getZ();
			scale = Math.min(mapWidth(), mapHeight()) / 2600.0;
		}
		if (chosenUnit() == null) {
			unit = state.units().isEmpty() ? null : state.units().getFirst().id();
		}
		int x = sideLeft();
		int listTop = unitListTop();
		unitScroll = Math.max(0, Math.min(unitScroll, state.units().size() - UNIT_ROWS));
		for (int i = 0; i < UNIT_ROWS && unitScroll + i < state.units().size(); i++) {
			MapPayloads.Unit u = state.units().get(unitScroll + i);
			Component name = Component.literal(u.name() + " (" + u.alive() + ")");
			this.addRenderableWidget(Button.builder(u.id().equals(unit) ? Component.literal("▶ ").append(name).withStyle(ChatFormatting.AQUA)
				: name, b -> {
					unit = u.id();
					u.at().or(u::home).ifPresent(p -> {
						camX = p.getX();
						camZ = p.getZ();
						clamp();
					});
					this.rebuildWidgets();
				}).bounds(x, listTop + i * 18, SIDE, 16).build());
		}
		MapPayloads.Place place = place();
		MapPayloads.Unit chosen = chosenUnit();
		if (place != null && chosen != null) {
			int by = listTop - 52;
			Component send = Component.translatable(place.mine() ? "screen.militarymod.map.defend" : "screen.militarymod.map.take", chosen.name());
			this.addRenderableWidget(Button.builder(send, b -> send(MapPayloads.Action.SEND, place.id(), chosen.id()))
				.bounds(x, by, SIDE, 16).build());
			Button station = Button.builder(Component.translatable("screen.militarymod.map.station"),
				b -> send(MapPayloads.Action.STATION, place.id(), chosen.id())).bounds(x, by + 18, SIDE, 16).build();
			station.active = place.mine();
			this.addRenderableWidget(station);
		}
	}

	private int unitListTop() {
		return this.height - 10 - UNIT_ROWS * 18;
	}

	@Override
	public void tick() {
		if (++ticks % 30 == 0) {
			send(MapPayloads.Action.REFRESH, "", null);
		}
	}

	@Override
	public boolean isPauseScreen() {
		return false;
	}

	// ------------------------------------------------------------------ input

	@Override
	public boolean keyPressed(KeyEvent event) {
		if (MilitaryModClient.mapKey.matches(event)) {
			this.onClose();
			return true;
		}
		return super.keyPressed(event);
	}

	@Override
	public boolean mouseClicked(MouseButtonEvent event, boolean doubleClick) {
		if (onMap(event.x(), event.y()) && event.button() == InputConstants.MOUSE_BUTTON_LEFT) {
			dragging = true;
			dragged = 0.0;
			return true;
		}
		return super.mouseClicked(event, doubleClick);
	}

	@Override
	public boolean mouseDragged(MouseButtonEvent event, double dx, double dy) {
		if (!dragging) {
			return super.mouseDragged(event, dx, dy);
		}
		dragged += Math.abs(dx) + Math.abs(dy);
		camX -= dx / scale;
		camZ -= dy / scale;
		clamp();
		return true;
	}

	@Override
	public boolean mouseReleased(MouseButtonEvent event) {
		if (!dragging) {
			return super.mouseReleased(event);
		}
		dragging = false;
		if (dragged < 4.0) {
			MapPayloads.Place hit = placeAt(event.x(), event.y());
			selected = hit == null ? null : hit.id();
			this.rebuildWidgets();
		}
		return true;
	}

	@Override
	public boolean mouseScrolled(double mouseX, double mouseY, double scrollX, double scrollY) {
		if (scrollY == 0) {
			return false;
		}
		if (onMap(mouseX, mouseY)) {
			zoom(scrollY > 0 ? 1.3 : 1.0 / 1.3, mouseX, mouseY);
		} else {
			unitScroll += scrollY > 0 ? -1 : 1;
			this.rebuildWidgets();
		}
		return true;
	}

	/** The place whose symbol is under the mouse, or else the one whose ground is. */
	private MapPayloads.@Nullable Place placeAt(double x, double y) {
		MapPayloads.Place best = null;
		double nearest = 8.0;
		for (MapPayloads.Place p : state.places()) {
			double d = Math.hypot(sx(p.x()) - x, sy(p.z()) - y);
			if (d < nearest) {
				best = p;
				nearest = d;
			}
		}
		if (best != null) {
			return best;
		}
		double wx = worldX(x);
		double wz = worldZ(y);
		for (MapPayloads.Place p : state.places()) {
			if (wx >= p.x0() && wx <= p.x1() && wz >= p.z0() && wz <= p.z1()) {
				return p;
			}
		}
		return null;
	}

	// ------------------------------------------------------------------ drawing

	private static int ground(byte sample, boolean light) {
		int rgb = switch (sample) {
			case MapPayloads.DEEP -> 0x1C3454;
			case MapPayloads.WATER -> 0x2A4A70;
			case MapPayloads.BEACH -> 0x8C8560;
			// plains, meadow, flowers, forest, birch, taiga, snow, desert, savanna
			case MapPayloads.LAND -> 0x45603A;
			case MapPayloads.LAND + 1 -> 0x4C6A3C;
			case MapPayloads.LAND + 2 -> 0x546A42;
			case MapPayloads.LAND + 3 -> 0x2C4A2C;
			case MapPayloads.LAND + 4 -> 0x3A5634;
			case MapPayloads.LAND + 5 -> 0x2E463A;
			case MapPayloads.LAND + 6 -> 0x8A96A0;
			case MapPayloads.LAND + 7 -> 0x938757;
			case MapPayloads.LAND + 8 -> 0x6E6E3A;
			default -> 0x232A30;
		};
		int add = light ? 0x040404 : 0;
		return 0xFF000000 | rgb + add;
	}

	private static int ownerColor(int owner) {
		Team team = Team.byIndex(owner);
		return 0xFF000000 | (team != null ? team.rgb() : owner == MapPayloads.YOU ? 0xFFFFFF : 0xC8C8C8);
	}

	private static Component ownerName(MapPayloads.Place p) {
		Team team = Team.byIndex(p.owner());
		if (p.mine()) {
			return Component.translatable("screen.militarymod.map.yours").withStyle(ChatFormatting.GREEN);
		}
		return team != null ? Component.translatable("screen.militarymod.map.enemy", team.displayName()).withStyle(ChatFormatting.RED)
			: Component.translatable("screen.militarymod.map.neutral").withStyle(ChatFormatting.GRAY);
	}

	private static Territory.Kind kind(MapPayloads.Place p) {
		Territory.Kind[] kinds = Territory.Kind.values();
		return kinds[Mth.clamp(p.kind(), 0, kinds.length - 1)];
	}

	private static Component kindName(Territory.Kind kind) {
		return Component.translatable("place.militarymod." + kind.key());
	}

	private static final String[] CITY = {"..#....", "..#..#.", ".##..#.", ".##.###", "###.###", "#######", "#######"};
	private static final String[] BASE = {"...#...", "...#...", "#######", ".#####.", "..###..", ".##.##.", "##...##"};
	private static final String[] PLANE = {"...#...", "..###..", ".#####.", "##.#.##", "...#...", "..###..", ".#.#.#."};
	private static final String[] ANCHOR = {"..###..", "...#...", ".#####.", "...#...", "#..#..#", "##.#.##", ".#####."};
	private static final String[] FORT = {"#.#.#.#", "#######", ".#####.", ".#####.", ".##.##.", ".#...#.", "##...##"};
	private static final String[] TENT = {"...#...", "...#...", "..###..", "..###..", ".##.##.", ".#...#.", "##...##"};
	private static final String[] PALM = {".##.##.", "#..#..#", "...#...", "...#...", "...#...", ".#####.", "#######"};
	private static final String[] CROWN = {".......", "#..#..#", "##.#.##", "#######", "#######", ".......", "#######"};

	private static String[] symbol(Territory.Kind kind) {
		return switch (kind) {
			case METROPOLIS, CITY, TOWN -> CITY;
			case BASE -> BASE;
			case AIRBASE, AIRPORT -> PLANE;
			case NAVY, HARBOR -> ANCHOR;
			case FORT -> FORT;
			case OUTPOST -> TENT;
			case ISLAND -> PALM;
			case STRONGHOLD -> CROWN;
		};
	}

	/** A symbol 7 x 7 pixels on a dark badge, its middle at (x, y). */
	private static void symbol(GuiGraphicsExtractor g, Territory.Kind kind, int x, int y, int color, boolean mine) {
		g.fill(x - 5, y - 5, x + 6, y + 6, mine ? 0xFFFFFFFF : 0xFF000000);
		g.fill(x - 4, y - 4, x + 5, y + 5, 0xFF10141A);
		String[] rows = symbol(kind);
		for (int row = 0; row < rows.length; row++) {
			for (int col = 0; col < rows[row].length(); col++) {
				if (rows[row].charAt(col) == '#') {
					g.fill(x - 3 + col, y - 3 + row, x - 2 + col, y - 2 + row, color);
				}
			}
		}
	}

	private void text(GuiGraphicsExtractor g, Component text, int x, int y, int color) {
		g.text(this.font, text, x, y, color, true);
	}

	/** Cut off with "…" where the side panel ends. */
	private void line(GuiGraphicsExtractor g, Component text, int y, int color) {
		String s = text.getString();
		if (this.font.width(s) > SIDE) {
			s = this.font.plainSubstrByWidth(s, SIDE - this.font.width("…")) + "…";
		}
		g.text(this.font, s, sideLeft(), y, color, false);
	}

	@Override
	public void extractRenderState(GuiGraphicsExtractor g, int mouseX, int mouseY, float a) {
		clamp();
		g.fill(4, 4, this.width - 4, this.height - 4, 0xF0080C12);
		int left = mapLeft();
		int top = mapTop();
		int right = left + mapWidth();
		int bottom = top + mapHeight();
		g.fill(left - 1, top - 1, right + 1, bottom + 1, 0xFF40B0E0);
		g.fill(left, top, right, bottom, 0xFF12171D);
		g.enableScissor(left, top, right, bottom);
		drawGround(g);
		drawPlaces(g);
		drawUnits(g);
		drawPlayer(g);
		if (state.searching() || ground == null) {
			text(g, Component.translatable("screen.militarymod.map.loading"), left + 4, top + 4, 0xFFFFE080);
		}
		text(g, Component.literal("N ▲"), right - 24, top + 4, 0xFFFFFFFF);
		drawScale(g, left, bottom);
		MapPayloads.Place hover = onMap(mouseX, mouseY) && !dragging ? placeAt(mouseX, mouseY) : null;
		if (hover != null) {
			Component name = Component.literal(hover.name() + " · ").append(kindName(kind(hover))).append(" · ").append(ownerName(hover));
			int w = this.font.width(name);
			int x = Math.max(left + 2, Math.min(mouseX + 10, right - w - 4));
			int y = Math.max(top + 2, mouseY - 14);
			g.fill(x - 2, y - 2, x + w + 2, y + 10, 0xE0000000);
			text(g, name, x, y, 0xFFFFFFFF);
		}
		g.disableScissor();
		drawSide(g);
		super.extractRenderState(g, mouseX, mouseY, a);
	}

	private void drawGround(GuiGraphicsExtractor g) {
		if (ground == null) {
			return;
		}
		int half = reach();
		g.blit(IMAGE, sx(ground.x() - half), sy(ground.z() - half), sx(ground.x() + half), sy(ground.z() + half), 0.0F, 1.0F, 0.0F, 1.0F);
		int width = Math.max(1, (int) Math.round(11 * scale));
		for (MapPayloads.Road road : ground.roads()) {
			int x0 = sx(road.x0()) - width / 2;
			int y0 = sy(road.z0()) - width / 2;
			g.fill(x0, y0, Math.max(x0 + width, sx(road.x1()) + (width + 1) / 2), Math.max(y0 + width, sy(road.z1()) + (width + 1) / 2),
				0xFF6A6E74);
		}
	}

	private void drawPlaces(GuiGraphicsExtractor g) {
		for (MapPayloads.Place p : state.places()) {
			int x0 = sx(p.x0());
			int y0 = sy(p.z0());
			int x1 = sx(p.x1());
			int y1 = sy(p.z1());
			if (x1 < mapLeft() - 40 || x0 > mapLeft() + mapWidth() + 40 || y1 < mapTop() - 20 || y0 > mapTop() + mapHeight() + 20) {
				continue;
			}
			int color = ownerColor(p.owner());
			boolean chosen = p.id().equals(selected);
			if (x1 - x0 > 8) {
				g.fill(x0, y0, x1, y1, color & 0xFFFFFF | 0x50000000);
				g.outline(x0, y0, x1 - x0, y1 - y0, chosen ? 0xFFFFFF40 : color);
			}
			int x = sx(p.x());
			int y = sy(p.z());
			if (chosen) {
				g.fill(x - 7, y - 7, x + 8, y + 8, 0xFFFFFF40);
			}
			Territory.Kind kind = kind(p);
			// seen from far away, the many outposts are only dots
			if (kind == Territory.Kind.OUTPOST && scale < NAMES / 2 && !chosen) {
				g.fill(x - 2, y - 2, x + 3, y + 3, 0xFF000000);
				g.fill(x - 1, y - 1, x + 2, y + 2, color);
				continue;
			}
			symbol(g, kind, x, y, color, p.mine());
			boolean big = kind == Territory.Kind.METROPOLIS || kind == Territory.Kind.CITY || kind == Territory.Kind.BASE
				|| kind == Territory.Kind.STRONGHOLD;
			if (chosen || scale >= NAMES || big && scale >= NAMES / 2) {
				Component name = Component.literal(p.name());
				text(g, name, x - this.font.width(name) / 2, y + 8, 0xFFFFFFFF);
			}
		}
	}

	private void drawUnits(GuiGraphicsExtractor g) {
		for (MapPayloads.Unit u : state.units()) {
			boolean chosen = u.id().equals(unit);
			if (u.home().isPresent()) {
				BlockPos home = u.home().get();
				int x = sx(home.getX());
				int y = sy(home.getZ());
				// a little flag: the unit is stationed here
				g.fill(x + 6, y - 12, x + 7, y + 1, 0xFFFFFFFF);
				g.fill(x + 7, y - 12, x + 14, y - 7, chosen ? 0xFF40E0FF : 0xFF2890B0);
			}
			if (u.at().isEmpty()) {
				continue;
			}
			int x = sx(u.at().get().getX());
			int y = sy(u.at().get().getZ());
			if (u.target().isPresent()) {
				dots(g, x, y, sx(u.target().get().getX()), sy(u.target().get().getZ()), chosen ? 0xFF40E0FF : 0xA040E0FF);
			}
			// a diamond
			for (int row = -4; row <= 4; row++) {
				int w = 4 - Math.abs(row);
				g.fill(x - w - 1, y + row, x + w + 2, y + row + 1, 0xFF000000);
				g.fill(x - w, y + row, x + w + 1, y + row + 1, chosen ? 0xFF40E0FF : 0xFF2890B0);
			}
			Component name = Component.literal(u.name());
			text(g, name, x - this.font.width(name) / 2, y - 15, 0xFF70E0FF);
		}
	}

	private static void dots(GuiGraphicsExtractor g, int x0, int y0, int x1, int y1, int color) {
		double length = Math.hypot(x1 - x0, y1 - y0);
		for (double d = 6.0; d < Math.min(length, 2000.0); d += 6.0) {
			int x = (int) Math.round(x0 + (x1 - x0) * d / length);
			int y = (int) Math.round(y0 + (y1 - y0) * d / length);
			g.fill(x, y, x + 2, y + 2, color);
		}
	}

	private void drawPlayer(GuiGraphicsExtractor g) {
		Player player = Minecraft.getInstance().player;
		if (player == null) {
			return;
		}
		int x = sx(player.getX());
		int y = sy(player.getZ());
		g.fill(x - 3, y - 3, x + 4, y + 4, 0xFF000000);
		g.fill(x - 2, y - 2, x + 3, y + 3, 0xFFFFE040);
		// where they look
		double yaw = Math.toRadians(player.getYRot());
		for (int d = 4; d <= 9; d++) {
			int px = x + (int) Math.round(-Math.sin(yaw) * d);
			int py = y + (int) Math.round(Math.cos(yaw) * d);
			g.fill(px, py, px + 1, py + 1, 0xFFFFE040);
		}
	}

	private void drawScale(GuiGraphicsExtractor g, int left, int bottom) {
		int blocks = 100;
		for (int step : new int[] {250, 500, 1000, 2000}) {
			if (step * scale <= 90) {
				blocks = step;
			}
		}
		int w = (int) Math.round(blocks * scale);
		g.fill(left + 6, bottom - 7, left + 6 + w, bottom - 5, 0xFFFFFFFF);
		text(g, Component.literal(blocks + " m"), left + 6, bottom - 18, 0xFFFFFFFF);
	}

	private void drawSide(GuiGraphicsExtractor g) {
		int y = mapTop();
		line(g, this.title, y, 0xFF70D0FF);
		long cities = state.places().stream().filter(p -> p.mine() && kind(p).city()).count();
		long military = state.places().stream().filter(p -> p.mine() && military(kind(p))).count();
		long other = state.places().stream().filter(p -> p.mine() && !kind(p).city() && !military(kind(p))).count();
		line(g, Component.translatable("screen.militarymod.map.held"), y + 14, 0xFF8090A0);
		line(g, Component.translatable("screen.militarymod.map.held_count", cities, military, other), y + 24, 0xFF90E090);
		long taken = state.places().stream().filter(p -> p.mine() && p.taken()).count();
		line(g, Component.translatable("screen.militarymod.map.taken_count", taken), y + 34, 0xFF90E090);
		int top = y + 50;
		int listTop = unitListTop();
		MapPayloads.Place place = place();
		if (place == null) {
			legend(g, top, listTop - 16);
		} else {
			details(g, place, top, listTop - (chosenUnit() == null ? 16 : 56));
		}
		line(g, Component.translatable(state.units().isEmpty() ? "screen.militarymod.map.no_units" : "screen.militarymod.map.units"),
			listTop - 12, 0xFF70D0FF);
	}

	private static boolean military(Territory.Kind kind) {
		return kind == Territory.Kind.BASE || kind == Territory.Kind.AIRBASE || kind == Territory.Kind.NAVY || kind == Territory.Kind.FORT
			|| kind == Territory.Kind.OUTPOST || kind == Territory.Kind.STRONGHOLD;
	}

	private void legend(GuiGraphicsExtractor g, int top, int bottom) {
		int x = sideLeft();
		Territory.Kind[] shown = {Territory.Kind.STRONGHOLD, Territory.Kind.CITY, Territory.Kind.BASE, Territory.Kind.AIRBASE,
			Territory.Kind.NAVY, Territory.Kind.FORT, Territory.Kind.OUTPOST, Territory.Kind.ISLAND};
		String[] keys = {"stronghold", "city", "base", "air", "sea", "fort", "outpost", "island"};
		int y = top;
		for (int i = 0; i < shown.length && y + 12 <= bottom; i++, y += 13) {
			symbol(g, shown[i], x + 5, y + 4, 0xFFC8C8C8, false);
			g.text(this.font, Component.translatable("screen.militarymod.map.legend." + keys[i]), x + 15, y, 0xFFC0D0E0, false);
		}
		if (y + 12 <= bottom) {
			line(g, Component.translatable("screen.militarymod.map.hint"), y + 2, 0xFF8090A0);
		}
	}

	private void details(GuiGraphicsExtractor g, MapPayloads.Place p, int top, int bottom) {
		List<Component> lines = new ArrayList<>();
		lines.add(Component.literal(p.name()).withStyle(ChatFormatting.BOLD));
		lines.add(kindName(kind(p)));
		lines.add(ownerName(p));
		if (!p.mine()) {
			lines.add(Component.translatable("screen.militarymod.map.tax", de.militarymod.economy.Economy.tax(kind(p))).withStyle(ChatFormatting.GOLD));
		}
		Player player = Minecraft.getInstance().player;
		if (player != null) {
			int dx = p.x() - player.getBlockX();
			int dz = p.z() - player.getBlockZ();
			// compass: 0 north, going clockwise in eighths
			int heading = Math.floorMod((int) Math.round(Math.atan2(dx, -dz) / (Math.PI / 4.0)), 8);
			lines.add(Component.translatable("screen.militarymod.map.away", (int) Math.hypot(dx, dz),
				Component.translatable("compass." + heading)));
		}
		lines.add(Component.literal("x " + p.x() + "  z " + p.z()));
		String stationed = names(p, true);
		if (!stationed.isEmpty()) {
			lines.add(Component.translatable("screen.militarymod.map.stationed", stationed).withStyle(ChatFormatting.AQUA));
		}
		String here = names(p, false);
		if (!here.isEmpty()) {
			lines.add(Component.translatable("screen.militarymod.map.here", here).withStyle(ChatFormatting.AQUA));
		}
		int y = top;
		for (Component text : lines) {
			if (y + 9 > bottom) {
				break;
			}
			line(g, text, y, 0xFFFFFFFF);
			y += 11;
		}
	}

	/** The units stationed at the place, or standing on it. */
	private String names(MapPayloads.Place p, boolean home) {
		return state.units().stream().filter(u -> (home ? u.home() : u.at()).filter(at -> at.getX() >= p.x0() - 32 && at.getX() <= p.x1() + 32
			&& at.getZ() >= p.z0() - 32 && at.getZ() <= p.z1() + 32).isPresent()).map(MapPayloads.Unit::name).collect(Collectors.joining(", "));
	}
}
