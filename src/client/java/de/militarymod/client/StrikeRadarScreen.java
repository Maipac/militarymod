package de.militarymod.client;

import com.mojang.blaze3d.platform.InputConstants;
import de.militarymod.block.RadarStationBlockEntity;
import de.militarymod.entity.FighterJetEntity;
import de.militarymod.entity.SpyPlaneEntity;
import de.militarymod.entity.StrikeJetEntity;
import de.militarymod.network.ModNetworking;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.network.chat.Component;
import net.minecraft.util.Mth;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.phys.Vec3;
import org.jspecify.annotations.Nullable;

/**
 * Ground-mapping radar of the strike fighter: terrain, contacts, radar emitters (SAM sites!) and the target marks.
 * Left click marks a contact, an emitter or a point on the ground; right click removes a mark.
 */
public class StrikeRadarScreen extends Screen {
	private static final int PANEL_W = 160;
	private final double range;
	private final boolean spy;
	private int ticks;

	public StrikeRadarScreen(FighterJetEntity jet) {
		super(Component.translatable(jet instanceof SpyPlaneEntity ? "screen.militarymod.spy_radar" : "screen.militarymod.strike_radar"));
		this.range = StrikeRadar.range(jet);
		this.spy = jet instanceof SpyPlaneEntity;
	}

	private int size() {
		return Math.max(100, Math.min(this.height - 40, this.width - PANEL_W - 40));
	}

	private int left() {
		return (this.width - size() - PANEL_W - 12) / 2;
	}

	private int top() {
		return (this.height - size()) / 2 + 6;
	}

	private @Nullable FighterJetEntity jet() {
		Minecraft mc = Minecraft.getInstance();
		return mc.player != null && mc.player.getVehicle() instanceof FighterJetEntity j && StrikeRadar.isRadarJet(j) ? j : null;
	}

	/** Centre of the picture: the map's centre once it is built, else the jet. */
	private double viewX() {
		FighterJetEntity j = jet();
		return RadarMap.ready ? RadarMap.cx : j != null ? j.getX() : 0.0;
	}

	private double viewZ() {
		FighterJetEntity j = jet();
		return RadarMap.ready ? RadarMap.cz : j != null ? j.getZ() : 0.0;
	}

	private int sx(double x) {
		return left() + (int) Math.round((x - viewX() + range) / (2.0 * range) * size());
	}

	private int sy(double z) {
		return top() + (int) Math.round((z - viewZ() + range) / (2.0 * range) * size());
	}

	private boolean inside(int x, int y) {
		return x >= left() && x < left() + size() && y >= top() && y < top() + size();
	}

	@Override
	protected void init() {
		int l = left() + size() + 12;
		int bottom = top() + size();
		Minecraft mc = Minecraft.getInstance();
		if (spy) {
			this.addRenderableWidget(Button.builder(Component.translatable("screen.militarymod.spy_radar.designate"), b -> {
				FighterJetEntity j = jet();
				if (j != null && !StrikeRadar.marks.isEmpty()) {
					StrikeRadar.designateSelected(mc, j);
				}
			}).bounds(l, bottom - 64, PANEL_W, 20).build());
		} else {
			this.addRenderableWidget(Button.builder(Component.translatable("screen.militarymod.strike_radar.store"), b -> {
				if (jet() != null && !StrikeRadar.marks.isEmpty()) {
					StrikeRadar.storeSelected(mc, jet(), false);
				}
			}).bounds(l, bottom - 108, PANEL_W, 20).build());
			this.addRenderableWidget(Button.builder(Component.translatable("screen.militarymod.strike_radar.fire"), b -> {
				if (jet() instanceof StrikeJetEntity j && !StrikeRadar.marks.isEmpty()) {
					StrikeRadar.fireNext(mc, j);
				}
			}).bounds(l, bottom - 86, PANEL_W, 20).build());
			this.addRenderableWidget(Button.builder(Component.translatable("screen.militarymod.strike_radar.salvo"), b -> StrikeRadar.salvo(mc))
				.bounds(l, bottom - 64, PANEL_W, 20).build());
		}
		this.addRenderableWidget(Button.builder(Component.translatable("screen.militarymod.strike_radar.clear"), b -> StrikeRadar.clear())
			.bounds(l, bottom - 42, PANEL_W, 20).build());
		this.addRenderableWidget(Button.builder(Component.translatable("gui.done"), b -> this.onClose())
			.bounds(l, bottom - 20, PANEL_W, 20).build());
	}

	@Override
	public void tick() {
		ticks++;
		if (jet() == null) {
			this.onClose();
		}
	}

	@Override
	public boolean keyPressed(KeyEvent event) {
		if (MilitaryModClient.jetWeaponKey.matches(event)) {
			this.onClose();
			return true;
		}
		return super.keyPressed(event);
	}

	/** Marks the emitter within {@code reach} pixels of the cursor; false if there is none. */
	private boolean markEmitter(ModNetworking.StrikeRadarPayload data, int mx, int my, int reach) {
		for (ModNetworking.RadarEmitter e : data.emitters()) {
			if (Math.abs(sx(e.pos().getX() + 0.5) - mx) <= reach && Math.abs(sy(e.pos().getZ() + 0.5) - my) <= reach) {
				StrikeRadar.markPoint(new Vec3(e.pos().getX() + 0.5, e.pos().getY() + 0.5, e.pos().getZ() + 0.5), StrikeRadar.emitterLabel(e.kind()));
				return true;
			}
		}
		return false;
	}

	@Override
	public boolean mouseClicked(MouseButtonEvent event, boolean doubleClick) {
		int mx = (int) event.x();
		int my = (int) event.y();
		if (!inside(mx, my) || StrikeRadar.data == null) {
			return super.mouseClicked(event, doubleClick);
		}
		ModNetworking.StrikeRadarPayload data = StrikeRadar.data;
		Minecraft mc = Minecraft.getInstance();
		if (event.button() == InputConstants.MOUSE_BUTTON_RIGHT) {
			// right click: remove the mark under the cursor
			for (int i = 0; i < StrikeRadar.marks.size(); i++) {
				Vec3 p = StrikeRadar.marks.get(i).pos;
				if (Math.abs(sx(p.x) - mx) <= 5 && Math.abs(sy(p.z) - my) <= 5) {
					StrikeRadar.remove(i);
					return true;
				}
			}
			return true;
		}
		if (event.button() != InputConstants.MOUSE_BUTTON_LEFT) {
			return true;
		}
		// an existing mark: select it
		for (int i = 0; i < StrikeRadar.marks.size(); i++) {
			Vec3 p = StrikeRadar.marks.get(i).pos;
			if (Math.abs(sx(p.x) - mx) <= 5 && Math.abs(sy(p.z) - my) <= 5) {
				StrikeRadar.select(i);
				return true;
			}
		}
		// right on a SAM site, tower or radar: that one, even with soldiers standing around it
		if (markEmitter(data, mx, my, 3)) {
			return true;
		}
		// a contact under the cursor
		ModNetworking.TrackContact best = null;
		double bestD = 6.0 * 6.0;
		for (ModNetworking.TrackContact t : data.contacts()) {
			if (t.contact().type() == RadarStationBlockEntity.TYPE_MISSILE || t.contact().type() == RadarStationBlockEntity.TYPE_ROCKET) {
				continue;
			}
			Vec3 p = StrikeRadar.absolute(data, t.contact());
			double d = Mth.square(sx(p.x) - mx) + Mth.square(sy(p.z) - my);
			if (d < bestD) {
				bestD = d;
				best = t;
			}
		}
		if (best != null) {
			StrikeRadar.markContact(best);
			return true;
		}
		// a SAM site, tower or radar near the cursor
		if (markEmitter(data, mx, my, 6)) {
			return true;
		}
		// a point on the ground
		double x = viewX() - range + (mx - left() + 0.5) / size() * 2.0 * range;
		double z = viewZ() - range + (my - top() + 0.5) / size() * 2.0 * range;
		double y = Double.NaN;
		if (mc.level != null && mc.level.hasChunk(Mth.floor(x) >> 4, Mth.floor(z) >> 4)) {
			y = mc.level.getHeight(Heightmap.Types.MOTION_BLOCKING, Mth.floor(x), Mth.floor(z));
		}
		StrikeRadar.markPoint(new Vec3(x, y, z), Component.translatable("hud.militarymod.strike.ground"));
		return true;
	}

	@Override
	public void extractRenderState(GuiGraphicsExtractor g, int mouseX, int mouseY, float a) {
		int size = size();
		int left = left();
		int top = top();
		float time = ticks + a;
		FighterJetEntity jet = jet();
		ModNetworking.StrikeRadarPayload data = StrikeRadar.data;

		g.fill(left - 4, top - 18, left + size + 4 + 12 + PANEL_W + 4, top + size + 4, 0xE0081008);
		if (RadarMap.ready) {
			g.blit(RadarMap.IMAGE, left, top, left + size, top + size, 0.0F, 1.0F, 0.0F, 1.0F);
		} else {
			g.fill(left, top, left + size, top + size, 0xFF0A120C);
			g.centeredText(this.font, Component.translatable("screen.militarymod.strike_radar.mapping"), left + size / 2, top + size / 2 - 4, 0xFF60FF60);
		}
		// grid every 64 blocks
		double step = spy ? 128.0 : 64.0;
		for (double gx = Math.ceil((viewX() - range) / step) * step; gx <= viewX() + range; gx += step) {
			int x = sx(gx);
			g.fill(x, top, x + 1, top + size, 0x4040FF60);
		}
		for (double gz = Math.ceil((viewZ() - range) / step) * step; gz <= viewZ() + range; gz += step) {
			int y = sy(gz);
			g.fill(left, y, left + size, y + 1, 0x4040FF60);
		}
		g.text(this.font, "N", left + size / 2 - 2, top - 10, 0xFF60FF60, false);

		Component hover = null;
		if (data != null) {
			// engagement range of the radar emitters and towers
			for (ModNetworking.RadarEmitter e : data.emitters()) {
				circle(g, sx(e.pos().getX() + 0.5), sy(e.pos().getZ() + 0.5), (int) Math.round(e.radius() / (2.0 * range) * size),
					(StrikeRadar.emitterColor(e) & 0x00FFFFFF) | 0x90000000, true);
			}
			// contacts
			for (ModNetworking.TrackContact t : data.contacts()) {
				ModNetworking.RadarContact c = t.contact();
				Vec3 p = StrikeRadar.absolute(data, c);
				int px = sx(p.x);
				int py = sy(p.z);
				if (!inside(px, py)) {
					continue;
				}
				int color = ContactStyle.color(c.type());
				if (!Float.isNaN(c.tx())) {
					int ix = sx(data.cx() + c.tx());
					int iy = sy(data.cz() + c.tz());
					dashed(g, px, py, ix, iy, 0xC0FF3030);
				}
				double vlen = Math.sqrt(c.vx() * c.vx() + c.vz() * c.vz());
				if (vlen > 0.02) {
					dashed(g, px, py, sx(p.x + c.vx() * 60.0), sy(p.z + c.vz() * 60.0), (color & 0x00FFFFFF) | 0x90000000);
				}
				int s = c.type() == RadarStationBlockEntity.TYPE_HOSTILE ? 1 : c.type() == RadarStationBlockEntity.TYPE_SHIP ? 3 : 2;
				g.fill(px - s, py - s, px + s + 1, py + s + 1, color);
				if (ContactStyle.labelled(c)) {
					g.text(this.font, ContactStyle.name(c), px + 4, py - 4, color, false);
				}
				if (Math.abs(mouseX - px) <= 3 && Math.abs(mouseY - py) <= 3 && jet != null) {
					int dist = (int) Math.sqrt(Mth.square(p.x - jet.getX()) + Mth.square(p.z - jet.getZ()));
					hover = Component.translatable("screen.militarymod.radar.tooltip", ContactStyle.name(c), dist,
						ContactStyle.compass(p.x - jet.getX(), p.z - jet.getZ()), c.y(), (int) Math.round(vlen * 72.0));
				}
			}
			// the emitters themselves on top, so the soldiers of a base do not hide them; their names show under the mouse
			for (ModNetworking.RadarEmitter e : data.emitters()) {
				int px = sx(e.pos().getX() + 0.5);
				int py = sy(e.pos().getZ() + 0.5);
				if (!inside(px, py)) {
					continue;
				}
				g.fill(px - 3, py - 3, px + 4, py + 4, 0xFF000000);
				g.fill(px - 2, py - 2, px + 3, py + 3, StrikeRadar.emitterColor(e));
				if (Math.abs(mouseX - px) <= 4 && Math.abs(mouseY - py) <= 4) {
					hover = Component.translatable("screen.militarymod.strike_radar.emitter_tooltip", StrikeRadar.emitterLabel(e.kind()),
						e.pos().getX(), e.pos().getY(), e.pos().getZ(), e.radius(),
						Component.translatable(e.active() ? "screen.militarymod.strike_radar.active" : "screen.militarymod.strike_radar.inactive"));
				}
			}
		}
		// target marks
		for (int i = 0; i < StrikeRadar.marks.size(); i++) {
			StrikeRadar.Mark m = StrikeRadar.marks.get(i);
			int px = sx(m.pos.x);
			int py = sy(m.pos.z);
			if (!inside(px, py)) {
				continue;
			}
			int color = i == StrikeRadar.next ? 0xFFFFE040 : 0xFF40E0FF;
			diamond(g, px, py, 5, color);
			g.text(this.font, String.valueOf(i + 1), px - 2, py - 15, color, true);
		}
		// own jet: arrow along the heading
		if (jet != null) {
			int px = sx(jet.getX());
			int py = sy(jet.getZ());
			float yaw = jet.getYRot() * Mth.DEG_TO_RAD;
			double fx = -Mth.sin(yaw);
			double fz = Mth.cos(yaw);
			for (int i = -3; i <= 7; i++) {
				g.fill(px + (int) Math.round(fx * i), py + (int) Math.round(fz * i), px + (int) Math.round(fx * i) + 1, py + (int) Math.round(fz * i) + 1, 0xFFFFFFFF);
			}
			for (int i = -4; i <= 4; i++) {
				g.fill(px - (int) Math.round(fz * i), py + (int) Math.round(fx * i), px - (int) Math.round(fz * i) + 1, py + (int) Math.round(fx * i) + 1, 0xFFFFFFFF);
			}
			// reach of the missiles
			if (!spy) circle(g, px, py, (int) Math.round(StrikeJetEntity.MAX_TARGET_RANGE / (2.0 * range) * size), 0x50FFFFFF, true);
		}

		// title and side panel
		g.text(this.font, Component.translatable(spy ? "screen.militarymod.spy_radar.title" : "screen.militarymod.strike_radar.title", (int) range), left, top - 14, 0xFF60FF60, false);
		int l = left + size + 12;
		int y = top;
		if (jet instanceof StrikeJetEntity strike) {
			int missiles = strike.missiles();
			g.text(this.font, Component.translatable("screen.militarymod.strike_radar.missiles", missiles, StrikeJetEntity.MAX_MISSILES), l, y,
				missiles > 0 ? 0xFFFFFFFF : 0xFFFF5050, false);
		} else {
			var memory = mc().player != null ? de.militarymod.item.TargetMemoryItem.findForStore(mc().player) : null;
			net.minecraft.core.BlockPos held = memory != null ? memory.get(de.militarymod.ModComponents.TARGET) : null;
			Component line = memory == null ? Component.translatable("screen.militarymod.spy_radar.no_designator")
				: held == null ? Component.translatable("screen.militarymod.spy_radar.designator_empty")
				: Component.translatable("screen.militarymod.spy_radar.designator", held.getX(), held.getZ());
			g.text(this.font, this.font.plainSubstrByWidth(line.getString(), PANEL_W), l, y, memory != null ? 0xFF60FF60 : 0xFFFF5050, false);
		}
		y += 14;
		g.text(this.font, Component.translatable(spy ? "screen.militarymod.spy_radar.marks" : "screen.militarymod.strike_radar.marks"), l, y, 0xFF60FF60, false);
		y += 11;
		if (StrikeRadar.marks.isEmpty()) {
			g.text(this.font, Component.translatable("screen.militarymod.strike_radar.no_marks"), l, y, 0xFF909090, false);
			y += 10;
		}
		for (int i = 0; i < StrikeRadar.marks.size(); i++) {
			StrikeRadar.Mark m = StrikeRadar.marks.get(i);
			int dist = jet != null ? (int) Math.sqrt(Mth.square(m.pos.x - jet.getX()) + Mth.square(m.pos.z - jet.getZ())) : 0;
			String compass = jet != null ? ContactStyle.compass(m.pos.x - jet.getX(), m.pos.z - jet.getZ()) : "";
			Component line = Component.literal((i == StrikeRadar.next ? "▶ " : "  ") + (i + 1) + " ").append(m.label)
				.append(" " + dist + "m " + compass + (m.fired > 0 ? " ×" + m.fired : ""));
			g.text(this.font, this.font.plainSubstrByWidth(line.getString(), PANEL_W), l, y, i == StrikeRadar.next ? 0xFFFFE040 : 0xFF40E0FF, false);
			y += 10;
		}
		y += 6;
		// the answer to "copy onto the target memory" sits above the first button
		int statusY = top + size - (spy ? 64 : 108) - 22;
		for (var hintLine : this.font.split(Component.translatable(spy ? "screen.militarymod.spy_radar.hint" : "screen.militarymod.strike_radar.hint"), PANEL_W)) {
			if (y > statusY - 14) {
				break;
			}
			g.text(this.font, hintLine, l, y, 0xFF90B090, false);
			y += 10;
		}
		int answerY = statusY;
		for (var part : TransferStatus.lines(this.font, PANEL_W)) {
			if (answerY > statusY + 10) {
				break;
			}
			g.text(this.font, part, l, answerY, TransferStatus.color(), false);
			answerY += 10;
		}
		super.extractRenderState(g, mouseX, mouseY, a);
		if (hover != null) {
			g.setTooltipForNextFrame(hover, mouseX, mouseY);
		}
	}

	private static Minecraft mc() {
		return Minecraft.getInstance();
	}

	private void circle(GuiGraphicsExtractor g, int cx, int cy, int r, int color, boolean clip) {
		int steps = Math.max(24, r * 3);
		for (int i = 0; i < steps; i++) {
			if (i % 2 == 1) {
				continue;
			}
			double t = i * Math.PI * 2 / steps;
			int x = cx + (int) Math.round(Math.cos(t) * r);
			int y = cy + (int) Math.round(Math.sin(t) * r);
			if (!clip || inside(x, y)) {
				g.fill(x, y, x + 1, y + 1, color);
			}
		}
	}

	static void diamond(GuiGraphicsExtractor g, int cx, int cy, int r, int color) {
		for (int i = 0; i <= r; i++) {
			g.fill(cx - r + i, cy - i, cx - r + i + 1, cy - i + 1, color);
			g.fill(cx - r + i, cy + i, cx - r + i + 1, cy + i + 1, color);
			g.fill(cx + r - i, cy - i, cx + r - i + 1, cy - i + 1, color);
			g.fill(cx + r - i, cy + i, cx + r - i + 1, cy + i + 1, color);
		}
		g.fill(cx, cy, cx + 1, cy + 1, color);
	}

	private void dashed(GuiGraphicsExtractor g, int x0, int y0, int x1, int y1, int color) {
		int n = Math.max(Math.abs(x1 - x0), Math.abs(y1 - y0));
		for (int i = 0; i <= n; i++) {
			if ((i / 2) % 2 == 1) {
				continue;
			}
			int x = x0 + (n == 0 ? 0 : (x1 - x0) * i / n);
			int y = y0 + (n == 0 ? 0 : (y1 - y0) * i / n);
			if (inside(x, y)) {
				g.fill(x, y, x + 1, y + 1, color);
			}
		}
	}

	@Override
	public boolean isPauseScreen() {
		return false;
	}
}
