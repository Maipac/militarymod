package de.militarymod.client;

import com.mojang.blaze3d.platform.InputConstants;
import de.militarymod.MilitaryMod;
import de.militarymod.client.controller.ControllerInput;
import de.militarymod.client.controller.ControllerScreen;
import de.militarymod.entity.ConvoyVehicleEntity;
import de.militarymod.entity.ModEntities;
import de.militarymod.entity.MissileTruckEntity;
import de.militarymod.entity.TankEntity;
import de.militarymod.entity.FighterJetEntity;
import de.militarymod.item.GunItem;
import de.militarymod.item.LauncherItem;
import de.militarymod.item.MagazineItem;
import de.militarymod.item.ModTooltips;
import de.militarymod.item.AmmoHelper;
import de.militarymod.ModComponents;
import de.militarymod.network.ModNetworking;
import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientLifecycleEvents;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.keymapping.v1.KeyMappingHelper;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayConnectionEvents;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.fabricmc.fabric.api.client.rendering.v1.EntityRendererRegistry;
import net.fabricmc.fabric.api.client.rendering.v1.ModelLayerRegistry;
import net.fabricmc.fabric.api.client.rendering.v1.hud.HudElementRegistry;
import net.fabricmc.fabric.api.client.rendering.v1.hud.VanillaHudElements;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.entity.ThrownItemRenderer;
import net.minecraft.client.sounds.SoundEngine;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.item.ItemStack;

public class MilitaryModClient implements ClientModInitializer {
	public static final KeyMapping.Category CATEGORY = KeyMapping.Category.register(MilitaryMod.id("keys"));
	public static KeyMapping reloadKey;
	public static KeyMapping jetWeaponKey;
	public static KeyMapping gunshipSeatKey;
	public static KeyMapping gunshipAutopilotKey;
	public static KeyMapping flareKey;
	public static KeyMapping bombSightKey;
	public static KeyMapping shipAirDefenseKey;
	public static KeyMapping controllerKey;
	public static KeyMapping transferKey;
	public static KeyMapping sonarTargetKey;
	public static KeyMapping unitsKey;
	public static KeyMapping mapKey;
	public static KeyMapping armyKey;

	@Override
	public void onInitializeClient() {
		// Item tooltips stay short; the details appear while Shift is held (see ModTooltips).
		ModTooltips.setShiftDown(() -> Minecraft.getInstance().hasShiftDown());
		reloadKey = KeyMappingHelper.registerKeyMapping(
			new KeyMapping("key.militarymod.reload", InputConstants.Type.KEYBOARD, InputConstants.KEY_R, CATEGORY));
		jetWeaponKey = KeyMappingHelper.registerKeyMapping(
			new KeyMapping("key.militarymod.jet_weapon", InputConstants.Type.KEYBOARD, InputConstants.KEY_V, CATEGORY));
		gunshipSeatKey = KeyMappingHelper.registerKeyMapping(
			new KeyMapping("key.militarymod.gunship_seat", InputConstants.Type.KEYBOARD, InputConstants.KEY_G, CATEGORY));
		gunshipAutopilotKey = KeyMappingHelper.registerKeyMapping(
			new KeyMapping("key.militarymod.gunship_autopilot", InputConstants.Type.KEYBOARD, InputConstants.KEY_H, CATEGORY));
		flareKey = KeyMappingHelper.registerKeyMapping(
			new KeyMapping("key.militarymod.flares", InputConstants.Type.KEYBOARD, InputConstants.KEY_B, CATEGORY));
		bombSightKey = KeyMappingHelper.registerKeyMapping(
			new KeyMapping("key.militarymod.bomb_sight", InputConstants.Type.KEYBOARD, InputConstants.KEY_Z, CATEGORY));
		shipAirDefenseKey = KeyMappingHelper.registerKeyMapping(
			new KeyMapping("key.militarymod.ship_air_defense", InputConstants.Type.KEYBOARD, InputConstants.KEY_X, CATEGORY));
		controllerKey = KeyMappingHelper.registerKeyMapping(
			new KeyMapping("key.militarymod.controller", InputConstants.Type.KEYBOARD, InputConstants.KEY_K, CATEGORY));
		transferKey = KeyMappingHelper.registerKeyMapping(
			new KeyMapping("key.militarymod.transfer_target", InputConstants.Type.KEYBOARD, InputConstants.KEY_U, CATEGORY));
		sonarTargetKey = KeyMappingHelper.registerKeyMapping(
			new KeyMapping("key.militarymod.sonar_target", InputConstants.Type.KEYBOARD, InputConstants.KEY_N, CATEGORY));
		unitsKey = KeyMappingHelper.registerKeyMapping(
			new KeyMapping("key.militarymod.units", InputConstants.Type.KEYBOARD, InputConstants.KEY_J, CATEGORY));
		mapKey = KeyMappingHelper.registerKeyMapping(
			new KeyMapping("key.militarymod.map", InputConstants.Type.KEYBOARD, InputConstants.KEY_M, CATEGORY));
		armyKey = KeyMappingHelper.registerKeyMapping(
			new KeyMapping("key.militarymod.army", InputConstants.Type.KEYBOARD, InputConstants.KEY_O, CATEGORY));
		de.militarymod.item.TargetDesignatorItem.setTransferKeyName(() -> transferKey.getTranslatedKeyMessage());

		EntityRendererRegistry.register(ModEntities.ROCKET, ctx -> new ThrownItemRenderer<>(ctx, 1.25F, true));
		EntityRendererRegistry.register(ModEntities.GUIDED_MISSILE, ctx -> new ThrownItemRenderer<>(ctx, 1.25F, true));
		EntityRendererRegistry.register(ModEntities.ARTILLERY_ROCKET, ctx -> new ThrownItemRenderer<>(ctx, 1.5F, true));
		EntityRendererRegistry.register(ModEntities.TANK_SHELL, ctx -> new ThrownItemRenderer<>(ctx, 1.0F, true));
		EntityRendererRegistry.register(ModEntities.AP_SHELL, ctx -> new ThrownItemRenderer<>(ctx, 0.8F, true));
		EntityRendererRegistry.register(ModEntities.GRENADE, ctx -> new ThrownItemRenderer<>(ctx, 0.75F, false));
		EntityRendererRegistry.register(ModEntities.SMOKE_GRENADE, ctx -> new ThrownItemRenderer<>(ctx, 0.75F, false));
		ModelLayerRegistry.registerModelLayer(TankModel.LAYER, TankModel::createLayer);
		EntityRendererRegistry.register(ModEntities.TANK, TankRenderer::new);
		ModelLayerRegistry.registerModelLayer(MissileModel.LAYER, MissileModel::createLayer);
		EntityRendererRegistry.register(ModEntities.LONG_RANGE_MISSILE, MissileRenderer::new);
		EntityRendererRegistry.register(ModEntities.ORBITAL_BEAM, OrbitalBeamRenderer::new);
		EntityRendererRegistry.register(ModEntities.INTERCEPTOR, InterceptorRenderer::new);
		ModelLayerRegistry.registerModelLayer(TruckModel.LAYER, TruckModel::createLayer);
		EntityRendererRegistry.register(ModEntities.MISSILE_TRUCK, TruckRenderer::new);
		convoy(ModEntities.MISSILE_DEFENSE_VEHICLE, ConvoyModel.Kind.MISSILE_DEFENSE);
		convoy(ModEntities.ANTI_AIR_VEHICLE, ConvoyModel.Kind.ANTI_AIR);
		convoy(ModEntities.SELF_PROPELLED_HOWITZER, ConvoyModel.Kind.HOWITZER);
		convoy(ModEntities.TROOP_CARRIER, ConvoyModel.Kind.TROOP_CARRIER);
		convoy(ModEntities.COMMAND_VEHICLE, ConvoyModel.Kind.COMMAND);
		convoy(ModEntities.RECON_JEEP, ConvoyModel.Kind.JEEP);
		convoy(ModEntities.TANK_DESTROYER, ConvoyModel.Kind.TANK_DESTROYER);
		net.minecraft.client.renderer.blockentity.BlockEntityRenderers.register(de.militarymod.block.ModBlocks.ICBM_COMPLEX_ENTITY, IcbmComplexRenderer::new);
		ModelLayerRegistry.registerModelLayer(TurretModel.LAYER, TurretModel::createLayer);
		net.minecraft.client.renderer.blockentity.BlockEntityRenderers.register(de.militarymod.block.ModBlocks.SENTRY_TURRET_ENTITY, TurretRenderer::new);
		ModelLayerRegistry.registerModelLayer(CramModel.LAYER, CramModel::createLayer);
		net.minecraft.client.renderer.blockentity.BlockEntityRenderers.register(de.militarymod.block.ModBlocks.CRAM_ENTITY, CramRenderer::new);
		ModelLayerRegistry.registerModelLayer(RadarDishModel.LAYER, RadarDishModel::createLayer);
		net.minecraft.client.renderer.blockentity.BlockEntityRenderers.register(de.militarymod.block.ModBlocks.RADAR_STATION_ENTITY, RadarRenderer::new);
		ModelLayerRegistry.registerModelLayer(LongRadarModel.LAYER, LongRadarModel::createLayer);
		net.minecraft.client.renderer.blockentity.BlockEntityRenderers.register(de.militarymod.block.ModBlocks.LONG_RADAR_ENTITY, LongRadarRenderer::new);
		ModelLayerRegistry.registerModelLayer(JetModel.LAYER, JetModel::createLayer);
		EntityRendererRegistry.register(ModEntities.FIGHTER_JET, JetRenderer::new);
		EntityRendererRegistry.register(ModEntities.AIRCRAFT_BOMB, ctx -> new ThrownItemRenderer<>(ctx, 1.5F, false));
		for (de.militarymod.entity.ShipEntity.Type shipType : de.militarymod.entity.ShipEntity.Type.values()) {
			ModelLayerRegistry.registerModelLayer(ShipModel.layer(shipType), () -> ShipModel.createLayer(shipType));
			EntityRendererRegistry.register(shipType.entity(), ctx -> new ShipRenderer(ctx, shipType));
		}
		ModelLayerRegistry.registerModelLayer(SubmarineModel.LAYER, SubmarineModel::createLayer);
		EntityRendererRegistry.register(ModEntities.SUBMARINE, SubmarineRenderer::new);
		ModelLayerRegistry.registerModelLayer(AswBoatModel.LAYER, AswBoatModel::createLayer);
		EntityRendererRegistry.register(ModEntities.ASW_BOAT, AswBoatRenderer::new);
		ModelLayerRegistry.registerModelLayer(TorpedoModel.LAYER, TorpedoModel::createLayer);
		EntityRendererRegistry.register(ModEntities.TORPEDO, TorpedoRenderer::new);
		ModelLayerRegistry.registerModelLayer(SeaMineModel.LAYER, SeaMineModel::createLayer);
		EntityRendererRegistry.register(ModEntities.SEA_MINE, SeaMineRenderer::new);
		ModelLayerRegistry.registerModelLayer(SpeedboatModel.LAYER, SpeedboatModel::createLayer);
		EntityRendererRegistry.register(ModEntities.SPEEDBOAT, SpeedboatRenderer::new);
		ModelLayerRegistry.registerModelLayer(GunshipModel.LAYER, GunshipModel::createLayer);
		EntityRendererRegistry.register(ModEntities.GUNSHIP, GunshipRenderer::new);
		ModelLayerRegistry.registerModelLayer(HelicopterModel.LAYER, HelicopterModel::createLayer);
		EntityRendererRegistry.register(ModEntities.ATTACK_HELICOPTER, HelicopterRenderer::new);
		EntityRendererRegistry.register(ModEntities.BOFORS_SHELL, ctx -> new ThrownItemRenderer<>(ctx, 1.0F, true));
		EntityRendererRegistry.register(ModEntities.HOWITZER_SHELL, ctx -> new ThrownItemRenderer<>(ctx, 1.6F, true));
		EntityRendererRegistry.register(ModEntities.MORTAR_SHELL, ctx -> new ThrownItemRenderer<>(ctx, 1.2F, true));
		EntityRendererRegistry.register(ModEntities.SMOKE_MORTAR_SHELL, ctx -> new ThrownItemRenderer<>(ctx, 1.2F, true));
		ModelLayerRegistry.registerModelLayer(ArtilleryModel.MORTAR_LAYER, ArtilleryModel::createMortarLayer);
		ModelLayerRegistry.registerModelLayer(ArtilleryModel.HOWITZER_LAYER, ArtilleryModel::createHowitzerLayer);
		EntityRendererRegistry.register(ModEntities.MORTAR, ctx -> new ArtilleryRenderer(ctx, ArtilleryModel.MORTAR_LAYER, false, 0.7F));
		EntityRendererRegistry.register(ModEntities.HOWITZER, ctx -> new ArtilleryRenderer(ctx, ArtilleryModel.HOWITZER_LAYER, true, 1.4F));
		ModelLayerRegistry.registerModelLayer(StrikeJetModel.LAYER, StrikeJetModel::createLayer);
		EntityRendererRegistry.register(ModEntities.STRIKE_JET, StrikeJetRenderer::new);
		ModelLayerRegistry.registerModelLayer(HeavyBomberModel.LAYER, HeavyBomberModel::createLayer);
		EntityRendererRegistry.register(ModEntities.HEAVY_BOMBER, HeavyBomberRenderer::new);
		ModelLayerRegistry.registerModelLayer(StealthBomberModel.LAYER, StealthBomberModel::createLayer);
		EntityRendererRegistry.register(ModEntities.STEALTH_BOMBER, StealthBomberRenderer::new);
		EntityRendererRegistry.register(ModEntities.GUIDED_NUKE, ctx -> new ThrownItemRenderer<>(ctx, 3.2F, true));
		ModelLayerRegistry.registerModelLayer(WarthogModel.LAYER, WarthogModel::createLayer);
		EntityRendererRegistry.register(ModEntities.WARTHOG, WarthogRenderer::new);
		ModelLayerRegistry.registerModelLayer(RaptorModel.LAYER, RaptorModel::createLayer);
		EntityRendererRegistry.register(ModEntities.RAPTOR, RaptorRenderer::new);
		ModelLayerRegistry.registerModelLayer(TransportModel.LAYER, TransportModel::createLayer);
		EntityRendererRegistry.register(ModEntities.TRANSPORT_PLANE, TransportRenderer::new);
		ModelLayerRegistry.registerModelLayer(ParachuteModel.LAYER, ParachuteModel::createLayer);
		EntityRendererRegistry.register(ModEntities.PARACHUTE, ParachuteRenderer::new);
		EntityRendererRegistry.register(ModEntities.GIANT_BOMB, ctx -> new ThrownItemRenderer<>(ctx, 2.6F, false));
		EntityRendererRegistry.register(ModEntities.INCENDIARY_BOMB, ctx -> new ThrownItemRenderer<>(ctx, 1.8F, false));
		EntityRendererRegistry.register(ModEntities.BUNKER_BUSTER, ctx -> new ThrownItemRenderer<>(ctx, 2.2F, false));
		ModelLayerRegistry.registerModelLayer(SpyPlaneModel.LAYER, SpyPlaneModel::createLayer);
		ModelLayerRegistry.registerModelLayer(DroneModel.LAYER, DroneModel::createLayer);
		EntityRendererRegistry.register(ModEntities.SPY_PLANE, SpyPlaneRenderer::new);
		EntityRendererRegistry.register(ModEntities.RECON_DRONE, DroneRenderer::new);
		EntityRendererRegistry.register(ModEntities.KAMIKAZE_DRONE, DroneRenderer::new);
		ModelLayerRegistry.registerModelLayer(FalconModel.LAYER, FalconModel::createLayer);
		EntityRendererRegistry.register(ModEntities.FALCON_DRONE, FalconRenderer::new);
		EntityRendererRegistry.register(ModEntities.SAM_MISSILE, SamMissileRenderer::new);
		// the boxes of a ship's hull are only there to be hit and aimed at
		EntityRendererRegistry.register(ModEntities.SHIP_PART, net.minecraft.client.renderer.entity.NoopRenderer::new);
		ModelLayerRegistry.registerModelLayer(SoldierModel.LAYER, SoldierModel::createLayer);
		EntityRendererRegistry.register(ModEntities.SOLDIER, SoldierRenderer::new);
		EntityRendererRegistry.register(ModEntities.FLASHBANG, ctx -> new ThrownItemRenderer<>(ctx, 0.75F, false));
		EntityRendererRegistry.register(ModEntities.LAUNCHED_GRENADE, ctx -> new ThrownItemRenderer<>(ctx, 0.6F, false));
		EntityRendererRegistry.register(ModEntities.CIVILIAN, CivilianRenderer::new);
		ModelLayerRegistry.registerModelLayer(SamLauncherModel.LAYER, SamLauncherModel::createLayer);
		net.minecraft.client.renderer.blockentity.BlockEntityRenderers.register(de.militarymod.block.ModBlocks.SAM_SITE_ENTITY, SamSiteRenderer::new);

		FighterJetEntity.clientCrashReporter = () -> ClientPlayNetworking.send(new ModNetworking.JetControlPayload(ModNetworking.JET_CRASH));
		// (a loop that the sound engine skips because the aircraft is too far away is tried again on the next tick)
		FighterJetEntity.clientSoundStarter = jet -> {
			if (Minecraft.getInstance().getSoundManager().play(new JetSoundInstance(jet)) == SoundEngine.PlayResult.NOT_STARTED) {
				jet.soundPlaying = false;
			}
		};
		de.militarymod.entity.GunshipEntity.clientSoundStarter = ship -> {
			if (Minecraft.getInstance().getSoundManager().play(new GunshipSoundInstance(ship)) == SoundEngine.PlayResult.NOT_STARTED) {
				ship.soundPlaying = false;
			}
		};
		de.militarymod.entity.AttackHelicopterEntity.clientSoundStarter = heli -> {
			if (Minecraft.getInstance().getSoundManager().play(new HelicopterSoundInstance(heli)) == SoundEngine.PlayResult.NOT_STARTED) {
				heli.soundPlaying = false;
			}
		};

		// the map
		ClientTickEvents.START_CLIENT_TICK.register(client -> {
			while (mapKey.consumeClick()) {
				if (client.player != null && client.gui.screen() == null) {
					TerritoryScreen.request();
				}
			}
		});
		ClientPlayNetworking.registerGlobalReceiver(de.militarymod.network.MapPayloads.Ground.TYPE,
			(payload, context) -> TerritoryScreen.onGround(payload));
		ClientPlayNetworking.registerGlobalReceiver(de.militarymod.network.MapPayloads.State.TYPE,
			(payload, context) -> TerritoryScreen.onState(context.client(), payload));

		// the general's display
		ClientTickEvents.START_CLIENT_TICK.register(client -> {
			while (armyKey.consumeClick()) {
				if (client.player != null && client.gui.screen() == null && !ArmyHud.toggle()) {
					client.player.sendOverlayMessage(Component.translatable("message.militarymod.army_elsewhere"));
				}
			}
		});
		ClientPlayNetworking.registerGlobalReceiver(de.militarymod.network.ArmyPayloads.State.TYPE,
			(payload, context) -> ArmyHud.update(payload));
		ClientPlayConnectionEvents.DISCONNECT.register((handler, client) -> ArmyHud.clear());

		// the menu of the units
		ClientTickEvents.START_CLIENT_TICK.register(client -> {
			while (unitsKey.consumeClick()) {
				if (client.player != null && client.gui.screen() == null) {
					ClientPlayNetworking.send(new de.militarymod.network.UnitPayloads.Act(de.militarymod.network.UnitPayloads.Action.OPEN.ordinal(),
						java.util.Optional.empty(), java.util.Optional.empty(), java.util.Optional.empty(), 0, 0, ""));
				}
			}
		});
		ClientPlayNetworking.registerGlobalReceiver(de.militarymod.network.UnitPayloads.State.TYPE, (payload, context) -> {
			if (context.client().gui.screen() instanceof UnitScreen screen) {
				screen.update(payload);
			} else if (payload.open() && context.client().gui.screen() == null) {
				context.client().gui.setScreen(new UnitScreen(payload));
			}
		});
		ClientPlayNetworking.registerGlobalReceiver(de.militarymod.network.ShopPayloads.State.TYPE, (payload, context) -> {
			if (context.client().gui.screen() instanceof ShopScreen screen) {
				screen.update(payload);
			} else if (payload.open()) {
				context.client().gui.setScreen(new ShopScreen(payload));
			}
		});
		ClientPlayNetworking.registerGlobalReceiver(ModNetworking.OpenConsolePayload.TYPE, (payload, context) ->
			context.client().gui.setScreen(new CommandCenterScreen(payload)));
		ClientPlayNetworking.registerGlobalReceiver(ModNetworking.RadarDataPayload.TYPE, (payload, context) -> {
			if (context.client().gui.screen() instanceof RadarScreen radar && radar.matches(payload)) {
				radar.update(payload);
			} else {
				context.client().gui.setScreen(new RadarScreen(payload));
			}
		});
		ClientPlayNetworking.registerGlobalReceiver(ModNetworking.OpenSatellitePayload.TYPE, (payload, context) ->
			context.client().gui.setScreen(new SatelliteScreen(payload)));
		// the picture, the progress and the messages of a scan go to the stealth bomber's satellite view while that is open
		ClientPlayNetworking.registerGlobalReceiver(ModNetworking.SatelliteProgressPayload.TYPE, (payload, context) -> {
			if (context.client().gui.screen() instanceof StealthStrikeScreen) {
				StealthStrikeScreen.onProgress(payload);
			} else {
				SatelliteScreen.onProgress(payload);
			}
		});
		ClientPlayNetworking.registerGlobalReceiver(ModNetworking.SatelliteImagePayload.TYPE, (payload, context) -> {
			if (context.client().gui.screen() instanceof StealthStrikeScreen) {
				StealthStrikeScreen.onImage(payload);
			} else {
				SatelliteScreen.onImage(payload);
			}
		});
		ClientPlayNetworking.registerGlobalReceiver(ModNetworking.StealthTrackPayload.TYPE, (payload, context) -> StealthStrikeScreen.onTrack(payload));
		ClientPlayNetworking.registerGlobalReceiver(ModNetworking.SpaceTracksPayload.TYPE, (payload, context) -> {
			if (context.client().gui.screen() instanceof OrbitScreen orbit && orbit.matches(payload)) {
				orbit.update(payload);
			} else if (payload.open()) {
				context.client().gui.setScreen(new OrbitScreen(payload));
			}
		});
		ClientPlayNetworking.registerGlobalReceiver(ModNetworking.SatelliteStatusPayload.TYPE, (payload, context) -> {
			if (context.client().gui.screen() instanceof StealthStrikeScreen) {
				StealthStrikeScreen.onStatus(payload);
			} else if (context.client().gui.screen() instanceof SatelliteScreen) {
				SatelliteScreen.onStatus(payload);
			} else if (context.client().gui.screen() instanceof OrbitScreen) {
				OrbitScreen.onStatus(payload);
			}
			TransferStatus.show(payload.message(), payload.ok());
		});
		ClientPlayNetworking.registerGlobalReceiver(ModNetworking.StrikeRadarPayload.TYPE, (payload, context) -> StrikeRadar.onRadar(payload));
		ClientPlayNetworking.registerGlobalReceiver(ModNetworking.SamLockPayload.TYPE, (payload, context) -> ThreatWarning.onLock(payload));
		ClientPlayNetworking.registerGlobalReceiver(ModNetworking.RaptorRadarPayload.TYPE, (payload, context) -> RaptorHud.onRadar(payload));
		ClientPlayNetworking.registerGlobalReceiver(ModNetworking.CarrierApproachPayload.TYPE, (payload, context) -> CarrierApproach.onApproach(payload));
		ClientPlayNetworking.registerGlobalReceiver(ModNetworking.DroneLinkPayload.TYPE, (payload, context) -> DroneClient.onLink(payload));
		// USB radio: read first, so that the drone's input of this tick is up to date; the view turns after the tick
		ClientTickEvents.START_CLIENT_TICK.register(ControllerInput::tick);
		ClientTickEvents.START_CLIENT_TICK.register(DroneClient::tick);
		ClientTickEvents.END_CLIENT_TICK.register(DroneClient::afterTick);
		ClientTickEvents.END_CLIENT_TICK.register(DroneSounds::tick);
		ClientTickEvents.START_CLIENT_TICK.register(client -> {
			// transfer key: the mark of the laser designator goes onto the target memory
			while (transferKey.consumeClick()) {
				if (client.player != null && client.gui.screen() == null) {
					ClientPlayNetworking.send(ModNetworking.TransferTargetPayload.INSTANCE);
				}
			}
		});
		ClientTickEvents.START_CLIENT_TICK.register(client -> {
			while (controllerKey.consumeClick()) {
				if (client.player != null && client.gui.screen() == null) {
					client.gui.setScreen(new ControllerScreen());
				}
			}
		});
		ClientLifecycleEvents.CLIENT_STOPPING.register(client -> ControllerInput.shutdown());

		ClientTickEvents.END_CLIENT_TICK.register(client -> {
			while (reloadKey.consumeClick()) {
				if (client.player != null) {
					ClientPlayNetworking.send(ModNetworking.ReloadPayload.INSTANCE);
				}
			}
		});

		// Missile truck: left-click opens the fire control, right-click launches a loaded falcon drone.
		ClientTickEvents.START_CLIENT_TICK.register(client -> {
			if (client.player == null || client.gui.screen() != null || DroneClient.controlling()
				|| !(client.player.getVehicle() instanceof MissileTruckEntity truck)) {
				return;
			}
			boolean open = false;
			while (client.options.keyAttack.consumeClick()) {
				open = true;
			}
			if (open) {
				ClientPlayNetworking.send(ModNetworking.TruckConsolePayload.INSTANCE);
			}
			if (truck.firstDrone() >= 0) {
				boolean launch = false;
				while (client.options.keyUse.consumeClick()) {
					launch = true;
				}
				client.options.keyUse.setDown(false);
				if (launch) {
					ClientPlayNetworking.send(ModNetworking.TruckLaunchPayload.INSTANCE);
				}
			}
		});

		// Fighter jet: left click = cannon (hold), right click = rocket / bomb, V = switch weapon.
		// Strike fighter: right click = cruise missile at the selected mark, middle click = mark, V = radar screen.
		ClientTickEvents.START_CLIENT_TICK.register(client -> {
			if (client.player == null || !(client.player.getVehicle() instanceof FighterJetEntity jet)) {
				return;
			}
			if (client.gui.screen() != null) {
				return;
			}
			if (jet instanceof de.militarymod.entity.TransportPlaneEntity && jet.getControllingPassenger() != client.player) {
				// a passenger of the transport plane does not fly it
				return;
			}
			boolean fire = false;
			while (client.options.keyAttack.consumeClick()) {
				fire = true;
			}
			if (!(jet instanceof de.militarymod.entity.SpyPlaneEntity) && !(jet instanceof de.militarymod.entity.StealthBomberEntity)
				&& !(jet instanceof de.militarymod.entity.TransportPlaneEntity)
				&& (fire || client.options.keyAttack.isDown())) {
				ClientPlayNetworking.send(new ModNetworking.JetControlPayload(ModNetworking.JET_CANNON));
			}
			if (jet instanceof de.militarymod.entity.SpyPlaneEntity spy) {
				// unarmed: right click copies the selected mark onto the target designator, middle click marks, V = radar map
				while (client.options.keyUse.consumeClick()) {
					StrikeRadar.designateSelected(client, spy);
				}
				while (client.options.keyPickItem.consumeClick()) {
					StrikeRadar.markLook(client, spy);
				}
				while (jetWeaponKey.consumeClick()) {
					client.gui.setScreen(new StrikeRadarScreen(spy));
				}
			} else if (jet instanceof de.militarymod.entity.StealthBomberEntity) {
				// no guns: V opens the satellite view, where the target is picked and the guided bomb released
				while (jetWeaponKey.consumeClick()) {
					client.gui.setScreen(new StealthStrikeScreen());
				}
			} else if (jet instanceof de.militarymod.entity.StrikeJetEntity strike) {
				while (client.options.keyUse.consumeClick()) {
					StrikeRadar.fireNext(client, strike);
				}
				while (client.options.keyPickItem.consumeClick()) {
					StrikeRadar.markLook(client, strike);
				}
				while (jetWeaponKey.consumeClick()) {
					client.gui.setScreen(new StrikeRadarScreen(strike));
				}
			} else {
				while (client.options.keyUse.consumeClick()) {
					ClientPlayNetworking.send(new ModNetworking.JetControlPayload(ModNetworking.JET_SECONDARY));
				}
				while (jetWeaponKey.consumeClick()) {
					ClientPlayNetworking.send(new ModNetworking.JetControlPayload(ModNetworking.JET_SWITCH));
				}
			}
			client.options.keyUse.setDown(false);
		});

		// Heavy bomber: the bomb-sight camera (key). All aircraft: the chase camera distance.
		ClientTickEvents.START_CLIENT_TICK.register(client -> {
			while (bombSightKey.consumeClick()) {
				if (client.gui.screen() == null && BomberCamera.piloting(client.player)) {
					BomberCamera.toggle();
				}
			}
			ChaseZoom.tick(client);
		});

		// Flares (jets, gunship pilot and fire control) and the radar warning receiver.
		ClientTickEvents.START_CLIENT_TICK.register(client -> {
			boolean pressed = false;
			while (flareKey.consumeClick()) {
				pressed = true;
			}
			if (!pressed || client.player == null || client.gui.screen() != null || !ThreatWarning.canFlare(client.player)) {
				return;
			}
			if (client.player.getRootVehicle() instanceof de.militarymod.entity.GunshipEntity) {
				ClientPlayNetworking.send(new ModNetworking.GunshipControlPayload(ModNetworking.GUNSHIP_FLARES));
			} else if (client.player.getRootVehicle() instanceof de.militarymod.entity.AttackHelicopterEntity) {
				ClientPlayNetworking.send(new ModNetworking.HelicopterControlPayload(de.militarymod.entity.AttackHelicopterEntity.ACTION_FLARES));
			} else {
				ClientPlayNetworking.send(new ModNetworking.JetControlPayload(ModNetworking.JET_FLARES));
			}
			ThreatWarning.onFlares(client);
		});
		ClientTickEvents.END_CLIENT_TICK.register(ThreatWarning::tick);
		ClientTickEvents.END_CLIENT_TICK.register(RaptorHud::tick);
		ClientTickEvents.END_CLIENT_TICK.register(StealthStrikeScreen::tickState);
		ClientTickEvents.END_CLIENT_TICK.register(SatelliteScreen::tickState);
		ClientTickEvents.END_CLIENT_TICK.register(StrikeRadar::tick);

		// G on foot (or in a small boat): into the room below the deck of the ship next to you, and out of it again.
		// In the boat it moors it at the dock of the carrier, and in the boat of the dock it puts it out to sea.
		ClientTickEvents.START_CLIENT_TICK.register(client -> {
			if (client.player == null || client.gui.screen() != null) {
				return;
			}
			if (client.player.getVehicle() != null && !(client.player.getVehicle() instanceof net.minecraft.world.entity.vehicle.boat.AbstractBoat)) {
				return;
			}
			while (gunshipSeatKey.consumeClick()) {
				ClientPlayNetworking.send(new ModNetworking.ShipInteriorPayload());
			}
		});

		// Warships: left click fires the weapon of the station (the flak gun keeps firing while the button is held),
		// V switches (missile / aircraft type), G changes the destroyer's station, X the air-defence mode.
		ClientTickEvents.START_CLIENT_TICK.register(client -> {
			if (client.player == null || !(client.player.getVehicle() instanceof de.militarymod.entity.ShipEntity ship)) {
				ShipHud.resetStation();
				return;
			}
			if (client.gui.screen() != null) {
				// Chat / inventory is open: only pause the controls. Resetting here would drop the zoom and the first-person camera.
				return;
			}
			boolean click = false;
			while (client.options.keyAttack.consumeClick()) {
				click = true;
			}
			int seat = ship.seatOf(client.player);
			boolean destroyer = ship.type() == de.militarymod.entity.ShipEntity.Type.DESTROYER;
			boolean holdFire = destroyer && seat == de.militarymod.entity.ShipEntity.STATION_FLAK;
			if (click && !holdFire || holdFire && (click || client.options.keyAttack.isDown())) {
				ClientPlayNetworking.send(new ModNetworking.ShipControlPayload(de.militarymod.entity.ShipEntity.ACTION_PRIMARY));
			}
			while (jetWeaponKey.consumeClick()) {
				ClientPlayNetworking.send(new ModNetworking.ShipControlPayload(de.militarymod.entity.ShipEntity.ACTION_SECONDARY));
			}
			while (gunshipSeatKey.consumeClick()) {
				if (client.hasShiftDown()) {
					// Shift + G: down into the room below the deck
					ClientPlayNetworking.send(new ModNetworking.ShipInteriorPayload());
				} else if (destroyer) {
					ClientPlayNetworking.send(new ModNetworking.ShipControlPayload(de.militarymod.entity.ShipEntity.ACTION_SEAT));
				}
			}
			while (shipAirDefenseKey.consumeClick()) {
				ClientPlayNetworking.send(new ModNetworking.ShipControlPayload(de.militarymod.entity.ShipEntity.ACTION_AA_MODE));
			}
			ShipHud.stationChanged(client, ship, seat);
		});

		// Escort boat: the key walks through the submarines the sonar hears, the torpedoes stick to the picked one.
		ClientTickEvents.START_CLIENT_TICK.register(client -> {
			while (sonarTargetKey.consumeClick()) {
				if (client.player != null && client.gui.screen() == null && client.player.getVehicle() instanceof de.militarymod.entity.AswBoatEntity) {
					ClientPlayNetworking.send(new ModNetworking.SubmarineControlPayload(de.militarymod.entity.AswBoatEntity.ACTION_LOCK));
				}
			}
		});

		// Submarine: left click launches the selected missile, V switches cruise / ballistic, H opens the fire control.
		// The escort boat uses the same keys: left click fires the torpedo or lays the mine, V switches, H pings the sonar.
		ClientTickEvents.START_CLIENT_TICK.register(client -> {
			if (client.player == null || !(client.player.getVehicle() instanceof de.militarymod.entity.SubmarineEntity
				|| client.player.getVehicle() instanceof de.militarymod.entity.AswBoatEntity) || client.gui.screen() != null) {
				return;
			}
			while (client.options.keyAttack.consumeClick()) {
				ClientPlayNetworking.send(new ModNetworking.SubmarineControlPayload(de.militarymod.entity.SubmarineEntity.ACTION_FIRE));
			}
			while (jetWeaponKey.consumeClick()) {
				ClientPlayNetworking.send(new ModNetworking.SubmarineControlPayload(de.militarymod.entity.SubmarineEntity.ACTION_SWITCH));
			}
			while (gunshipAutopilotKey.consumeClick()) {
				ClientPlayNetworking.send(new ModNetworking.SubmarineControlPayload(de.militarymod.entity.SubmarineEntity.ACTION_CONSOLE));
			}
		});

		// Convoy vehicles: left click fires (the roof machine gun keeps firing while the button is held), right click
		// works the radar / laser rangefinder, the air-defence key changes the SAM mode of the anti-air vehicle.
		ClientTickEvents.START_CLIENT_TICK.register(client -> {
			if (client.player == null || !(client.player.getVehicle() instanceof ConvoyVehicleEntity vehicle) || client.gui.screen() != null) {
				return;
			}
			int seat = vehicle.seatOf(client.player);
			boolean click = false;
			while (client.options.keyAttack.consumeClick()) {
				click = true;
			}
			boolean holdFire = seat == vehicle.gunnerSeat();
			if (vehicle.usesPrimary(seat) && (click || holdFire && client.options.keyAttack.isDown())) {
				ClientPlayNetworking.send(new ModNetworking.VehicleControlPayload(ConvoyVehicleEntity.ACTION_PRIMARY));
			}
			if (vehicle.usesSecondary(seat)) {
				while (client.options.keyUse.consumeClick()) {
					ClientPlayNetworking.send(new ModNetworking.VehicleControlPayload(ConvoyVehicleEntity.ACTION_SECONDARY));
				}
				client.options.keyUse.setDown(false);
			}
			while (shipAirDefenseKey.consumeClick()) {
				if (vehicle.usesMode()) {
					ClientPlayNetworking.send(new ModNetworking.VehicleControlPayload(ConvoyVehicleEntity.ACTION_MODE));
				}
			}
		});

		// Gunship: left click fires the station's weapon, right click opens the radar (pilot / fire control),
		// G changes the seat, H switches the autopilot.
		ClientTickEvents.START_CLIENT_TICK.register(client -> {
			if (client.player == null || !(client.player.getVehicle() instanceof de.militarymod.entity.GunshipEntity ship) || client.gui.screen() != null) {
				return;
			}
			int seat = ship.seatOf(client.player);
			boolean click = false;
			while (client.options.keyAttack.consumeClick()) {
				click = true;
			}
			if (seat > de.militarymod.entity.GunshipEntity.SEAT_PILOT && (click || client.options.keyAttack.isDown())) {
				net.minecraft.world.phys.Vec3 target = GunshipAim.target(client.player, ship);
				ClientPlayNetworking.send(new ModNetworking.GunshipFirePayload(client.player.getYRot(), client.player.getXRot(),
					target != null, target != null ? target : net.minecraft.world.phys.Vec3.ZERO));
				GunshipHud.onFire(ship, seat, client);
			}
			boolean use = false;
			while (client.options.keyUse.consumeClick()) {
				use = true;
			}
			client.options.keyUse.setDown(false);
			if (use && (seat == de.militarymod.entity.GunshipEntity.SEAT_PILOT || seat == de.militarymod.entity.GunshipEntity.SEAT_COMMAND)) {
				ClientPlayNetworking.send(new ModNetworking.GunshipControlPayload(ModNetworking.GUNSHIP_RADAR));
			}
			while (gunshipSeatKey.consumeClick()) {
				ClientPlayNetworking.send(new ModNetworking.GunshipControlPayload(ModNetworking.GUNSHIP_SEAT));
			}
			while (gunshipAutopilotKey.consumeClick()) {
				ClientPlayNetworking.send(new ModNetworking.GunshipControlPayload(ModNetworking.GUNSHIP_AUTOPILOT));
			}
		});

		// Gunship stations: keep the crosshair on the same spot on the ground while the gunship circles.
		ClientTickEvents.END_CLIENT_TICK.register(GunshipAim::tick);

		// Attack helicopter: left click = cannon (hold), right click = rockets / guided missile, V = switch, G = seat.
		ClientTickEvents.START_CLIENT_TICK.register(client -> {
			if (client.player == null || !(client.player.getVehicle() instanceof de.militarymod.entity.AttackHelicopterEntity heli)) {
				HelicopterHud.reset();
				return;
			}
			if (client.gui.screen() != null) {
				return;
			}
			int seat = heli.seatOf(client.player);
			HelicopterHud.stationChanged(client, heli, seat);
			boolean click = false;
			while (client.options.keyAttack.consumeClick()) {
				click = true;
			}
			boolean secondary = false;
			while (client.options.keyUse.consumeClick()) {
				secondary = true;
			}
			client.options.keyUse.setDown(false);
			if (click || client.options.keyAttack.isDown()) {
				sendHelicopterFire(client, heli, de.militarymod.entity.AttackHelicopterEntity.FIRE_GUN);
			}
			if (secondary) {
				sendHelicopterFire(client, heli, de.militarymod.entity.AttackHelicopterEntity.FIRE_SECONDARY);
			}
			while (jetWeaponKey.consumeClick()) {
				ClientPlayNetworking.send(new ModNetworking.HelicopterControlPayload(de.militarymod.entity.AttackHelicopterEntity.ACTION_SWITCH));
			}
			while (gunshipSeatKey.consumeClick()) {
				ClientPlayNetworking.send(new ModNetworking.HelicopterControlPayload(de.militarymod.entity.AttackHelicopterEntity.ACTION_SEAT));
			}
		});

		// Tank cannon: read the attack key at the START of the tick, before vanilla consumes the click.
		ClientTickEvents.START_CLIENT_TICK.register(client -> {
			if (client.player == null || client.gui.screen() != null || !(client.player.getVehicle() instanceof TankEntity)) {
				return;
			}
			boolean fire = false;
			while (client.options.keyAttack.consumeClick()) {
				fire = true;
			}
			if (fire || client.options.keyAttack.isDown()) {
				ClientPlayNetworking.send(ModNetworking.TankFirePayload.INSTANCE);
			}
		});

		// the drone has its own crosshair
		HudElementRegistry.replaceElement(VanillaHudElements.CROSSHAIR, original -> (graphics, delta) -> {
			if (!DroneClient.controlling()) {
				original.extractRenderState(graphics, delta);
			}
		});

		HudElementRegistry.attachElementAfter(VanillaHudElements.HOTBAR, MilitaryMod.id("ammo_hud"), (graphics, delta) -> {
			Minecraft mc = Minecraft.getInstance();
			if (mc.player == null) {
				return;
			}
			de.militarymod.entity.DroneEntity piloted = DroneClient.drone(mc);
			if (piloted != null) {
				DroneHud.draw(graphics, mc, piloted);
				return;
			}
			ThreatWarning.draw(graphics, mc);
			ArmyHud.draw(graphics, mc);
			if (mc.player.getVehicle() instanceof FighterJetEntity lander && !(lander instanceof de.militarymod.entity.HeavyBomberEntity)
				&& !(lander instanceof de.militarymod.entity.StealthBomberEntity) && !(lander instanceof de.militarymod.entity.TransportPlaneEntity)
				|| mc.player.getVehicle() instanceof de.militarymod.entity.AttackHelicopterEntity) {
				CarrierApproach.draw(graphics, mc, delta.getGameTimeDeltaPartialTick(true));
			}
			if (mc.player.getVehicle() instanceof de.militarymod.entity.ShipEntity warship) {
				ShipHud.draw(graphics, mc, warship);
				return;
			}
			if (mc.player.getVehicle() instanceof de.militarymod.entity.SubmarineEntity sub) {
				SubmarineHud.draw(graphics, mc, sub);
				return;
			}
			if (mc.player.getVehicle() instanceof de.militarymod.entity.AswBoatEntity boat) {
				AswBoatHud.draw(graphics, mc, boat);
				return;
			}
			if (mc.player.getVehicle() instanceof de.militarymod.entity.GunshipEntity ship) {
				GunshipHud.draw(graphics, mc, ship, ship.seatOf(mc.player), delta.getGameTimeDeltaPartialTick(true));
				return;
			}
			if (mc.player.getVehicle() instanceof de.militarymod.entity.AttackHelicopterEntity heli) {
				HelicopterHud.draw(graphics, mc, heli, heli.seatOf(mc.player), delta.getGameTimeDeltaPartialTick(true));
				return;
			}
			if (mc.player.getVehicle() instanceof de.militarymod.entity.HeavyBomberEntity bomber) {
				BomberHud.draw(graphics, mc, bomber, delta.getGameTimeDeltaPartialTick(true));
				return;
			}
			if (mc.player.getVehicle() instanceof de.militarymod.entity.TransportPlaneEntity transport) {
				TransportHud.draw(graphics, mc, transport);
				return;
			}
			if (mc.player.getVehicle() instanceof de.militarymod.entity.ParachuteEntity chute) {
				ParachuteHud.draw(graphics, mc, chute);
				return;
			}
			if (mc.player.getVehicle() instanceof de.militarymod.entity.StealthBomberEntity stealth) {
				StealthHud.draw(graphics, mc, stealth, delta.getGameTimeDeltaPartialTick(true));
				return;
			}
			if (mc.player.getVehicle() instanceof de.militarymod.entity.RaptorEntity raptor) {
				RaptorHud.draw(graphics, mc, raptor, delta.getGameTimeDeltaPartialTick(true));
				return;
			}
			if (mc.player.getVehicle() instanceof de.militarymod.entity.WarthogEntity warthog) {
				WarthogHud.draw(graphics, mc, warthog, delta.getGameTimeDeltaPartialTick(true));
				return;
			}
			if (mc.player.getVehicle() instanceof FighterJetEntity radarJet && StrikeRadar.isRadarJet(radarJet)) {
				StrikeHud.draw(graphics, mc, radarJet, delta.getGameTimeDeltaPartialTick(true));
				return;
			}
			net.minecraft.network.chat.Component text = null;
			int color = 0xFFFFFFFF;
			ItemStack held = mc.player.getMainHandItem();
			boolean vehicle = mc.player.getVehicle() instanceof TankEntity || mc.player.getVehicle() instanceof MissileTruckEntity
				|| mc.player.getVehicle() instanceof FighterJetEntity || mc.player.getVehicle() instanceof ConvoyVehicleEntity;
			if (mc.player.getVehicle() instanceof FighterJetEntity jet) {
				int rounds = mc.player.getAbilities().instabuild ? -1 : AmmoHelper.count(mc.player, de.militarymod.item.ModItems.BULLET_50BMG);
				net.minecraft.network.chat.Component weapon = net.minecraft.network.chat.Component.translatable("hud.militarymod.jet_weapon." + jet.weapon(),
					jet.weapon() == FighterJetEntity.WEAPON_ROCKETS ? jet.rockets() : jet.bombs());
				text = net.minecraft.network.chat.Component.translatable("hud.militarymod.jet",
					(int) Math.round(jet.speed() * 72.0), (int) jet.getY(), Math.round(jet.throttle() * 100), weapon,
					rounds < 0 ? "∞" : String.valueOf(rounds), (int) jet.getHealth(), (int) jet.getMaxHealth());
				color = jet.speed() < jet.stallSpeed() && !jet.onGround() ? 0xFFFF5050 : 0xFF60E0FF;
				if (jet.weapon() == FighterJetEntity.WEAPON_BOMBS && jet.bombs() > 0 && !jet.onGround()) {
					BombSight.draw(graphics, mc, jet, delta.getGameTimeDeltaPartialTick(true));
				}
				if (jet.speed() < jet.stallSpeed() && !jet.onGround() && mc.player.tickCount / 5 % 2 == 0) {
					net.minecraft.network.chat.Component stall = net.minecraft.network.chat.Component.translatable("hud.militarymod.jet_stall");
					graphics.centeredText(mc.font, stall, graphics.guiWidth() / 2, graphics.guiHeight() / 2 + 20, 0xFFFF4040);
				}
			} else if (mc.player.getVehicle() instanceof ConvoyVehicleEntity convoy) {
				text = convoy.statusLine();
				color = 0xFFE0C040;
				net.minecraft.network.chat.Component hint = net.minecraft.network.chat.Component.translatable(convoy.hintKey(convoy.seatOf(mc.player)),
					shipAirDefenseKey.getTranslatedKeyMessage());
				int hw = mc.font.width(hint);
				int hy = graphics.guiHeight() - 72 - 16;
				graphics.fill((graphics.guiWidth() - hw) / 2 - 4, hy - 3, (graphics.guiWidth() + hw) / 2 + 4, hy + 11, 0x70000000);
				graphics.text(mc.font, hint, (graphics.guiWidth() - hw) / 2, hy, 0xFFB0B0B0, true);
			} else if (mc.player.getVehicle() instanceof MissileTruckEntity truck) {
				text = net.minecraft.network.chat.Component.translatable("hud.militarymod.truck",
					slotName(truck, 0), slotName(truck, 1), (int) truck.getHealth(), (int) truck.getMaxHealth());
				color = 0xFFE0C040;
			} else if (mc.player.getVehicle() instanceof TankEntity tank) {
				int shells = mc.player.getAbilities().instabuild ? -1 : AmmoHelper.count(mc.player, de.militarymod.item.ModItems.TANK_SHELL);
				text = net.minecraft.network.chat.Component.translatable("hud.militarymod.tank", shells < 0 ? "∞" : String.valueOf(shells), (int) tank.getHealth(), (int) tank.getMaxHealth(), Math.max(0, tank.getFireCooldown() / 20 + (tank.getFireCooldown() > 0 ? 1 : 0)));
				color = 0xFFE0C040;
			} else if (held.getItem() instanceof GunItem gun) {
				int ammo = GunItem.ammo(held);
				net.minecraft.network.chat.Component reserve;
				if (gun.stats().magazineFed()) {
					int mags = 0;
					for (ItemStack s : mc.player.getInventory().getNonEquipmentItems()) {
						if (s.is(gun.stats().magazine().get()) && GunItem.ammo(s) > 0) {
							mags += s.getCount();
						}
					}
					reserve = net.minecraft.network.chat.Component.translatable("hud.militarymod.magazines", mags);
				} else {
					reserve = net.minecraft.network.chat.Component.translatable("hud.militarymod.reserve", AmmoHelper.count(mc.player, gun.stats().ammo().get()));
				}
				text = net.minecraft.network.chat.Component.literal(ammo + " / " + gun.stats().capacity() + "   ").append(reserve);
				color = ammo == 0 ? 0xFFFF5050 : 0xFFFFFFFF;
			} else if (held.getItem() instanceof LauncherItem) {
				text = net.minecraft.network.chat.Component.translatable(GunItem.ammo(held) > 0 ? "hud.militarymod.loaded" : "hud.militarymod.unloaded");
				color = GunItem.ammo(held) > 0 ? 0xFF60FF60 : 0xFFFF5050;
			} else if (held.getItem() instanceof MagazineItem mag) {
				text = net.minecraft.network.chat.Component.translatable("hud.militarymod.magazine", held.getOrDefault(ModComponents.AMMO, 0), mag.capacity());
			}
			if (text != null) {
				int w = mc.font.width(text);
				int x = vehicle ? (graphics.guiWidth() - w) / 2 : graphics.guiWidth() - w - 8;
				int y = graphics.guiHeight() - (vehicle ? 72 : 20);
				graphics.fill(x - 4, y - 4, x + w + 4, y + 12, 0x90000000);
				graphics.text(mc.font, text, x, y, color, true);
			}
		});
	}

	/** Model layer and renderer of one convoy vehicle. */
	/** Sends the fire request of the attack helicopter together with the point the crosshair rests on. */
	private static void sendHelicopterFire(Minecraft client, de.militarymod.entity.AttackHelicopterEntity heli, int action) {
		net.minecraft.world.phys.Vec3 target = HelicopterAim.target(client.player, heli);
		ClientPlayNetworking.send(new ModNetworking.HelicopterFirePayload(action, client.player.getYRot(), client.player.getXRot(),
			target != null, target != null ? target : net.minecraft.world.phys.Vec3.ZERO));
	}

	private static <T extends ConvoyVehicleEntity> void convoy(EntityType<T> type, ConvoyModel.Kind kind) {
		ModelLayerRegistry.registerModelLayer(ConvoyModel.layer(kind), () -> ConvoyModel.createLayer(kind));
		EntityRendererRegistry.register(type, ctx -> new ConvoyRenderer<T>(ctx, kind));
	}

	private static net.minecraft.network.chat.Component slotName(MissileTruckEntity truck, int rail) {
		if (truck.hasDrone(rail)) {
			return net.minecraft.network.chat.Component.translatable("hud.militarymod.slot.falcon");
		}
		return net.minecraft.network.chat.Component.translatable("hud.militarymod.slot." + truck.slot(rail).getSerializedName());
	}
}
