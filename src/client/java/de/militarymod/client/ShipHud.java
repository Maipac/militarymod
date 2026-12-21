package de.militarymod.client;

import de.militarymod.entity.ShipEntity;
import de.militarymod.item.AmmoHelper;
import de.militarymod.item.ModItems;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;

/** Heads-up display on board a warship: helm data, the weapons of the ship and the key hints. */
final class ShipHud {
	private ShipHud() {}

	/** Blocks per tick to knots (one block is a metre, a tick a twentieth of a second). */
	private static final double KNOTS = 20.0 * 1.944;

	static void draw(GuiGraphicsExtractor g, Minecraft mc, ShipEntity ship) {
		if (mc.player == null) {
			return;
		}
		int w = g.guiWidth();
		int h = g.guiHeight();
		ShipEntity.Type type = ship.type();
		int seat = ship.seatOf(mc.player);
		boolean captain = ship.isCaptain(mc.player);
		double dx = ship.getX() - ship.xo;
		double dz = ship.getZ() - ship.zo;
		int knots = (int) Math.round(Math.sqrt(dx * dx + dz * dz) * KNOTS);
		Component status = captain
			? Component.translatable("hud.militarymod.ship.status", ship.getName(), knots, Math.round(ship.throttle() * 100) + "%",
				(int) ship.getHealth(), (int) ship.getMaxHealth())
			: Component.translatable("hud.militarymod.ship.status_crew", ship.getName(), knots, (int) ship.getHealth(), (int) ship.getMaxHealth());
		box(g, mc, status, (w - mc.font.width(status)) / 2, h - 96, 0xFF60E0FF);

		Component weapons = switch (type) {
			case DESTROYER -> {
				int shells = mc.player.getAbilities().instabuild ? -1 : AmmoHelper.count(mc.player, ModItems.HOWITZER_SHELL);
				int flak = mc.player.getAbilities().instabuild ? -1 : AmmoHelper.count(mc.player, ModItems.BOFORS_SHELL);
				yield Component.translatable("hud.militarymod.ship.destroyer", ready(ship.reload()), shells < 0 ? "∞" : String.valueOf(shells),
					flak < 0 ? "∞" : String.valueOf(flak));
			}
			case CRUISER -> {
				boolean cruiseSelected = ship.selectedMissile() == de.militarymod.missile.MissileType.CRUISE;
				BlockPos target = ship.target();
				yield Component.translatable("hud.militarymod.ship.cruiser",
					(cruiseSelected ? "▶ " : "") + Component.translatable("hud.militarymod.slot.cruise").getString() + " " + ship.cruise(),
					(cruiseSelected ? "" : "▶ ") + Component.translatable("hud.militarymod.slot.ballistic").getString() + " " + ship.ballistic(),
					target == null ? Component.translatable("hud.militarymod.ship.no_target") : Component.literal(target.getX() + " / " + target.getZ()));
			}
			case CARRIER -> Component.translatable("hud.militarymod.ship.carrier", ship.hangarTotal(), ShipEntity.HANGAR,
				Component.translatable("hud.militarymod.ship.aircraft." + ship.selectedAircraft()), ship.hangar(ship.selectedAircraft()));
		};
		boolean empty = type == ShipEntity.Type.CARRIER && ship.hangarTotal() == 0;
		box(g, mc, weapons, (w - mc.font.width(weapons)) / 2, h - 112, empty ? 0xFFFF5050 : 0xFFFFE040);
		Component defense = Component.translatable("hud.militarymod.ship.defense", Component.translatable("hud.militarymod.ship.aamode." + ship.aaMode()),
			ship.sam(), type.samCapacity, ship.interceptors(), type.interceptorCapacity());
		boolean dry = ship.interceptors() == 0 && ship.sam() == 0;
		box(g, mc, defense, (w - mc.font.width(defense)) / 2, h - 128, dry ? 0xFFFF9050 : 0xFF70E0A0);

		SonarLine.draw(g, mc, ship.sonarDistance(), ship.sonarYaw(), ship.sonarMine(), ship.sonarTorpedo(), ship.sonarFriendly(), (int) ship.sonarRange(), w, h - 144);

		Component keys = Component.translatable(type == ShipEntity.Type.DESTROYER ? "hud.militarymod.ship.keys_destroyer" : "hud.militarymod.ship.keys",
			MilitaryModClient.jetWeaponKey.getTranslatedKeyMessage(), MilitaryModClient.shipAirDefenseKey.getTranslatedKeyMessage(),
			MilitaryModClient.gunshipSeatKey.getTranslatedKeyMessage());
		box(g, mc, keys, 6, 6, 0xFF90A0B0);
		if (type == ShipEntity.Type.DESTROYER && seat >= 0) {
			Component station = Component.translatable("hud.militarymod.ship.station", Component.translatable("message.militarymod.ship_seat.destroyer." + seat));
			boolean gun = seat == ShipEntity.STATION_GUN || seat == ShipEntity.STATION_FLAK;
			if (gun && GunshipView.atStation(mc.player) && GunshipView.zoom() > 1) {
				station = Component.translatable("hud.militarymod.ship.station_zoom", station, GunshipView.zoom());
			}
			box(g, mc, station, 6, 22, gun ? 0xFFFFE040 : 0xFF60E0FF);
		}
	}

	private static int lastShip = -1;
	private static int lastSeat = -1;

	static void resetStation() {
		lastShip = -1;
		lastSeat = -1;
	}

	/** Moving to a gun puts the camera into first person: aiming and the zoom of the sights need it. */
	static void stationChanged(Minecraft mc, ShipEntity ship, int seat) {
		if (ship.getId() == lastShip && seat == lastSeat) {
			return;
		}
		lastShip = ship.getId();
		lastSeat = seat;
		GunshipView.index = 0;
		if (ship.type() == ShipEntity.Type.DESTROYER && (seat == ShipEntity.STATION_GUN || seat == ShipEntity.STATION_FLAK)
			&& !mc.options.getCameraType().isFirstPerson()) {
			mc.options.setCameraType(net.minecraft.client.CameraType.FIRST_PERSON);
		}
	}

	private static Component ready(int ticks) {
		return ticks <= 0 ? Component.translatable("hud.militarymod.ship.ready") : Component.translatable("hud.militarymod.ship.reload", (ticks + 19) / 20);
	}

	private static void box(GuiGraphicsExtractor g, Minecraft mc, Component text, int x, int y, int color) {
		int tw = mc.font.width(text);
		g.fill(x - 4, y - 3, x + tw + 4, y + 11, 0x90000000);
		g.text(mc.font, text, x, y, color, true);
	}
}
