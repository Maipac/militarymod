package de.militarymod.client;

import de.militarymod.entity.ShipEntity;
import de.militarymod.item.AmmoHelper;
import de.militarymod.item.ModItems;
import java.util.List;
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
		ShipEntity.Type type = ship.type();
		int seat = ship.seatOf(mc.player);
		boolean captain = ship.isCaptain(mc.player);
		double dx = ship.getX() - ship.xo;
		double dz = ship.getZ() - ship.zo;
		int knots = (int) Math.round(Math.sqrt(dx * dx + dz * dz) * KNOTS);

		// bottom left: the ship itself
		List<CornerHud.Line> helm = CornerHud.lines();
		helm.add(new CornerHud.Line(ship.getName(), 0xFF60E0FF));
		helm.add(new CornerHud.Line(Component.translatable("hud.militarymod.ship.hull", (int) ship.getHealth(), (int) ship.getMaxHealth()), 0xFF60E0FF));
		helm.add(new CornerHud.Line(captain
			? Component.translatable("hud.militarymod.ship.speed", knots, Math.round(ship.throttle() * 100) + "%")
			: Component.translatable("hud.militarymod.ship.speed_crew", knots), 0xFF60E0FF));
		CornerHud.draw(g, mc, CornerHud.Corner.BOTTOM_LEFT, helm);

		// bottom right: the weapons
		List<CornerHud.Line> weapons = CornerHud.lines();
		switch (type) {
			case DESTROYER -> {
				int shells = mc.player.getAbilities().instabuild ? -1 : AmmoHelper.count(mc.player, ModItems.HOWITZER_SHELL);
				int flak = mc.player.getAbilities().instabuild ? -1 : AmmoHelper.count(mc.player, ModItems.BOFORS_SHELL);
				weapons.add(new CornerHud.Line(Component.translatable("hud.militarymod.ship.gun", ready(ship.reload()),
					shells < 0 ? "∞" : String.valueOf(shells)), 0xFFFFE040));
				weapons.add(new CornerHud.Line(Component.translatable("hud.militarymod.ship.flak", flak < 0 ? "∞" : String.valueOf(flak)), 0xFFFFE040));
			}
			case CRUISER -> {
				boolean cruiseSelected = ship.selectedMissile() == de.militarymod.missile.MissileType.CRUISE;
				BlockPos target = ship.target();
				weapons.add(new CornerHud.Line(Component.literal((cruiseSelected ? "▶ " : "")
					+ Component.translatable("hud.militarymod.slot.cruise").getString() + " " + ship.cruise()), 0xFFFFE040));
				weapons.add(new CornerHud.Line(Component.literal((cruiseSelected ? "" : "▶ ")
					+ Component.translatable("hud.militarymod.slot.ballistic").getString() + " " + ship.ballistic()), 0xFFFFE040));
				weapons.add(new CornerHud.Line(Component.translatable("hud.militarymod.ship.target",
					target == null ? Component.translatable("hud.militarymod.ship.no_target") : Component.literal(target.getX() + " / " + target.getZ())), 0xFFFFE040));
			}
			case CARRIER -> {
				int color = ship.hangarTotal() == 0 ? 0xFFFF5050 : 0xFFFFE040;
				weapons.add(new CornerHud.Line(Component.translatable("hud.militarymod.ship.hangar", ship.hangarTotal(), ShipEntity.HANGAR), color));
				weapons.add(new CornerHud.Line(Component.translatable("hud.militarymod.ship.next",
					Component.translatable("hud.militarymod.ship.aircraft." + ship.selectedAircraft()), ship.hangar(ship.selectedAircraft())), color));
			}
		}
		boolean dry = ship.interceptors() == 0 && ship.sam() == 0;
		int defenseColor = dry ? 0xFFFF9050 : 0xFF70E0A0;
		weapons.add(new CornerHud.Line(Component.translatable("hud.militarymod.ship.defense",
			ship.sam(), type.samCapacity, ship.interceptors(), type.interceptorCapacity()), defenseColor));
		weapons.add(new CornerHud.Line(Component.translatable("hud.militarymod.ship.aa",
			Component.translatable("hud.militarymod.ship.aamode." + ship.aaMode())), defenseColor));
		CornerHud.draw(g, mc, CornerHud.Corner.BOTTOM_RIGHT, weapons);

		// top right: the sonar
		CornerHud.draw(g, mc, CornerHud.Corner.TOP_RIGHT, List.of(SonarLine.line(mc, ship.sonarDistance(), ship.sonarYaw(),
			ship.sonarMine(), ship.sonarTorpedo(), ship.sonarFriendly(), (int) ship.sonarRange())));

		// top left: the destroyer's station, and for a few seconds the keys
		List<CornerHud.Line> corner = CornerHud.lines();
		if (type == ShipEntity.Type.DESTROYER && seat >= 0) {
			Component station = Component.translatable("message.militarymod.ship_seat.destroyer." + seat);
			boolean gun = seat == ShipEntity.STATION_GUN || seat == ShipEntity.STATION_FLAK;
			if (gun && GunshipView.atStation(mc.player) && GunshipView.zoom() > 1) {
				station = Component.translatable("hud.militarymod.ship.station_zoom", station, GunshipView.zoom());
			}
			corner.add(new CornerHud.Line(station, gun ? 0xFFFFE040 : 0xFF60E0FF));
		}
		if (CornerHud.hintsVisible(mc, ship.getId(), seat)) {
			CornerHud.addAll(corner, Component.translatable(type == ShipEntity.Type.DESTROYER ? "hud.militarymod.ship.keys_destroyer" : "hud.militarymod.ship.keys",
				MilitaryModClient.jetWeaponKey.getTranslatedKeyMessage(), MilitaryModClient.shipAirDefenseKey.getTranslatedKeyMessage(),
				MilitaryModClient.gunshipSeatKey.getTranslatedKeyMessage()), 0xFF90A0B0);
		}
		CornerHud.draw(g, mc, CornerHud.Corner.TOP_LEFT, corner);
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
}
