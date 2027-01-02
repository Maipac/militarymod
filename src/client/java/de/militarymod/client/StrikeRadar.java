package de.militarymod.client;

import de.militarymod.block.RadarStationBlockEntity;
import de.militarymod.entity.FighterJetEntity;
import de.militarymod.entity.SpyPlaneEntity;
import de.militarymod.entity.StrikeJetEntity;
import de.militarymod.missile.Emitters;
import de.militarymod.network.ModNetworking;
import java.util.ArrayList;
import java.util.List;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.minecraft.ChatFormatting;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.network.chat.Component;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.projectile.ProjectileUtil;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.EntityHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import org.jspecify.annotations.Nullable;

/**
 * Client side of the strike fighter's radar: the latest radar picture and the pilot's target marks. Marks are kept
 * here; a missile is sent with the mark's entity (followed in flight) or its point on the ground.
 */
final class StrikeRadar {
	static final int MAX_MARKS = 4;
	static final double LOOK_RANGE = 600.0;
	/** Entity marks without a radar contact for this long are dropped. */
	private static final int LOST_TICKS = 200;

	static final class Mark {
		final int entityId;
		Vec3 pos;
		final Component label;
		int fired;
		long lastSeen;

		Mark(int entityId, Vec3 pos, Component label, long now) {
			this.entityId = entityId;
			this.pos = pos;
			this.label = label;
			this.lastSeen = now;
		}
	}

	static final List<Mark> marks = new ArrayList<>();
	static int next;
	static ModNetworking.@Nullable StrikeRadarPayload data;
	private static int jetId = -1;

	private StrikeRadar() {}

	/** Aircraft with a radar picture: the strike fighter and the spy plane. */
	static boolean isRadarJet(Entity e) {
		return e instanceof StrikeJetEntity || e instanceof SpyPlaneEntity;
	}

	static int range(Entity e) {
		return e instanceof SpyPlaneEntity ? SpyPlaneEntity.RADAR_RANGE : StrikeJetEntity.RADAR_RANGE;
	}

	private static double lookRange(Entity e) {
		return e instanceof SpyPlaneEntity ? 1000.0 : LOOK_RANGE;
	}

	static void onRadar(ModNetworking.StrikeRadarPayload payload) {
		if (payload.jetId() != jetId) {
			clear();
			jetId = payload.jetId();
		}
		data = payload;
		Minecraft mc = Minecraft.getInstance();
		long now = mc.level != null ? mc.level.getGameTime() : 0L;
		for (ModNetworking.TrackContact t : payload.contacts()) {
			for (Mark m : marks) {
				if (m.entityId == t.id()) {
					m.pos = absolute(payload, t.contact());
					m.lastSeen = now;
				}
			}
		}
	}

	static void tick(Minecraft mc) {
		if (mc.player == null || mc.level == null || !(mc.player.getVehicle() instanceof FighterJetEntity jet) || !isRadarJet(jet)) {
			if (jetId >= 0) {
				clear();
				jetId = -1;
				data = null;
				RadarMap.reset();
			}
			return;
		}
		if (jet.getId() != jetId && data != null && data.jetId() != jet.getId()) {
			data = null;
		}
		long now = mc.level.getGameTime();
		for (int i = marks.size() - 1; i >= 0; i--) {
			Mark m = marks.get(i);
			Entity e = m.entityId >= 0 ? mc.level.getEntity(m.entityId) : null;
			if (e != null) {
				m.pos = e.position().add(0, e.getBbHeight() * 0.5, 0);
				m.lastSeen = now;
			} else if (m.entityId >= 0 && now - m.lastSeen > LOST_TICKS) {
				marks.remove(i);
				mc.player.sendOverlayMessage(Component.translatable("hud.militarymod.strike.lost", i + 1, m.label).withStyle(ChatFormatting.YELLOW));
			}
		}
		if (next >= marks.size()) {
			next = 0;
		}
		if (mc.gui.screen() instanceof StrikeRadarScreen) {
			RadarMap.tick(mc, jet.position(), range(jet));
		}
	}

	static Vec3 absolute(ModNetworking.StrikeRadarPayload p, ModNetworking.RadarContact c) {
		return new Vec3(p.cx() + c.dx(), c.y() + 0.5, p.cz() + c.dz());
	}

	/** Where to draw a mark right now: the live entity if the client has it, else its last known position. */
	static Vec3 position(Mark m, Level level, float partialTick) {
		Entity e = m.entityId >= 0 ? level.getEntity(m.entityId) : null;
		if (e != null) {
			return e.getPosition(partialTick).add(0, e.getBbHeight() * 0.5, 0);
		}
		if (Double.isNaN(m.pos.y)) {
			int y = level.getHeight(Heightmap.Types.MOTION_BLOCKING, Mth.floor(m.pos.x), Mth.floor(m.pos.z));
			return new Vec3(m.pos.x, y > level.getMinY() ? y : 64, m.pos.z);
		}
		return m.pos;
	}

	static Component contactLabel(ModNetworking.RadarContact c) {
		return ContactStyle.name(c);
	}

	static Component emitterLabel(int kind) {
		return Component.translatable("hud.militarymod.strike.emitter." + kind);
	}

	// ------------------------------------------------------------------ marking

	/** Mark what lies under the crosshair: a vehicle or creature, else the ground. */
	static void markLook(Minecraft mc, FighterJetEntity jet) {
		LocalPlayer p = mc.player;
		if (p == null) {
			return;
		}
		Vec3 eye = p.getEyePosition();
		Vec3 look = p.getViewVector(1.0F);
		Vec3 far = eye.add(look.scale(lookRange(jet)));
		BlockHitResult hit = p.level().clip(new ClipContext(eye, far, ClipContext.Block.COLLIDER, ClipContext.Fluid.ANY, p));
		Vec3 end = hit.getType() == HitResult.Type.MISS ? far : hit.getLocation();
		EntityHitResult entity = ProjectileUtil.getEntityHitResult(p.level(), p, eye, end, new AABB(eye, end).inflate(1.0),
			e -> e.getRootVehicle() != jet && !e.isSpectator() && (RadarStationBlockEntity.radarType(e) >= 0 || e instanceof de.militarymod.entity.ShipPart), 1.5F);
		long now = p.level().getGameTime();
		if (entity != null) {
			Entity e = entity.getEntity().getRootVehicle();
			Component label = e instanceof net.minecraft.world.entity.player.Player pl ? Component.literal(pl.getGameProfile().name()) : e.getType().getDescription();
			add(new Mark(e.getId(), e.position().add(0, e.getBbHeight() * 0.5, 0), label, now));
		} else if (hit.getType() != HitResult.Type.MISS) {
			add(new Mark(-1, hit.getLocation(), Component.translatable("hud.militarymod.strike.ground"), now));
		} else {
			p.sendOverlayMessage(Component.translatable("hud.militarymod.strike.nothing", (int) lookRange(jet)).withStyle(ChatFormatting.RED));
		}
	}

	static void markContact(ModNetworking.TrackContact t) {
		if (data == null) {
			return;
		}
		long now = Minecraft.getInstance().level != null ? Minecraft.getInstance().level.getGameTime() : 0L;
		add(new Mark(t.id(), absolute(data, t.contact()), contactLabel(t.contact()), now));
	}

	static void markPoint(Vec3 point, Component label) {
		long now = Minecraft.getInstance().level != null ? Minecraft.getInstance().level.getGameTime() : 0L;
		add(new Mark(-1, point, label, now));
	}

	private static void add(Mark mark) {
		Minecraft mc = Minecraft.getInstance();
		for (int i = 0; i < marks.size(); i++) {
			if (mark.entityId >= 0 && marks.get(i).entityId == mark.entityId) {
				next = i;
				feedback(mc, Component.translatable("hud.militarymod.strike.selected", i + 1, mark.label));
				return;
			}
		}
		if (marks.size() >= MAX_MARKS) {
			marks.remove(0);
		}
		marks.add(mark);
		next = marks.size() - 1;
		feedback(mc, Component.translatable("hud.militarymod.strike.marked", marks.size(), mark.label));
	}

	private static void feedback(Minecraft mc, Component message) {
		if (mc.player != null) {
			mc.player.sendOverlayMessage(message.copy().withStyle(ChatFormatting.AQUA));
		}
		mc.getSoundManager().play(SimpleSoundInstance.forUI(SoundEvents.NOTE_BLOCK_BIT, 1.8F));
	}

	static void remove(int index) {
		if (index >= 0 && index < marks.size()) {
			marks.remove(index);
			if (next >= marks.size()) {
				next = 0;
			}
		}
	}

	static void clear() {
		marks.clear();
		next = 0;
	}

	// ------------------------------------------------------------------ firing

	/** Right click: one cruise missile at the selected mark, then the selection moves on. */
	static void fireNext(Minecraft mc, StrikeJetEntity jet) {
		if (marks.isEmpty()) {
			markLook(mc, jet);
			if (marks.isEmpty()) {
				return;
			}
		}
		fire(mc, next);
		next = (next + 1) % marks.size();
	}

	/** Spy plane: copy the selected mark onto the target memory (marking what lies under the crosshair first if there is none). */
	static void designateSelected(Minecraft mc, FighterJetEntity jet) {
		storeSelected(mc, jet, true);
	}

	/** Copy the selected mark onto the target memory; {@code count} also counts it in the "x" next to the mark. */
	static void storeSelected(Minecraft mc, FighterJetEntity jet, boolean count) {
		if (marks.isEmpty()) {
			markLook(mc, jet);
			if (marks.isEmpty()) {
				return;
			}
		}
		Mark m = marks.get(next);
		ClientPlayNetworking.send(new ModNetworking.SpyDesignatePayload(m.entityId, m.pos));
		if (count) {
			m.fired++;
		}
	}

	/** Make a mark the selected one (the next to be fired at, or to be copied onto the designator). */
	static void select(int index) {
		if (index >= 0 && index < marks.size()) {
			next = index;
		}
	}

	/** One missile at every mark. */
	static void salvo(Minecraft mc) {
		for (int i = 0; i < marks.size(); i++) {
			fire(mc, i);
		}
	}

	private static void fire(Minecraft mc, int index) {
		Mark m = marks.get(index);
		Vec3 p = m.pos;
		if (m.entityId < 0 && mc.level != null && Double.isNaN(p.y) && mc.level.hasChunk(Mth.floor(p.x) >> 4, Mth.floor(p.z) >> 4)) {
			p = new Vec3(p.x, mc.level.getHeight(Heightmap.Types.MOTION_BLOCKING, Mth.floor(p.x), Mth.floor(p.z)), p.z);
		}
		ClientPlayNetworking.send(new ModNetworking.StrikeFirePayload(m.entityId, p));
		m.fired++;
	}

	static ModNetworking.@Nullable TrackContact contact(int entityId) {
		if (data != null) {
			for (ModNetworking.TrackContact t : data.contacts()) {
				if (t.id() == entityId) {
					return t;
				}
			}
		}
		return null;
	}

	static int emitterColor(ModNetworking.RadarEmitter e) {
		if (!e.active()) {
			return 0xFF909090;
		}
		return switch (e.kind()) {
			case Emitters.SAM -> 0xFFFF3030;
			case Emitters.AIR_DEFENSE -> 0xFFFF9020;
			case Emitters.SENTRY -> 0xFFFFE040;
			case Emitters.CRAM -> 0xFFFF60C0;
			default -> 0xFF40A0FF;
		};
	}
}
