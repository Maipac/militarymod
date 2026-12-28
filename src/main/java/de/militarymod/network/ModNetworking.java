package de.militarymod.network;

import de.militarymod.MilitaryMod;
import de.militarymod.block.CommandCenterBlock;
import de.militarymod.entity.TankEntity;
import net.minecraft.core.BlockPos;
import net.minecraft.network.codec.ByteBufCodecs;
import de.militarymod.item.Reloadable;
import net.fabricmc.fabric.api.networking.v1.PayloadTypeRegistry;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.Vec3;

public final class ModNetworking {
	/** Client -> server: reload key pressed. */
	public record ReloadPayload() implements CustomPacketPayload {
		public static final ReloadPayload INSTANCE = new ReloadPayload();
		public static final Type<ReloadPayload> TYPE = new Type<>(MilitaryMod.id("reload"));
		public static final StreamCodec<RegistryFriendlyByteBuf, ReloadPayload> CODEC = StreamCodec.unit(INSTANCE);

		@Override
		public Type<? extends CustomPacketPayload> type() {
			return TYPE;
		}
	}

	/** Client -> server: switch the night vision goggles the player wears on or off. */
	public record NightVisionPayload() implements CustomPacketPayload {
		public static final NightVisionPayload INSTANCE = new NightVisionPayload();
		public static final Type<NightVisionPayload> TYPE = new Type<>(MilitaryMod.id("night_vision"));
		public static final StreamCodec<RegistryFriendlyByteBuf, NightVisionPayload> CODEC = StreamCodec.unit(INSTANCE);

		@Override
		public Type<? extends CustomPacketPayload> type() {
			return TYPE;
		}
	}

	/** Client -> server: fire the tank cannon. */
	public record TankFirePayload() implements CustomPacketPayload {
		public static final TankFirePayload INSTANCE = new TankFirePayload();
		public static final Type<TankFirePayload> TYPE = new Type<>(MilitaryMod.id("tank_fire"));
		public static final StreamCodec<RegistryFriendlyByteBuf, TankFirePayload> CODEC = StreamCodec.unit(INSTANCE);

		@Override
		public Type<? extends CustomPacketPayload> type() {
			return TYPE;
		}
	}

	public static final int MODE_COMMAND_CENTER = 0;
	public static final int MODE_ICBM_COMPLEX = 1;
	public static final int MODE_TRUCK = 2;
	public static final int MODE_SILO = 3;
	public static final int MODE_SUBMARINE = 4;

	/** Server -> client: open the missile console screen with its current status. */
	public record OpenConsolePayload(BlockPos pos, int mode, int vehicleId, int targetX, int targetZ, int pads, int cruise, int ballistic, int icbm, int satellites,
		int weaponSatellites, int asat, int stations, java.util.List<SpaceTrack> tracks) implements CustomPacketPayload {
		public static final Type<OpenConsolePayload> TYPE = new Type<>(MilitaryMod.id("open_console"));
		public static final StreamCodec<RegistryFriendlyByteBuf, OpenConsolePayload> CODEC = StreamCodec.composite(
			BlockPos.STREAM_CODEC, OpenConsolePayload::pos,
			ByteBufCodecs.VAR_INT, OpenConsolePayload::mode,
			ByteBufCodecs.VAR_INT, OpenConsolePayload::vehicleId,
			ByteBufCodecs.VAR_INT, OpenConsolePayload::targetX,
			ByteBufCodecs.VAR_INT, OpenConsolePayload::targetZ,
			ByteBufCodecs.VAR_INT, OpenConsolePayload::pads,
			ByteBufCodecs.VAR_INT, OpenConsolePayload::cruise,
			ByteBufCodecs.VAR_INT, OpenConsolePayload::ballistic,
			ByteBufCodecs.VAR_INT, OpenConsolePayload::icbm,
			ByteBufCodecs.VAR_INT, OpenConsolePayload::satellites,
			ByteBufCodecs.VAR_INT, OpenConsolePayload::weaponSatellites,
			ByteBufCodecs.VAR_INT, OpenConsolePayload::asat,
			ByteBufCodecs.VAR_INT, OpenConsolePayload::stations,
			SpaceTrack.STREAM_CODEC.apply(ByteBufCodecs.list(256)), OpenConsolePayload::tracks,
			OpenConsolePayload::new);

		@Override
		public Type<? extends CustomPacketPayload> type() {
			return TYPE;
		}
	}

	/** Client -> server: open the fire control of the missile truck the player is driving. */
	public record TruckConsolePayload() implements CustomPacketPayload {
		public static final TruckConsolePayload INSTANCE = new TruckConsolePayload();
		public static final Type<TruckConsolePayload> TYPE = new Type<>(MilitaryMod.id("truck_console"));
		public static final StreamCodec<RegistryFriendlyByteBuf, TruckConsolePayload> CODEC = StreamCodec.unit(INSTANCE);

		@Override
		public Type<? extends CustomPacketPayload> type() {
			return TYPE;
		}
	}

	/** Client -> server: console action (save target / fire one / salvo). */
	public record ConsoleActionPayload(BlockPos pos, int vehicleId, int targetX, int targetZ, int action) implements CustomPacketPayload {
		public static final Type<ConsoleActionPayload> TYPE = new Type<>(MilitaryMod.id("console_action"));
		public static final StreamCodec<RegistryFriendlyByteBuf, ConsoleActionPayload> CODEC = StreamCodec.composite(
			BlockPos.STREAM_CODEC, ConsoleActionPayload::pos,
			ByteBufCodecs.VAR_INT, ConsoleActionPayload::vehicleId,
			ByteBufCodecs.VAR_INT, ConsoleActionPayload::targetX,
			ByteBufCodecs.VAR_INT, ConsoleActionPayload::targetZ,
			ByteBufCodecs.VAR_INT, ConsoleActionPayload::action,
			ConsoleActionPayload::new);

		@Override
		public Type<? extends CustomPacketPayload> type() {
			return TYPE;
		}
	}

	/** One radar / satellite contact, relative to the station (or the image centre). */
	public record RadarContact(int type, float dx, float dz, int y, String label, float vx, float vz, float tx, float tz) {
		public static final StreamCodec<RegistryFriendlyByteBuf, RadarContact> STREAM_CODEC = StreamCodec.composite(
			ByteBufCodecs.VAR_INT, RadarContact::type,
			ByteBufCodecs.FLOAT, RadarContact::dx,
			ByteBufCodecs.FLOAT, RadarContact::dz,
			ByteBufCodecs.VAR_INT, RadarContact::y,
			ByteBufCodecs.STRING_UTF8, RadarContact::label,
			ByteBufCodecs.FLOAT, RadarContact::vx,
			ByteBufCodecs.FLOAT, RadarContact::vz,
			ByteBufCodecs.FLOAT, RadarContact::tx,
			ByteBufCodecs.FLOAT, RadarContact::tz,
			RadarContact::new);
	}

	/** Server -> client: radar picture (opens the radar screen or refreshes it). */
	/**
	 * Radar picture. {@code entityId} is -1 for a radar station, otherwise the gunship whose fire-control radar it is;
	 * for a gunship on autopilot {@code orbitDx/orbitDz} give the orbit centre relative to it (NaN without autopilot).
	 */
	public record RadarDataPayload(BlockPos pos, java.util.List<RadarContact> contacts, int entityId, float orbitDx, float orbitDz, float orbitRadius, int range)
		implements CustomPacketPayload {
		public static final Type<RadarDataPayload> TYPE = new Type<>(MilitaryMod.id("radar_data"));
		public static final StreamCodec<RegistryFriendlyByteBuf, RadarDataPayload> CODEC = StreamCodec.composite(
			BlockPos.STREAM_CODEC, RadarDataPayload::pos,
			RadarContact.STREAM_CODEC.apply(ByteBufCodecs.list(256)), RadarDataPayload::contacts,
			ByteBufCodecs.VAR_INT, RadarDataPayload::entityId,
			ByteBufCodecs.FLOAT, RadarDataPayload::orbitDx,
			ByteBufCodecs.FLOAT, RadarDataPayload::orbitDz,
			ByteBufCodecs.FLOAT, RadarDataPayload::orbitRadius,
			ByteBufCodecs.VAR_INT, RadarDataPayload::range,
			RadarDataPayload::new);

		/** A scope with the radius of the radar station ({@code range} is the radius of the picture in blocks). */
		public RadarDataPayload(BlockPos pos, java.util.List<RadarContact> contacts, int entityId, float orbitDx, float orbitDz, float orbitRadius) {
			this(pos, contacts, entityId, orbitDx, orbitDz, orbitRadius, de.militarymod.block.RadarStationBlockEntity.RANGE);
		}

		@Override
		public Type<? extends CustomPacketPayload> type() {
			return TYPE;
		}
	}

	/** Client -> server: the radar screen asks for a fresh picture. */
	public record RadarRequestPayload(BlockPos pos, int entityId) implements CustomPacketPayload {
		public static final Type<RadarRequestPayload> TYPE = new Type<>(MilitaryMod.id("radar_request"));
		public static final StreamCodec<RegistryFriendlyByteBuf, RadarRequestPayload> CODEC = StreamCodec.composite(
			BlockPos.STREAM_CODEC, RadarRequestPayload::pos, ByteBufCodecs.VAR_INT, RadarRequestPayload::entityId, RadarRequestPayload::new);

		@Override
		public Type<? extends CustomPacketPayload> type() {
			return TYPE;
		}
	}

	/** Server -> client: open the satellite terminal. */
	public record OpenSatellitePayload(BlockPos pos, int satellites, int x, int z) implements CustomPacketPayload {
		public static final Type<OpenSatellitePayload> TYPE = new Type<>(MilitaryMod.id("open_satellite"));
		public static final StreamCodec<RegistryFriendlyByteBuf, OpenSatellitePayload> CODEC = StreamCodec.composite(
			BlockPos.STREAM_CODEC, OpenSatellitePayload::pos,
			ByteBufCodecs.VAR_INT, OpenSatellitePayload::satellites,
			ByteBufCodecs.VAR_INT, OpenSatellitePayload::x,
			ByteBufCodecs.VAR_INT, OpenSatellitePayload::z,
			OpenSatellitePayload::new);

		@Override
		public Type<? extends CustomPacketPayload> type() {
			return TYPE;
		}
	}

	/**
	 * One satellite as the screens show it.
	 *
	 * @param kind     {@link de.militarymod.missile.Satellite.Kind} ordinal
	 * @param team     team ordinal, -1 for a free satellite
	 * @param cooldown ticks until a combat satellite can fire again (0: ready)
	 * @param usable   whether the viewer's team may use it
	 * @param hull     condition of a space station in percent (100 for every other kind)
	 * @param crew     players aboard a space station right now
	 */
	public record SpaceTrack(int id, int kind, int team, int cooldown, boolean usable, int hull, int crew) {
		public static final StreamCodec<RegistryFriendlyByteBuf, SpaceTrack> STREAM_CODEC = StreamCodec.composite(
			ByteBufCodecs.VAR_INT, SpaceTrack::id,
			ByteBufCodecs.VAR_INT, SpaceTrack::kind,
			ByteBufCodecs.VAR_INT, SpaceTrack::team,
			ByteBufCodecs.VAR_INT, SpaceTrack::cooldown,
			ByteBufCodecs.BOOL, SpaceTrack::usable,
			ByteBufCodecs.VAR_INT, SpaceTrack::hull,
			ByteBufCodecs.VAR_INT, SpaceTrack::crew,
			SpaceTrack::new);
	}

	/**
	 * Server -> client: every satellite in orbit and the stored target; opens the orbital weapons screen when {@code open}.
	 * {@code aboard} is the id of the space station the viewer is on, -1 on the ground.
	 */
	public record SpaceTracksPayload(BlockPos pos, boolean open, boolean hasTarget, int targetX, int targetZ, int aboard, java.util.List<SpaceTrack> tracks) implements CustomPacketPayload {
		public static final Type<SpaceTracksPayload> TYPE = new Type<>(MilitaryMod.id("space_tracks"));
		public static final StreamCodec<RegistryFriendlyByteBuf, SpaceTracksPayload> CODEC = StreamCodec.composite(
			BlockPos.STREAM_CODEC, SpaceTracksPayload::pos,
			ByteBufCodecs.BOOL, SpaceTracksPayload::open,
			ByteBufCodecs.BOOL, SpaceTracksPayload::hasTarget,
			ByteBufCodecs.VAR_INT, SpaceTracksPayload::targetX,
			ByteBufCodecs.VAR_INT, SpaceTracksPayload::targetZ,
			ByteBufCodecs.VAR_INT, SpaceTracksPayload::aboard,
			SpaceTrack.STREAM_CODEC.apply(ByteBufCodecs.list(256)), SpaceTracksPayload::tracks,
			SpaceTracksPayload::new);

		@Override
		public Type<? extends CustomPacketPayload> type() {
			return TYPE;
		}
	}

	public static final int ORBIT_OPEN = 0;
	public static final int ORBIT_LASER = 1;
	public static final int ORBIT_ROD = 2;
	/** Fly to a space station with the shuttle. */
	public static final int ORBIT_BOARD = 3;

	/** Client -> server: open the orbital weapons screen of a satellite terminal / fire combat satellite {@code satellite}. */
	public record OrbitActionPayload(BlockPos pos, int action, int satellite) implements CustomPacketPayload {
		public static final Type<OrbitActionPayload> TYPE = new Type<>(MilitaryMod.id("orbit_action"));
		public static final StreamCodec<RegistryFriendlyByteBuf, OrbitActionPayload> CODEC = StreamCodec.composite(
			BlockPos.STREAM_CODEC, OrbitActionPayload::pos,
			ByteBufCodecs.VAR_INT, OrbitActionPayload::action,
			ByteBufCodecs.VAR_INT, OrbitActionPayload::satellite,
			OrbitActionPayload::new);

		@Override
		public Type<? extends CustomPacketPayload> type() {
			return TYPE;
		}
	}

	public static final int SAT_SCAN = 0;
	public static final int SAT_DESIGNATE = 1;

	/** Client -> server: satellite terminal action (scan an area / copy a target onto the designator). */
	public record SatelliteActionPayload(BlockPos pos, int action, int x, int z, int scale) implements CustomPacketPayload {
		public static final Type<SatelliteActionPayload> TYPE = new Type<>(MilitaryMod.id("satellite_action"));
		public static final StreamCodec<RegistryFriendlyByteBuf, SatelliteActionPayload> CODEC = StreamCodec.composite(
			BlockPos.STREAM_CODEC, SatelliteActionPayload::pos,
			ByteBufCodecs.VAR_INT, SatelliteActionPayload::action,
			ByteBufCodecs.VAR_INT, SatelliteActionPayload::x,
			ByteBufCodecs.VAR_INT, SatelliteActionPayload::z,
			ByteBufCodecs.VAR_INT, SatelliteActionPayload::scale,
			SatelliteActionPayload::new);

		@Override
		public Type<? extends CustomPacketPayload> type() {
			return TYPE;
		}
	}

	/** Server -> client: scan progress in percent. */
	public record SatelliteProgressPayload(int percent) implements CustomPacketPayload {
		public static final Type<SatelliteProgressPayload> TYPE = new Type<>(MilitaryMod.id("satellite_progress"));
		public static final StreamCodec<RegistryFriendlyByteBuf, SatelliteProgressPayload> CODEC = StreamCodec.composite(
			ByteBufCodecs.VAR_INT, SatelliteProgressPayload::percent, SatelliteProgressPayload::new);

		@Override
		public Type<? extends CustomPacketPayload> type() {
			return TYPE;
		}
	}

	/** Server -> client: result of a terminal action, shown inside the satellite screen. */
	public record SatelliteStatusPayload(net.minecraft.network.chat.Component message, boolean ok) implements CustomPacketPayload {
		public static final Type<SatelliteStatusPayload> TYPE = new Type<>(MilitaryMod.id("satellite_status"));
		public static final StreamCodec<RegistryFriendlyByteBuf, SatelliteStatusPayload> CODEC = StreamCodec.composite(
			net.minecraft.network.chat.ComponentSerialization.TRUSTED_STREAM_CODEC, SatelliteStatusPayload::message,
			ByteBufCodecs.BOOL, SatelliteStatusPayload::ok,
			SatelliteStatusPayload::new);

		@Override
		public Type<? extends CustomPacketPayload> type() {
			return TYPE;
		}
	}

	/** Server -> client: finished reconnaissance image (map colour ids, 128x128) with contacts. */
	public record SatelliteImagePayload(int x, int z, int scale, byte[] colors, java.util.List<RadarContact> markers) implements CustomPacketPayload {
		public static final Type<SatelliteImagePayload> TYPE = new Type<>(MilitaryMod.id("satellite_image"));
		public static final StreamCodec<RegistryFriendlyByteBuf, SatelliteImagePayload> CODEC = StreamCodec.composite(
			ByteBufCodecs.VAR_INT, SatelliteImagePayload::x,
			ByteBufCodecs.VAR_INT, SatelliteImagePayload::z,
			ByteBufCodecs.VAR_INT, SatelliteImagePayload::scale,
			ByteBufCodecs.BYTE_ARRAY, SatelliteImagePayload::colors,
			RadarContact.STREAM_CODEC.apply(ByteBufCodecs.list(512)), SatelliteImagePayload::markers,
			SatelliteImagePayload::new);

		@Override
		public Type<? extends CustomPacketPayload> type() {
			return TYPE;
		}
	}

	public static final int STEALTH_SCAN = 0;
	public static final int STEALTH_DROP = 1;
	public static final int STEALTH_STEER = 2;

	/**
	 * Client -> server: the satellite view of the stealth bomber. SCAN asks for a picture of {@code (x, z)} at the scale {@code arg},
	 * DROP releases a guided nuclear bomb at {@code (x, z)}, STEER points the bomb {@code arg} (its entity id) at {@code (x, z)}.
	 */
	public record StealthActionPayload(int action, int x, int z, int arg) implements CustomPacketPayload {
		public static final Type<StealthActionPayload> TYPE = new Type<>(MilitaryMod.id("stealth_action"));
		public static final StreamCodec<RegistryFriendlyByteBuf, StealthActionPayload> CODEC = StreamCodec.composite(
			ByteBufCodecs.VAR_INT, StealthActionPayload::action,
			ByteBufCodecs.INT, StealthActionPayload::x,
			ByteBufCodecs.INT, StealthActionPayload::z,
			ByteBufCodecs.INT, StealthActionPayload::arg,
			StealthActionPayload::new);

		@Override
		public Type<? extends CustomPacketPayload> type() {
			return TYPE;
		}
	}

	/**
	 * Server -> client: where the guided bomb is and where it is going. {@code phase}: 0 = falling away from the bomber,
	 * 1 = flying to the target, 2 = has gone off (the last message of this bomb).
	 */
	public record StealthTrackPayload(int bombId, float x, float y, float z, int targetX, int targetZ, int groundY, int phase) implements CustomPacketPayload {
		public static final Type<StealthTrackPayload> TYPE = new Type<>(MilitaryMod.id("stealth_track"));
		public static final StreamCodec<RegistryFriendlyByteBuf, StealthTrackPayload> CODEC = StreamCodec.composite(
			ByteBufCodecs.VAR_INT, StealthTrackPayload::bombId,
			ByteBufCodecs.FLOAT, StealthTrackPayload::x,
			ByteBufCodecs.FLOAT, StealthTrackPayload::y,
			ByteBufCodecs.FLOAT, StealthTrackPayload::z,
			ByteBufCodecs.INT, StealthTrackPayload::targetX,
			ByteBufCodecs.INT, StealthTrackPayload::targetZ,
			ByteBufCodecs.INT, StealthTrackPayload::groundY,
			ByteBufCodecs.VAR_INT, StealthTrackPayload::phase,
			StealthTrackPayload::new);

		@Override
		public Type<? extends CustomPacketPayload> type() {
			return TYPE;
		}
	}

	public static final int JET_CANNON = 0;
	public static final int JET_SECONDARY = 1;
	public static final int JET_SWITCH = 2;
	public static final int JET_CRASH = 3;
	public static final int JET_FLARES = 4;

	public static final int GUNSHIP_SEAT = 1;
	public static final int GUNSHIP_AUTOPILOT = 2;
	public static final int GUNSHIP_RADAR = 3;
	public static final int GUNSHIP_FLARES = 4;

	/** Client -> server: a gunship crew action (change seat, autopilot, radar). */
	public record GunshipControlPayload(int action) implements CustomPacketPayload {
		public static final Type<GunshipControlPayload> TYPE = new Type<>(MilitaryMod.id("gunship_control"));
		public static final StreamCodec<RegistryFriendlyByteBuf, GunshipControlPayload> CODEC = StreamCodec.composite(
			ByteBufCodecs.VAR_INT, GunshipControlPayload::action, GunshipControlPayload::new);

		@Override
		public Type<? extends CustomPacketPayload> type() {
			return TYPE;
		}
	}

	/**
	 * Client -> server: the gunner pulls the trigger. Carries the view and, if the crosshair rests on the ground or a
	 * creature, that point, so the shot goes where the gunner sees it even though the client shows the gunship a few
	 * ticks behind the server.
	 */
	public record GunshipFirePayload(float yaw, float pitch, boolean hasTarget, Vec3 target) implements CustomPacketPayload {
		public static final Type<GunshipFirePayload> TYPE = new Type<>(MilitaryMod.id("gunship_fire"));
		public static final StreamCodec<RegistryFriendlyByteBuf, GunshipFirePayload> CODEC = StreamCodec.composite(
			ByteBufCodecs.FLOAT, GunshipFirePayload::yaw,
			ByteBufCodecs.FLOAT, GunshipFirePayload::pitch,
			ByteBufCodecs.BOOL, GunshipFirePayload::hasTarget,
			Vec3.STREAM_CODEC, GunshipFirePayload::target,
			GunshipFirePayload::new);

		@Override
		public Type<? extends CustomPacketPayload> type() {
			return TYPE;
		}
	}

	/** Client -> server: new orbit centre picked on the gunship's radar. */
	public record GunshipOrbitPayload(int entityId, int x, int z) implements CustomPacketPayload {
		public static final Type<GunshipOrbitPayload> TYPE = new Type<>(MilitaryMod.id("gunship_orbit"));
		public static final StreamCodec<RegistryFriendlyByteBuf, GunshipOrbitPayload> CODEC = StreamCodec.composite(
			ByteBufCodecs.VAR_INT, GunshipOrbitPayload::entityId,
			ByteBufCodecs.VAR_INT, GunshipOrbitPayload::x,
			ByteBufCodecs.VAR_INT, GunshipOrbitPayload::z,
			GunshipOrbitPayload::new);

		@Override
		public Type<? extends CustomPacketPayload> type() {
			return TYPE;
		}
	}

	/** Client -> server: a crew action in the attack helicopter (change seat, switch weapon, flares). */
	public record HelicopterControlPayload(int action) implements CustomPacketPayload {
		public static final Type<HelicopterControlPayload> TYPE = new Type<>(MilitaryMod.id("helicopter_control"));
		public static final StreamCodec<RegistryFriendlyByteBuf, HelicopterControlPayload> CODEC = StreamCodec.composite(
			ByteBufCodecs.VAR_INT, HelicopterControlPayload::action, HelicopterControlPayload::new);

		@Override
		public Type<? extends CustomPacketPayload> type() {
			return TYPE;
		}
	}

	/**
	 * Client -> server: a trigger of the attack helicopter ({@link de.militarymod.entity.AttackHelicopterEntity#FIRE_GUN} or
	 * {@link de.militarymod.entity.AttackHelicopterEntity#FIRE_SECONDARY}). Carries the view and the point under the crosshair,
	 * like {@link GunshipFirePayload}.
	 */
	public record HelicopterFirePayload(int action, float yaw, float pitch, boolean hasTarget, Vec3 target) implements CustomPacketPayload {
		public static final Type<HelicopterFirePayload> TYPE = new Type<>(MilitaryMod.id("helicopter_fire"));
		public static final StreamCodec<RegistryFriendlyByteBuf, HelicopterFirePayload> CODEC = StreamCodec.composite(
			ByteBufCodecs.VAR_INT, HelicopterFirePayload::action,
			ByteBufCodecs.FLOAT, HelicopterFirePayload::yaw,
			ByteBufCodecs.FLOAT, HelicopterFirePayload::pitch,
			ByteBufCodecs.BOOL, HelicopterFirePayload::hasTarget,
			Vec3.STREAM_CODEC, HelicopterFirePayload::target,
			HelicopterFirePayload::new);

		@Override
		public Type<? extends CustomPacketPayload> type() {
			return TYPE;
		}
	}

	/** Client -> server: weapon controls of the fighter jet the player is flying. */
	public record JetControlPayload(int action) implements CustomPacketPayload {
		public static final Type<JetControlPayload> TYPE = new Type<>(MilitaryMod.id("jet_control"));
		public static final StreamCodec<RegistryFriendlyByteBuf, JetControlPayload> CODEC = StreamCodec.composite(
			ByteBufCodecs.VAR_INT, JetControlPayload::action, JetControlPayload::new);

		@Override
		public Type<? extends CustomPacketPayload> type() {
			return TYPE;
		}
	}

	/** Client -> server: G next to a ship goes into the room below its deck, G inside comes out again. */
	public record ShipInteriorPayload() implements CustomPacketPayload {
		public static final Type<ShipInteriorPayload> TYPE = new Type<>(MilitaryMod.id("ship_interior"));
		public static final StreamCodec<RegistryFriendlyByteBuf, ShipInteriorPayload> CODEC = StreamCodec.unit(new ShipInteriorPayload());

		@Override
		public Type<? extends CustomPacketPayload> type() {
			return TYPE;
		}
	}

	/** Client -> server: a crew member of the submarine fires, switches the missile or opens the fire control ({@link de.militarymod.entity.SubmarineEntity#ACTION_FIRE}). */
	public record SubmarineControlPayload(int action) implements CustomPacketPayload {
		public static final Type<SubmarineControlPayload> TYPE = new Type<>(MilitaryMod.id("submarine_control"));
		public static final StreamCodec<RegistryFriendlyByteBuf, SubmarineControlPayload> CODEC = StreamCodec.composite(
			ByteBufCodecs.VAR_INT, SubmarineControlPayload::action, SubmarineControlPayload::new);

		@Override
		public Type<? extends CustomPacketPayload> type() {
			return TYPE;
		}
	}

	/** Client -> server: the weapon of a ship seat fires ({@link de.militarymod.entity.ShipEntity#ACTION_PRIMARY}) or is switched. */
	public record ShipControlPayload(int action) implements CustomPacketPayload {
		public static final Type<ShipControlPayload> TYPE = new Type<>(MilitaryMod.id("ship_control"));
		public static final StreamCodec<RegistryFriendlyByteBuf, ShipControlPayload> CODEC = StreamCodec.composite(
			ByteBufCodecs.VAR_INT, ShipControlPayload::action, ShipControlPayload::new);

		@Override
		public Type<? extends CustomPacketPayload> type() {
			return TYPE;
		}
	}

	/** Client -> server: left click, right click or mode key of the player in a convoy vehicle ({@link de.militarymod.entity.ConvoyVehicleEntity#ACTION_PRIMARY} ...). */
	public record VehicleControlPayload(int action) implements CustomPacketPayload {
		public static final Type<VehicleControlPayload> TYPE = new Type<>(MilitaryMod.id("vehicle_control"));
		public static final StreamCodec<RegistryFriendlyByteBuf, VehicleControlPayload> CODEC = StreamCodec.composite(
			ByteBufCodecs.VAR_INT, VehicleControlPayload::action, VehicleControlPayload::new);

		@Override
		public Type<? extends CustomPacketPayload> type() {
			return TYPE;
		}
	}

	/** A radar contact together with its entity id, so the strike fighter can mark it as a target. */
	public record TrackContact(int id, RadarContact contact) {
		public static final StreamCodec<RegistryFriendlyByteBuf, TrackContact> STREAM_CODEC = StreamCodec.composite(
			ByteBufCodecs.VAR_INT, TrackContact::id,
			RadarContact.STREAM_CODEC, TrackContact::contact,
			TrackContact::new);
	}

	/** A radar emitter on the ground (SAM site, missile defense battery, radar station) picked up by the strike fighter. */
	public record RadarEmitter(int kind, BlockPos pos, int radius, boolean active) {
		public static final StreamCodec<RegistryFriendlyByteBuf, RadarEmitter> STREAM_CODEC = StreamCodec.composite(
			ByteBufCodecs.VAR_INT, RadarEmitter::kind,
			BlockPos.STREAM_CODEC, RadarEmitter::pos,
			ByteBufCodecs.VAR_INT, RadarEmitter::radius,
			ByteBufCodecs.BOOL, RadarEmitter::active,
			RadarEmitter::new);
	}

	/** Server -> client: radar picture of the strike fighter, twice a second; contacts relative to (cx, cz). */
	public record StrikeRadarPayload(int jetId, double cx, double cy, double cz, java.util.List<TrackContact> contacts, java.util.List<RadarEmitter> emitters)
		implements CustomPacketPayload {
		public static final Type<StrikeRadarPayload> TYPE = new Type<>(MilitaryMod.id("strike_radar"));
		public static final StreamCodec<RegistryFriendlyByteBuf, StrikeRadarPayload> CODEC = StreamCodec.composite(
			ByteBufCodecs.VAR_INT, StrikeRadarPayload::jetId,
			ByteBufCodecs.DOUBLE, StrikeRadarPayload::cx,
			ByteBufCodecs.DOUBLE, StrikeRadarPayload::cy,
			ByteBufCodecs.DOUBLE, StrikeRadarPayload::cz,
			TrackContact.STREAM_CODEC.apply(ByteBufCodecs.list(256)), StrikeRadarPayload::contacts,
			RadarEmitter.STREAM_CODEC.apply(ByteBufCodecs.list(128)), StrikeRadarPayload::emitters,
			StrikeRadarPayload::new);

		@Override
		public Type<? extends CustomPacketPayload> type() {
			return TYPE;
		}
	}

	/** Client -> server: fire a cruise missile at a marked target (entity id or -1, and its last known position; y may be NaN). */
	public record StrikeFirePayload(int entityId, Vec3 point) implements CustomPacketPayload {
		public static final Type<StrikeFirePayload> TYPE = new Type<>(MilitaryMod.id("strike_fire"));
		public static final StreamCodec<RegistryFriendlyByteBuf, StrikeFirePayload> CODEC = StreamCodec.composite(
			ByteBufCodecs.VAR_INT, StrikeFirePayload::entityId,
			Vec3.STREAM_CODEC, StrikeFirePayload::point,
			StrikeFirePayload::new);

		@Override
		public Type<? extends CustomPacketPayload> type() {
			return TYPE;
		}
	}

	/** Client -> server: the spy plane's pilot copies a marked target onto the target designator (entity id or -1, last known position; y may be NaN). */
	/** Server -> client: the player now looks through this drone (-1: back through his own eyes). */
	public record DroneLinkPayload(int entityId) implements CustomPacketPayload {
		public static final Type<DroneLinkPayload> TYPE = new Type<>(MilitaryMod.id("drone_link"));
		public static final StreamCodec<RegistryFriendlyByteBuf, DroneLinkPayload> CODEC = StreamCodec.composite(
			ByteBufCodecs.VAR_INT, DroneLinkPayload::entityId, DroneLinkPayload::new);

		@Override
		public Type<? extends CustomPacketPayload> type() {
			return TYPE;
		}
	}

	/**
	 * Client -> server: where the drone pilot looks, which keys he holds ({@code DroneEntity.KEY_*}) and, from a USB
	 * radio, how far the sticks are pushed ({@code -1..1}: forward, to the left, up).
	 */
	public record DroneInputPayload(int entityId, float yaw, float pitch, int keys, float fwd, float strafe, float up) implements CustomPacketPayload {
		public static final Type<DroneInputPayload> TYPE = new Type<>(MilitaryMod.id("drone_input"));
		public static final StreamCodec<RegistryFriendlyByteBuf, DroneInputPayload> CODEC = StreamCodec.composite(
			ByteBufCodecs.VAR_INT, DroneInputPayload::entityId,
			ByteBufCodecs.FLOAT, DroneInputPayload::yaw,
			ByteBufCodecs.FLOAT, DroneInputPayload::pitch,
			ByteBufCodecs.VAR_INT, DroneInputPayload::keys,
			ByteBufCodecs.FLOAT, DroneInputPayload::fwd,
			ByteBufCodecs.FLOAT, DroneInputPayload::strafe,
			ByteBufCodecs.FLOAT, DroneInputPayload::up,
			DroneInputPayload::new);

		@Override
		public Type<? extends CustomPacketPayload> type() {
			return TYPE;
		}
	}

	public record SpyDesignatePayload(int entityId, Vec3 point) implements CustomPacketPayload {
		public static final Type<SpyDesignatePayload> TYPE = new Type<>(MilitaryMod.id("spy_designate"));
		public static final StreamCodec<RegistryFriendlyByteBuf, SpyDesignatePayload> CODEC = StreamCodec.composite(
			ByteBufCodecs.VAR_INT, SpyDesignatePayload::entityId,
			Vec3.STREAM_CODEC, SpyDesignatePayload::point,
			SpyDesignatePayload::new);

		@Override
		public Type<? extends CustomPacketPayload> type() {
			return TYPE;
		}
	}

	/** Client -> server: the transfer key was pressed, copy the mark of the laser designator onto the target memory. */
	public record TransferTargetPayload() implements CustomPacketPayload {
		public static final TransferTargetPayload INSTANCE = new TransferTargetPayload();
		public static final Type<TransferTargetPayload> TYPE = new Type<>(MilitaryMod.id("transfer_target"));
		public static final StreamCodec<RegistryFriendlyByteBuf, TransferTargetPayload> CODEC = StreamCodec.unit(INSTANCE);

		@Override
		public Type<? extends CustomPacketPayload> type() {
			return TYPE;
		}
	}

	/**
	 * Client -> server: copy a point picked on a radar scope onto the target memory. The radar is the station at
	 * {@code pos} ({@code entityId} < 0) or the radar vehicle {@code entityId}; {@code ground} says the point lies
	 * under a flying contact, so the height of the ground there is taken instead of {@code y}.
	 */
	public record RadarStorePayload(BlockPos pos, int entityId, int x, int y, int z, boolean ground) implements CustomPacketPayload {
		public static final Type<RadarStorePayload> TYPE = new Type<>(MilitaryMod.id("radar_store"));
		public static final StreamCodec<RegistryFriendlyByteBuf, RadarStorePayload> CODEC = StreamCodec.composite(
			BlockPos.STREAM_CODEC, RadarStorePayload::pos,
			ByteBufCodecs.VAR_INT, RadarStorePayload::entityId,
			ByteBufCodecs.VAR_INT, RadarStorePayload::x,
			ByteBufCodecs.VAR_INT, RadarStorePayload::y,
			ByteBufCodecs.VAR_INT, RadarStorePayload::z,
			ByteBufCodecs.BOOL, RadarStorePayload::ground,
			RadarStorePayload::new);

		@Override
		public Type<? extends CustomPacketPayload> type() {
			return TYPE;
		}
	}

	/** Server -> client: a SAM site (or, with {@code air}, an enemy fighter) has locked on to the aircraft the player sits in (repeated while it holds the lock). */
	public record SamLockPayload(BlockPos site, boolean air) implements CustomPacketPayload {
		public static final Type<SamLockPayload> TYPE = new Type<>(MilitaryMod.id("sam_lock"));
		public static final StreamCodec<RegistryFriendlyByteBuf, SamLockPayload> CODEC = StreamCodec.composite(
			BlockPos.STREAM_CODEC, SamLockPayload::site,
			ByteBufCodecs.BOOL, SamLockPayload::air,
			SamLockPayload::new);

		/** A SAM site (or a ship, or an air-defence vehicle) has the lock. */
		public SamLockPayload(BlockPos site) {
			this(site, false);
		}

		@Override
		public Type<? extends CustomPacketPayload> type() {
			return TYPE;
		}
	}

	/** Server -> client: the hostile aircraft a Raptor's radar picks up (entity ids), for the contact markers on its display. */
	public record RaptorRadarPayload(int jetId, java.util.List<Integer> contacts) implements CustomPacketPayload {
		public static final Type<RaptorRadarPayload> TYPE = new Type<>(MilitaryMod.id("raptor_radar"));
		public static final StreamCodec<RegistryFriendlyByteBuf, RaptorRadarPayload> CODEC = StreamCodec.composite(
			ByteBufCodecs.VAR_INT, RaptorRadarPayload::jetId,
			ByteBufCodecs.VAR_INT.apply(ByteBufCodecs.list(64)), RaptorRadarPayload::contacts,
			RaptorRadarPayload::new);

		@Override
		public Type<? extends CustomPacketPayload> type() {
			return TYPE;
		}
	}

	/**
	 * Server -> client: landing guidance from a carrier to a pilot who is approaching it. {@code deck} is the middle of the
	 * flight deck, {@code state} one of {@code ShipEntity.LAND_*}, {@code relSpeed} the speed relative to the ship in blocks per
	 * tick and {@code above} the height over the deck.
	 */
	public record CarrierApproachPayload(int shipId, Vec3 deck, int state, float relSpeed, float above) implements CustomPacketPayload {
		public static final Type<CarrierApproachPayload> TYPE = new Type<>(MilitaryMod.id("carrier_approach"));
		public static final StreamCodec<RegistryFriendlyByteBuf, CarrierApproachPayload> CODEC = StreamCodec.composite(
			ByteBufCodecs.VAR_INT, CarrierApproachPayload::shipId,
			Vec3.STREAM_CODEC, CarrierApproachPayload::deck,
			ByteBufCodecs.VAR_INT, CarrierApproachPayload::state,
			ByteBufCodecs.FLOAT, CarrierApproachPayload::relSpeed,
			ByteBufCodecs.FLOAT, CarrierApproachPayload::above,
			CarrierApproachPayload::new);

		@Override
		public Type<? extends CustomPacketPayload> type() {
			return TYPE;
		}
	}

	private ModNetworking() {}

	/** Client -> server: the driver of the missile truck launches a loaded falcon drone. */
	public record TruckLaunchPayload() implements CustomPacketPayload {
		public static final TruckLaunchPayload INSTANCE = new TruckLaunchPayload();
		public static final Type<TruckLaunchPayload> TYPE = new Type<>(MilitaryMod.id("truck_launch"));
		public static final StreamCodec<RegistryFriendlyByteBuf, TruckLaunchPayload> CODEC = StreamCodec.unit(INSTANCE);

		@Override
		public Type<? extends CustomPacketPayload> type() {
			return TYPE;
		}
	}

	public static void init() {
		UnitPayloads.register();
		MapPayloads.register();
		PayloadTypeRegistry.serverboundPlay().register(ReloadPayload.TYPE, ReloadPayload.CODEC);
		PayloadTypeRegistry.serverboundPlay().register(NightVisionPayload.TYPE, NightVisionPayload.CODEC);
		ServerPlayNetworking.registerGlobalReceiver(NightVisionPayload.TYPE, (payload, context) ->
			de.militarymod.item.NightVision.toggle(context.player()));
		PayloadTypeRegistry.serverboundPlay().register(TankFirePayload.TYPE, TankFirePayload.CODEC);
		PayloadTypeRegistry.serverboundPlay().register(ConsoleActionPayload.TYPE, ConsoleActionPayload.CODEC);
		PayloadTypeRegistry.serverboundPlay().register(TruckConsolePayload.TYPE, TruckConsolePayload.CODEC);
		PayloadTypeRegistry.serverboundPlay().register(TruckLaunchPayload.TYPE, TruckLaunchPayload.CODEC);
		PayloadTypeRegistry.clientboundPlay().register(OpenConsolePayload.TYPE, OpenConsolePayload.CODEC);
		PayloadTypeRegistry.serverboundPlay().register(RadarRequestPayload.TYPE, RadarRequestPayload.CODEC);
		PayloadTypeRegistry.serverboundPlay().register(GunshipControlPayload.TYPE, GunshipControlPayload.CODEC);
		PayloadTypeRegistry.serverboundPlay().register(GunshipOrbitPayload.TYPE, GunshipOrbitPayload.CODEC);
		PayloadTypeRegistry.serverboundPlay().register(GunshipFirePayload.TYPE, GunshipFirePayload.CODEC);
		PayloadTypeRegistry.serverboundPlay().register(HelicopterControlPayload.TYPE, HelicopterControlPayload.CODEC);
		PayloadTypeRegistry.serverboundPlay().register(HelicopterFirePayload.TYPE, HelicopterFirePayload.CODEC);
		PayloadTypeRegistry.clientboundPlay().register(RadarDataPayload.TYPE, RadarDataPayload.CODEC);
		PayloadTypeRegistry.clientboundPlay().register(OpenSatellitePayload.TYPE, OpenSatellitePayload.CODEC);
		PayloadTypeRegistry.serverboundPlay().register(SatelliteActionPayload.TYPE, SatelliteActionPayload.CODEC);
		PayloadTypeRegistry.clientboundPlay().register(SatelliteProgressPayload.TYPE, SatelliteProgressPayload.CODEC);
		PayloadTypeRegistry.clientboundPlay().register(SatelliteImagePayload.TYPE, SatelliteImagePayload.CODEC);
		PayloadTypeRegistry.clientboundPlay().register(SatelliteStatusPayload.TYPE, SatelliteStatusPayload.CODEC);
		PayloadTypeRegistry.clientboundPlay().register(SpaceTracksPayload.TYPE, SpaceTracksPayload.CODEC);
		PayloadTypeRegistry.serverboundPlay().register(OrbitActionPayload.TYPE, OrbitActionPayload.CODEC);
		PayloadTypeRegistry.serverboundPlay().register(JetControlPayload.TYPE, JetControlPayload.CODEC);
		PayloadTypeRegistry.serverboundPlay().register(ShipControlPayload.TYPE, ShipControlPayload.CODEC);
		PayloadTypeRegistry.serverboundPlay().register(SubmarineControlPayload.TYPE, SubmarineControlPayload.CODEC);
		PayloadTypeRegistry.serverboundPlay().register(ShipInteriorPayload.TYPE, ShipInteriorPayload.CODEC);
		PayloadTypeRegistry.serverboundPlay().register(VehicleControlPayload.TYPE, VehicleControlPayload.CODEC);
		PayloadTypeRegistry.clientboundPlay().register(StrikeRadarPayload.TYPE, StrikeRadarPayload.CODEC);
		PayloadTypeRegistry.serverboundPlay().register(StrikeFirePayload.TYPE, StrikeFirePayload.CODEC);
		PayloadTypeRegistry.clientboundPlay().register(SamLockPayload.TYPE, SamLockPayload.CODEC);
		PayloadTypeRegistry.clientboundPlay().register(RaptorRadarPayload.TYPE, RaptorRadarPayload.CODEC);
		PayloadTypeRegistry.clientboundPlay().register(CarrierApproachPayload.TYPE, CarrierApproachPayload.CODEC);
		PayloadTypeRegistry.serverboundPlay().register(SpyDesignatePayload.TYPE, SpyDesignatePayload.CODEC);
		PayloadTypeRegistry.serverboundPlay().register(TransferTargetPayload.TYPE, TransferTargetPayload.CODEC);
		PayloadTypeRegistry.serverboundPlay().register(RadarStorePayload.TYPE, RadarStorePayload.CODEC);
		PayloadTypeRegistry.clientboundPlay().register(DroneLinkPayload.TYPE, DroneLinkPayload.CODEC);
		PayloadTypeRegistry.serverboundPlay().register(DroneInputPayload.TYPE, DroneInputPayload.CODEC);
		PayloadTypeRegistry.serverboundPlay().register(StealthActionPayload.TYPE, StealthActionPayload.CODEC);
		PayloadTypeRegistry.clientboundPlay().register(StealthTrackPayload.TYPE, StealthTrackPayload.CODEC);

		ServerPlayNetworking.registerGlobalReceiver(RadarRequestPayload.TYPE, (payload, context) -> {
			ServerPlayer player = context.player();
			if (payload.entityId() >= 0) {
				if (player.getVehicle() instanceof de.militarymod.entity.GunshipEntity ship && ship.getId() == payload.entityId()
					&& player.level() instanceof net.minecraft.server.level.ServerLevel level) {
					int seat = ship.seatOf(player);
					if (seat == de.militarymod.entity.GunshipEntity.SEAT_PILOT || seat == de.militarymod.entity.GunshipEntity.SEAT_COMMAND) {
						ship.sendRadar(level, player);
					}
				}
				if (player.getVehicle() instanceof de.militarymod.entity.CommandVehicleEntity command && command.getId() == payload.entityId()) {
					command.sendRadar(player);
				}
			} else if (player.blockPosition().closerThan(payload.pos(), 10.0)
				&& player.level().getBlockEntity(payload.pos()) instanceof de.militarymod.block.RadarStationBlockEntity radar) {
				radar.sendScreen(player);
			}
		});
		ServerPlayNetworking.registerGlobalReceiver(GunshipControlPayload.TYPE, (payload, context) -> {
			if (context.player().getVehicle() instanceof de.militarymod.entity.GunshipEntity ship) {
				ship.control(context.player(), payload.action());
			}
		});
		ServerPlayNetworking.registerGlobalReceiver(GunshipFirePayload.TYPE, (payload, context) -> {
			if (context.player().getVehicle() instanceof de.militarymod.entity.GunshipEntity ship
				&& Float.isFinite(payload.yaw()) && Float.isFinite(payload.pitch())) {
				ship.fire(context.player(), payload.yaw(), payload.pitch(), payload.hasTarget() ? payload.target() : null);
			}
		});
		ServerPlayNetworking.registerGlobalReceiver(HelicopterControlPayload.TYPE, (payload, context) -> {
			if (context.player().getVehicle() instanceof de.militarymod.entity.AttackHelicopterEntity heli) {
				heli.control(context.player(), payload.action());
			}
		});
		ServerPlayNetworking.registerGlobalReceiver(HelicopterFirePayload.TYPE, (payload, context) -> {
			if (context.player().getVehicle() instanceof de.militarymod.entity.AttackHelicopterEntity heli
				&& Float.isFinite(payload.yaw()) && Float.isFinite(payload.pitch())) {
				heli.fire(context.player(), payload.action(), payload.yaw(), payload.pitch(), payload.hasTarget() ? payload.target() : null);
			}
		});
		ServerPlayNetworking.registerGlobalReceiver(GunshipOrbitPayload.TYPE, (payload, context) -> {
			if (context.player().getVehicle() instanceof de.militarymod.entity.GunshipEntity ship && ship.getId() == payload.entityId()) {
				ship.setOrbit(context.player(), payload.x() + 0.5, payload.z() + 0.5);
			}
		});
		ServerPlayNetworking.registerGlobalReceiver(SatelliteActionPayload.TYPE, (payload, context) ->
			de.militarymod.block.SatelliteTerminalBlock.handleAction(context.player(), payload.pos(), payload.action(), payload.x(), payload.z(), payload.scale()));
		ServerPlayNetworking.registerGlobalReceiver(OrbitActionPayload.TYPE, (payload, context) ->
			de.militarymod.block.SatelliteTerminalBlock.handleOrbitAction(context.player(), payload.pos(), payload.action(), payload.satellite()));
		ServerPlayNetworking.registerGlobalReceiver(JetControlPayload.TYPE, (payload, context) -> {
			if (context.player().getVehicle() instanceof de.militarymod.entity.FighterJetEntity jet) {
				jet.control(context.player(), payload.action());
			}
		});

		ServerPlayNetworking.registerGlobalReceiver(ShipControlPayload.TYPE, (payload, context) -> {
			if (context.player().getVehicle() instanceof de.militarymod.entity.ShipEntity ship) {
				ship.control(context.player(), payload.action());
			}
		});

		ServerPlayNetworking.registerGlobalReceiver(SubmarineControlPayload.TYPE, (payload, context) -> {
			if (context.player().getVehicle() instanceof de.militarymod.entity.SubmarineEntity sub) {
				sub.control(context.player(), payload.action());
			} else if (context.player().getVehicle() instanceof de.militarymod.entity.AswBoatEntity boat) {
				boat.control(context.player(), payload.action());
			}
		});

		ServerPlayNetworking.registerGlobalReceiver(ShipInteriorPayload.TYPE, (payload, context) ->
			de.militarymod.ship.ShipInterior.toggle(context.player()));

		ServerPlayNetworking.registerGlobalReceiver(VehicleControlPayload.TYPE, (payload, context) -> {
			if (context.player().getVehicle() instanceof de.militarymod.entity.ConvoyVehicleEntity vehicle) {
				vehicle.control(context.player(), payload.action());
			}
		});

		ServerPlayNetworking.registerGlobalReceiver(StrikeFirePayload.TYPE, (payload, context) -> {
			if (context.player().getVehicle() instanceof de.militarymod.entity.StrikeJetEntity jet) {
				jet.queueStrike(context.player(), payload.entityId(), payload.point());
			}
		});

		ServerPlayNetworking.registerGlobalReceiver(DroneInputPayload.TYPE, (payload, context) -> {
			if (context.player().level().getEntity(payload.entityId()) instanceof de.militarymod.entity.DroneEntity drone) {
				drone.applyInput(context.player(), payload.yaw(), payload.pitch(), payload.keys(), payload.fwd(), payload.strafe(), payload.up());
			}
		});

		ServerPlayNetworking.registerGlobalReceiver(SpyDesignatePayload.TYPE, (payload, context) -> {
			// the radar planes (spy plane, strike fighter) copy a marked contact onto the target memory
			if (context.player().getVehicle() instanceof de.militarymod.entity.FighterJetEntity jet
				&& (jet instanceof de.militarymod.entity.SpyPlaneEntity || jet instanceof de.militarymod.entity.StrikeJetEntity)) {
				jet.designate(context.player(), payload.entityId(), payload.point());
			}
		});
		ServerPlayNetworking.registerGlobalReceiver(StealthActionPayload.TYPE, (payload, context) -> {
			ServerPlayer player = context.player();
			if (payload.action() == STEALTH_STEER) {
				if (player.level().getEntity(payload.arg()) instanceof de.militarymod.entity.GuidedNukeEntity bomb) {
					bomb.steer(player, payload.x(), payload.z());
				}
			} else if (player.getVehicle() instanceof de.militarymod.entity.StealthBomberEntity bomber) {
				if (payload.action() == STEALTH_SCAN) {
					bomber.scan(player, payload.x(), payload.z(), payload.arg());
				} else if (payload.action() == STEALTH_DROP) {
					bomber.release(player, payload.x(), payload.z());
				}
			}
		});
		ServerPlayNetworking.registerGlobalReceiver(TransferTargetPayload.TYPE, (payload, context) ->
			de.militarymod.item.TargetDesignatorItem.transferToMemory(context.player()));
		ServerPlayNetworking.registerGlobalReceiver(RadarStorePayload.TYPE, (payload, context) ->
			de.militarymod.block.RadarStationBlockEntity.storeTarget(context.player(), payload.pos(), payload.entityId(), payload.x(), payload.y(), payload.z(), payload.ground()));

		ServerPlayNetworking.registerGlobalReceiver(ConsoleActionPayload.TYPE, (payload, context) ->
			CommandCenterBlock.handleAction(context.player(), payload.pos(), payload.vehicleId(), payload.targetX(), payload.targetZ(), payload.action()));
		ServerPlayNetworking.registerGlobalReceiver(TruckConsolePayload.TYPE, (payload, context) -> {
			if (context.player().getVehicle() instanceof de.militarymod.entity.MissileTruckEntity truck) {
				truck.openConsole(context.player());
			}
		});

		ServerPlayNetworking.registerGlobalReceiver(TruckLaunchPayload.TYPE, (payload, context) -> {
			if (context.player().getVehicle() instanceof de.militarymod.entity.MissileTruckEntity truck) {
				truck.launchDrone(context.player());
			}
		});

		ServerPlayNetworking.registerGlobalReceiver(ReloadPayload.TYPE, (payload, context) -> {
			ServerPlayer player = context.player();
			ItemStack stack = player.getItemInHand(InteractionHand.MAIN_HAND);
			if (stack.getItem() instanceof Reloadable r) {
				r.reload(player.level(), player, stack);
			}
		});
		ServerPlayNetworking.registerGlobalReceiver(TankFirePayload.TYPE, (payload, context) -> {
			ServerPlayer player = context.player();
			if (player.getVehicle() instanceof TankEntity tank) {
				tank.tryFire(player);
			}
		});
	}
}
