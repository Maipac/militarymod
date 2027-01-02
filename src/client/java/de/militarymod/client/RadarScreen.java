package de.militarymod.client;

import com.mojang.blaze3d.platform.InputConstants;
import de.militarymod.block.RadarStationBlockEntity;
import de.militarymod.network.ModNetworking;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.util.Mth;

/** Live radar scope of a radar station; refreshes once a second. */
public class RadarScreen extends Screen {
	private static final int PANEL_W = 150;
	private BlockPos pos;
	private final int entityId;
	private List<ModNetworking.RadarContact> contacts;
	private float orbitDx;
	private float orbitDz;
	private float orbitRadius;
	/** Radius of the picture in blocks (the radar station's, or the long-range radar's). */
	private int range = RadarStationBlockEntity.RANGE;
	private int ticks;
	/** Contact or point picked on the scope, relative to the radar; null when nothing is picked. */
	private @org.jspecify.annotations.Nullable Pick pick;
	private Button storeButton;

	/** {@code y} is the height of the contact, {@code ground} says to aim at the ground below it (flying contacts, bare points). */
	private record Pick(float dx, float dz, int y, boolean ground, Component label) {}

	public RadarScreen(ModNetworking.RadarDataPayload data) {
		super(Component.translatable("screen.militarymod.radar"));
		this.entityId = data.entityId();
		update(data);
	}

	/** Whether a radar update belongs to this screen (same station, or same gunship). */
	public boolean matches(ModNetworking.RadarDataPayload data) {
		return entityId >= 0 ? data.entityId() == entityId : data.entityId() < 0 && data.pos().equals(pos);
	}

	public void update(ModNetworking.RadarDataPayload data) {
		this.pos = data.pos();
		this.contacts = data.contacts();
		this.orbitDx = data.orbitDx();
		this.orbitDz = data.orbitDz();
		this.orbitRadius = data.orbitRadius();
		this.range = Math.max(16, data.range());
	}

	/** The gunship's scope (orbit marker and click to set the orbit); the command vehicle shows a plain radar picture. */
	private boolean gunship() {
		return entityId >= 0 && orbitRadius > 0.0F;
	}

	@Override
	public boolean mouseClicked(net.minecraft.client.input.MouseButtonEvent event, boolean doubleClick) {
		if (gunship()) {
			int size = scopeSize();
			int cx = scopeLeft() + size / 2;
			int cy = scopeTop() + size / 2;
			int radius = size / 2 - 2;
			double dx = event.x() - cx;
			double dy = event.y() - cy;
			if (dx * dx + dy * dy <= radius * radius) {
				// new orbit centre for the autopilot
				int x = pos.getX() + (int) Math.round(dx / radius * range);
				int z = pos.getZ() + (int) Math.round(dy / radius * range);
				ClientPlayNetworking.send(new ModNetworking.GunshipOrbitPayload(entityId, x, z));
				ClientPlayNetworking.send(new ModNetworking.RadarRequestPayload(pos, entityId));
				net.minecraft.client.Minecraft.getInstance().getSoundManager().play(
					net.minecraft.client.resources.sounds.SimpleSoundInstance.forUI(net.minecraft.sounds.SoundEvents.UI_BUTTON_CLICK, 1.4F));
				return true;
			}
		}
		if (!gunship() && event.button() == InputConstants.MOUSE_BUTTON_LEFT) {
			int size = scopeSize();
			int cx = scopeLeft() + size / 2;
			int cy = scopeTop() + size / 2;
			int radius = size / 2 - 2;
			double dx = event.x() - cx;
			double dy = event.y() - cy;
			if (dx * dx + dy * dy <= radius * radius) {
				pickAt(event.x(), event.y(), cx, cy, radius);
				net.minecraft.client.Minecraft.getInstance().getSoundManager().play(
					net.minecraft.client.resources.sounds.SimpleSoundInstance.forUI(net.minecraft.sounds.SoundEvents.UI_BUTTON_CLICK, 1.2F));
				return true;
			}
		}
		return super.mouseClicked(event, doubleClick);
	}

	/** The contact nearest to the click (within a few pixels), otherwise the point on the ground under the click. */
	private void pickAt(double mx, double my, int cx, int cy, int radius) {
		ModNetworking.RadarContact best = null;
		double bestDist = 36.0;
		for (ModNetworking.RadarContact c : contacts) {
			double px = cx + c.dx() / range * radius;
			double pz = cy + c.dz() / range * radius;
			double d = (mx - px) * (mx - px) + (my - pz) * (my - pz);
			// what is drawn on top wins when the click is on it: soldiers stand closer to a tower than one pixel
			double score = ContactStyle.layer(c) > 0 && d <= 12.0 ? d - 12.0 * ContactStyle.layer(c) : d;
			if (d <= 36.0 && score <= bestDist) {
				bestDist = score;
				best = c;
			}
		}
		if (best != null) {
			boolean flying = best.type() == RadarStationBlockEntity.TYPE_AIRCRAFT || best.type() == RadarStationBlockEntity.TYPE_MISSILE
				|| best.type() == RadarStationBlockEntity.TYPE_ROCKET;
			pick = new Pick(best.dx(), best.dz(), best.y(), flying, ContactStyle.name(best));
		} else {
			float dx = (float) ((mx - cx) / radius * range);
			float dz = (float) ((my - cy) / radius * range);
			pick = new Pick(dx, dz, Integer.MIN_VALUE, true, Component.translatable("screen.militarymod.radar.point"));
		}
		TransferStatus.clear();
	}

	private void store() {
		if (pick == null) {
			return;
		}
		// the radar sits at the middle of its block; contact offsets are relative to that
		int x = Mth.floor(pos.getX() + 0.5 + pick.dx());
		int z = Mth.floor(pos.getZ() + 0.5 + pick.dz());
		ClientPlayNetworking.send(new ModNetworking.RadarStorePayload(pos, entityId, x, pick.y(), z, pick.ground()));
	}

	private int scopeSize() {
		return Math.max(100, Math.min(this.height - 40, this.width - PANEL_W - 40));
	}

	private int scopeLeft() {
		return (this.width - scopeSize() - PANEL_W - 12) / 2;
	}

	private int scopeTop() {
		return (this.height - scopeSize()) / 2 + 6;
	}

	@Override
	protected void init() {
		int l = scopeLeft() + scopeSize() + 12;
		this.addRenderableWidget(Button.builder(Component.translatable("gui.done"), b -> this.onClose())
			.bounds(l, scopeTop() + scopeSize() - 20, PANEL_W, 20).build());
		if (!gunship()) {
			storeButton = this.addRenderableWidget(Button.builder(Component.translatable("screen.militarymod.radar.store"), b -> store())
				.bounds(l, scopeTop() + scopeSize() - 44, PANEL_W, 20).build());
		}
	}

	@Override
	public void tick() {
		if (++ticks % 20 == 0) {
			ClientPlayNetworking.send(new ModNetworking.RadarRequestPayload(pos, entityId));
		}
	}

	@Override
	public void extractRenderState(GuiGraphicsExtractor g, int mouseX, int mouseY, float a) {
		int size = scopeSize();
		int left = scopeLeft();
		int top = scopeTop();
		int cx = left + size / 2;
		int cy = top + size / 2;
		int radius = size / 2 - 2;
		float time = ticks + a;
		boolean missile = contacts.stream().anyMatch(c -> c.type() == RadarStationBlockEntity.TYPE_MISSILE);

		// scope background
		g.fill(left - 4, top - 18, left + size + 4 + 12 + PANEL_W + 4, top + size + 4, 0xE0081008);
		for (int y = -radius; y <= radius; y++) {
			int w = (int) Math.sqrt(radius * radius - y * y);
			g.fill(cx - w, cy + y, cx + w + 1, cy + y + 1, 0xFF041A08);
		}
		// range rings and cross
		for (int ring = 1; ring <= 3; ring++) {
			circle(g, cx, cy, radius * ring / 3, 0xFF1F6A2A);
			// the distance of every ring, just right of the middle line
			g.text(this.font, Integer.toString(range * ring / 3), cx + radius * ring / 3 - this.font.width(Integer.toString(range * ring / 3)) - 1, cy + 2, 0xFF2F9A3C, false);
		}
		g.fill(cx - radius, cy, cx + radius + 1, cy + 1, 0xFF15501F);
		g.fill(cx, cy - radius, cx + 1, cy + radius + 1, 0xFF15501F);
		// sweep with a fading trail
		float sweep = time * 6.0F;
		for (int i = 0; i < 14; i++) {
			int alpha = 200 - i * 14;
			line(g, cx, cy, sweep - i * 2.0F, radius, (alpha << 24) | 0x40FF60);
		}
		// contacts
		List<ModNetworking.RadarContact> hovered = new ArrayList<>();
		for (ModNetworking.RadarContact c : ContactStyle.layered(contacts)) {
			int px = cx + Math.round(c.dx() / range * radius);
			int pz = cy + Math.round(c.dz() / range * radius);
			int color = ContactStyle.color(c.type());
			if (!Float.isNaN(c.tx())) {
				// predicted impact point of an incoming missile
				int ix = cx + Math.round(Mth.clamp(c.tx() / range, -1.0F, 1.0F) * radius);
				int iz = cy + Math.round(Mth.clamp(c.tz() / range, -1.0F, 1.0F) * radius);
				dashed(g, px, pz, ix, iz, 0xC0FF3030);
				g.fill(ix - 3, iz, ix + 4, iz + 1, 0xFFFF3030);
				g.fill(ix, iz - 3, ix + 1, iz + 4, 0xFFFF3030);
			}
			double vlen = Math.sqrt(c.vx() * c.vx() + c.vz() * c.vz());
			if (vlen > 0.02) {
				int vx = px + (int) Math.round(c.vx() * 20.0 / range * radius * 3.0);
				int vz = pz + (int) Math.round(c.vz() * 20.0 / range * radius * 3.0);
				dashed(g, px, pz, vx, vz, (color & 0x00FFFFFF) | 0x90000000);
			}
			boolean blink = c.type() == RadarStationBlockEntity.TYPE_MISSILE && ((int) time / 5) % 2 == 0;
			int s = c.type() == RadarStationBlockEntity.TYPE_HOSTILE ? 1 : c.type() == RadarStationBlockEntity.TYPE_SHIP ? 3 : 2;
			if (ContactStyle.isTower(c.type())) {
				ContactStyle.towerIcon(g, px, pz, color);
			} else {
				g.fill(px - s, pz - s, px + s + 1, pz + s + 1, blink ? 0xFFFFFFFF : color);
			}
			if (ContactStyle.labelled(c)) {
				g.text(this.font, ContactStyle.name(c), px + 4, pz - 4, color, false);
			}
			if (Math.abs(mouseX - px) <= 3 && Math.abs(mouseY - pz) <= 3) {
				hovered.add(c);
			}
		}
		if (pick != null) {
			int sx = cx + Math.round(pick.dx() / range * radius);
			int sz = cy + Math.round(pick.dz() / range * radius);
			int sel = 0xFFFFE040;
			g.fill(sx - 5, sz - 5, sx - 2, sz - 4, sel);
			g.fill(sx + 3, sz - 5, sx + 6, sz - 4, sel);
			g.fill(sx - 5, sz + 4, sx - 2, sz + 5, sel);
			g.fill(sx + 3, sz + 4, sx + 6, sz + 5, sel);
			g.fill(sx - 5, sz - 5, sx - 4, sz - 2, sel);
			g.fill(sx - 5, sz + 3, sx - 4, sz + 6, sel);
			g.fill(sx + 5, sz - 5, sx + 6, sz - 2, sel);
			g.fill(sx + 5, sz + 3, sx + 6, sz + 6, sel);
		}
		if (gunship() && !Float.isNaN(orbitDx)) {
			// autopilot orbit
			int ox = cx + Math.round(orbitDx / range * radius);
			int oz = cy + Math.round(orbitDz / range * radius);
			circle(g, ox, oz, Math.max(2, Math.round(orbitRadius / range * radius)), 0xFF40C0FF);
			g.fill(ox - 3, oz - 3, ox + 4, oz - 2, 0xFF40C0FF);
			g.fill(ox - 3, oz + 3, ox + 4, oz + 4, 0xFF40C0FF);
			g.fill(ox - 3, oz - 3, ox - 2, oz + 4, 0xFF40C0FF);
			g.fill(ox + 3, oz - 3, ox + 4, oz + 4, 0xFF40C0FF);
		}
		g.fill(cx - 1, cy - 1, cx + 2, cy + 2, 0xFFFFFFFF);
		g.text(this.font, "N", cx + 3, top + 4, 0xFF60FF60, false);

		// title
		g.text(this.font, Component.translatable(gunship() ? "screen.militarymod.radar.gunship_title" : range > RadarStationBlockEntity.RANGE
			? "screen.militarymod.radar.long_title" : "screen.militarymod.radar.title",
			pos.getX(), pos.getY(), pos.getZ()), left, top - 14, 0xFF60FF60, false);

		// side panel: alarm, legend, contact list
		int l = left + size + 12;
		int y = top;
		if (missile) {
			int c = ((int) time / 6) % 2 == 0 ? 0xFFFF3030 : 0xFFFFFFFF;
			g.text(this.font, Component.translatable("screen.militarymod.radar.alarm"), l, y, c, false);
		} else {
			g.text(this.font, Component.translatable("screen.militarymod.radar.clear"), l, y, 0xFF60FF60, false);
		}
		y += 12;
		g.text(this.font, Component.translatable("screen.militarymod.radar.range", range, contacts.size()), l, y, 0xFFB0D0B0, false);
		y += 14;
		for (int type = 0; type <= RadarStationBlockEntity.TYPE_SHIP; type++) {
			g.fill(l, y + 2, l + 5, y + 7, ContactStyle.color(type));
			g.text(this.font, ContactStyle.typeName(type), l + 9, y, 0xFFB0D0B0, false);
			y += 9;
		}
		ContactStyle.towerIcon(g, l + 2, y + 4, ContactStyle.color(RadarStationBlockEntity.TYPE_TOWER));
		ContactStyle.towerIcon(g, l + 10, y + 4, ContactStyle.color(RadarStationBlockEntity.TYPE_OWN_TOWER));
		g.text(this.font, Component.translatable("screen.militarymod.radar.type.tower"), l + 17, y, 0xFFB0D0B0, false);
		y += 15;
		List<ModNetworking.RadarContact> sorted = new ArrayList<>(contacts);
		// towers rank with the vehicles, so a crowd of monsters does not push them off the list
		sorted.sort(Comparator.comparingInt((ModNetworking.RadarContact c) -> ContactStyle.isTower(c.type()) ? RadarStationBlockEntity.TYPE_VEHICLE : c.type())
			.thenComparingDouble(c -> c.dx() * c.dx() + c.dz() * c.dz()));
		if (gunship()) {
			for (var hintLine : this.font.split(Component.translatable("screen.militarymod.radar.orbit_hint"), PANEL_W)) {
				g.text(this.font, hintLine, l, y, 0xFF40C0FF, false);
				y += 10;
			}
			y += 4;
		}
		int listEnd = top + size - (gunship() ? 26 : 114);
		int maxLines = Math.max(0, (listEnd - y) / 10);
		// one line for every kind of thing, with the number of them and the nearest one
		Map<String, List<ModNetworking.RadarContact>> kinds = new LinkedHashMap<>();
		for (ModNetworking.RadarContact c : sorted) {
			kinds.computeIfAbsent(c.type() + c.label(), k -> new ArrayList<>()).add(c);
		}
		int lines = 0;
		for (List<ModNetworking.RadarContact> same : kinds.values()) {
			if (lines++ >= maxLines) {
				break;
			}
			ModNetworking.RadarContact c = same.get(0);
			int dist = (int) Math.sqrt(c.dx() * c.dx() + c.dz() * c.dz());
			boolean flying = c.type() == RadarStationBlockEntity.TYPE_AIRCRAFT || c.type() == RadarStationBlockEntity.TYPE_MISSILE;
			Component line = Component.empty().append(ContactStyle.name(c)).append((same.size() > 1 ? " ×" + same.size() : "")
				+ " " + dist + "m " + ContactStyle.compass(c.dx(), c.dz()) + (flying && same.size() == 1 ? " Y" + c.y() : ""));
			g.text(this.font, this.font.plainSubstrByWidth(line.getString(), PANEL_W), l, y, ContactStyle.color(c.type()), false);
			y += 10;
		}
		if (!gunship()) {
			// picked target, answer of the server, hint
			int py = top + size - 108;
			if (pick != null) {
				int px = pos.getX() + Math.round(pick.dx());
				int pz = pos.getZ() + Math.round(pick.dz());
				Component line = Component.translatable("screen.militarymod.radar.picked", pick.label(), px, pz);
				for (var part : this.font.split(line, PANEL_W)) {
					g.text(this.font, part, l, py, 0xFFFFE040, false);
					py += 10;
				}
			} else {
				for (var part : this.font.split(Component.translatable("screen.militarymod.radar.pick_hint"), PANEL_W)) {
					g.text(this.font, part, l, py, 0xFF90B090, false);
					py += 10;
				}
			}
			// answer of the server, right above the button (an open screen covers the action bar)
			int sy = top + size - 76;
			for (var part : TransferStatus.lines(this.font, PANEL_W)) {
				if (sy > top + size - 56) { // three lines at most
					break;
				}
				g.text(this.font, part, l, sy, TransferStatus.color(), false);
				sy += 10;
			}
			storeButton.active = pick != null;
		}
		super.extractRenderState(g, mouseX, mouseY, a);

		if (!hovered.isEmpty()) {
			// the one drawn on top
			ModNetworking.RadarContact c = hovered.get(hovered.size() - 1);
			int dist = (int) Math.sqrt(c.dx() * c.dx() + c.dz() * c.dz());
			g.setTooltipForNextFrame(Component.translatable("screen.militarymod.radar.tooltip", ContactStyle.name(c), dist,
				ContactStyle.compass(c.dx(), c.dz()), c.y(), (int) Math.round(Math.sqrt(c.vx() * c.vx() + c.vz() * c.vz()) * 72.0)), mouseX, mouseY);
		}
	}

	private static void circle(GuiGraphicsExtractor g, int cx, int cy, int r, int color) {
		int steps = Math.max(24, r * 3);
		for (int i = 0; i < steps; i++) {
			double t = i * Math.PI * 2 / steps;
			int x = cx + (int) Math.round(Math.cos(t) * r);
			int y = cy + (int) Math.round(Math.sin(t) * r);
			g.fill(x, y, x + 1, y + 1, color);
		}
	}

	private static void line(GuiGraphicsExtractor g, int cx, int cy, float angleDeg, int length, int color) {
		double t = Math.toRadians(angleDeg - 90.0);
		double dx = Math.cos(t);
		double dy = Math.sin(t);
		for (int i = 2; i < length; i += 1) {
			int x = cx + (int) Math.round(dx * i);
			int y = cy + (int) Math.round(dy * i);
			g.fill(x, y, x + 1, y + 1, color);
		}
	}

	private static void dashed(GuiGraphicsExtractor g, int x0, int y0, int x1, int y1, int color) {
		int n = Math.max(Math.abs(x1 - x0), Math.abs(y1 - y0));
		for (int i = 0; i <= n; i++) {
			if ((i / 2) % 2 == 1) {
				continue;
			}
			int x = x0 + (n == 0 ? 0 : (x1 - x0) * i / n);
			int y = y0 + (n == 0 ? 0 : (y1 - y0) * i / n);
			g.fill(x, y, x + 1, y + 1, color);
		}
	}

	@Override
	public boolean isPauseScreen() {
		return false;
	}
}
