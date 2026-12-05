package de.militarymod.client;

import de.militarymod.block.RadarStationBlockEntity;
import de.militarymod.network.ModNetworking;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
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
	private final BlockPos pos;
	private List<ModNetworking.RadarContact> contacts;
	private int ticks;

	public RadarScreen(ModNetworking.RadarDataPayload data) {
		super(Component.translatable("screen.militarymod.radar"));
		this.pos = data.pos();
		this.contacts = data.contacts();
	}

	public BlockPos pos() {
		return pos;
	}

	public void update(ModNetworking.RadarDataPayload data) {
		this.contacts = data.contacts();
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
	}

	@Override
	public void tick() {
		if (++ticks % 20 == 0) {
			ClientPlayNetworking.send(new ModNetworking.RadarRequestPayload(pos));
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
		for (ModNetworking.RadarContact c : contacts) {
			int px = cx + Math.round(c.dx() / RadarStationBlockEntity.RANGE * radius);
			int pz = cy + Math.round(c.dz() / RadarStationBlockEntity.RANGE * radius);
			int color = ContactStyle.color(c.type());
			if (!Float.isNaN(c.tx())) {
				// predicted impact point of an incoming missile
				int ix = cx + Math.round(Mth.clamp(c.tx() / RadarStationBlockEntity.RANGE, -1.0F, 1.0F) * radius);
				int iz = cy + Math.round(Mth.clamp(c.tz() / RadarStationBlockEntity.RANGE, -1.0F, 1.0F) * radius);
				dashed(g, px, pz, ix, iz, 0xC0FF3030);
				g.fill(ix - 3, iz, ix + 4, iz + 1, 0xFFFF3030);
				g.fill(ix, iz - 3, ix + 1, iz + 4, 0xFFFF3030);
			}
			double vlen = Math.sqrt(c.vx() * c.vx() + c.vz() * c.vz());
			if (vlen > 0.02) {
				int vx = px + (int) Math.round(c.vx() * 20.0 / RadarStationBlockEntity.RANGE * radius * 3.0);
				int vz = pz + (int) Math.round(c.vz() * 20.0 / RadarStationBlockEntity.RANGE * radius * 3.0);
				dashed(g, px, pz, vx, vz, (color & 0x00FFFFFF) | 0x90000000);
			}
			boolean blink = c.type() == RadarStationBlockEntity.TYPE_MISSILE && ((int) time / 5) % 2 == 0;
			int s = c.type() == RadarStationBlockEntity.TYPE_HOSTILE ? 1 : 2;
			g.fill(px - s, pz - s, px + s + 1, pz + s + 1, blink ? 0xFFFFFFFF : color);
			if (c.type() == RadarStationBlockEntity.TYPE_PLAYER || c.type() == RadarStationBlockEntity.TYPE_AIRCRAFT) {
				g.text(this.font, ContactStyle.name(c), px + 4, pz - 4, color, false);
			}
			if (Math.abs(mouseX - px) <= 3 && Math.abs(mouseY - pz) <= 3) {
				hovered.add(c);
			}
		}
		g.fill(cx - 1, cy - 1, cx + 2, cy + 2, 0xFFFFFFFF);
		g.text(this.font, "N", cx - 2, top - 10, 0xFF60FF60, false);

		// title
		g.text(this.font, Component.translatable("screen.militarymod.radar.title", pos.getX(), pos.getY(), pos.getZ()), left, top - 14, 0xFF60FF60, false);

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
		g.text(this.font, Component.translatable("screen.militarymod.radar.range", RadarStationBlockEntity.RANGE, contacts.size()), l, y, 0xFFB0D0B0, false);
		y += 14;
		for (int type = 0; type <= RadarStationBlockEntity.TYPE_HOSTILE; type++) {
			g.fill(l, y + 2, l + 5, y + 7, ContactStyle.color(type));
			g.text(this.font, ContactStyle.typeName(type), l + 9, y, 0xFFB0D0B0, false);
			y += 10;
		}
		y += 6;
		List<ModNetworking.RadarContact> sorted = new ArrayList<>(contacts);
		sorted.sort(Comparator.comparingInt(ModNetworking.RadarContact::type).thenComparingDouble(c -> c.dx() * c.dx() + c.dz() * c.dz()));
		int maxLines = Math.max(0, (top + size - 26 - y) / 10);
		for (int i = 0; i < Math.min(maxLines, sorted.size()); i++) {
			ModNetworking.RadarContact c = sorted.get(i);
			int dist = (int) Math.sqrt(c.dx() * c.dx() + c.dz() * c.dz());
			Component line = Component.empty().append(ContactStyle.name(c)).append(" " + dist + "m " + ContactStyle.compass(c.dx(), c.dz()) + " Y" + c.y());
			g.text(this.font, this.font.plainSubstrByWidth(line.getString(), PANEL_W), l, y, ContactStyle.color(c.type()), false);
			y += 10;
		}
		super.extractRenderState(g, mouseX, mouseY, a);

		if (!hovered.isEmpty()) {
			ModNetworking.RadarContact c = hovered.get(0);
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
