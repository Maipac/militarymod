package de.militarymod.network;

import de.militarymod.MilitaryMod;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import net.fabricmc.fabric.api.networking.v1.PayloadTypeRegistry;
import net.minecraft.core.BlockPos;
import net.minecraft.core.UUIDUtil;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.ComponentSerialization;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;

/** What the map (key M) and the server say to each other. */
public final class MapPayloads {
	private MapPayloads() {}

	// ------------------------------------------------------------------ server -> client

	/** Owner of a place: a team (0..3), nobody, or the player without a team. */
	public static final int NOBODY = -1;
	public static final int YOU = 4;

	/** One sample of the ground picture. */
	public static final byte UNKNOWN = 0;
	public static final byte DEEP = 1;
	public static final byte WATER = 2;
	public static final byte BEACH = 3;
	/** The kinds of countryside follow from here, in the order of the world's own list. */
	public static final byte LAND = 4;

	/** A place: {@code kind} is the ordinal of the territory kind, x0..z1 its ground. */
	public record Place(String id, int kind, String name, int x, int z, int x0, int z0, int x1, int z1, int owner, boolean mine,
			boolean taken) {
		static final StreamCodec<RegistryFriendlyByteBuf, Place> CODEC = StreamCodec.of((buf, p) -> {
			buf.writeUtf(p.id);
			buf.writeVarInt(p.kind);
			buf.writeUtf(p.name);
			buf.writeInt(p.x);
			buf.writeInt(p.z);
			buf.writeInt(p.x0);
			buf.writeInt(p.z0);
			buf.writeInt(p.x1);
			buf.writeInt(p.z1);
			buf.writeVarInt(p.owner + 1);
			buf.writeBoolean(p.mine);
			buf.writeBoolean(p.taken);
		}, buf -> new Place(buf.readUtf(), buf.readVarInt(), buf.readUtf(), buf.readInt(), buf.readInt(), buf.readInt(), buf.readInt(),
			buf.readInt(), buf.readInt(), buf.readVarInt() - 1, buf.readBoolean(), buf.readBoolean()));
	}

	/** A stretch of highway. */
	public record Road(int x0, int z0, int x1, int z1) {
		static final StreamCodec<RegistryFriendlyByteBuf, Road> CODEC = StreamCodec.composite(
			ByteBufCodecs.INT, Road::x0,
			ByteBufCodecs.INT, Road::z0,
			ByteBufCodecs.INT, Road::x1,
			ByteBufCodecs.INT, Road::z1,
			Road::new);
	}

	/** One of the player's units. */
	public record Unit(UUID id, String name, Component order, int alive, Optional<BlockPos> at, Optional<BlockPos> home,
			Optional<BlockPos> target) {
		static final StreamCodec<RegistryFriendlyByteBuf, Unit> CODEC = StreamCodec.composite(
			UUIDUtil.STREAM_CODEC, Unit::id,
			ByteBufCodecs.STRING_UTF8, Unit::name,
			ComponentSerialization.STREAM_CODEC, Unit::order,
			ByteBufCodecs.VAR_INT, Unit::alive,
			BlockPos.STREAM_CODEC.apply(ByteBufCodecs::optional), Unit::at,
			BlockPos.STREAM_CODEC.apply(ByteBufCodecs::optional), Unit::home,
			BlockPos.STREAM_CODEC.apply(ByteBufCodecs::optional), Unit::target,
			Unit::new);
	}

	/**
	 * The ground: a square of {@code size} x {@code size} samples, {@code step} blocks apart, around (x, z), and the highways
	 * on it. Sent once when the map opens.
	 */
	public record Ground(int x, int z, int step, int size, byte[] samples, List<Road> roads) implements CustomPacketPayload {
		public static final Type<Ground> TYPE = new Type<>(MilitaryMod.id("map_ground"));
		public static final StreamCodec<RegistryFriendlyByteBuf, Ground> CODEC = StreamCodec.composite(
			ByteBufCodecs.INT, Ground::x,
			ByteBufCodecs.INT, Ground::z,
			ByteBufCodecs.VAR_INT, Ground::step,
			ByteBufCodecs.VAR_INT, Ground::size,
			ByteBufCodecs.byteArray(1 << 17), Ground::samples,
			Road.CODEC.apply(ByteBufCodecs.list(4096)), Ground::roads,
			Ground::new);

		@Override
		public Type<? extends CustomPacketPayload> type() {
			return TYPE;
		}
	}

	/** The places and units; {@code searching} while the outposts are still being looked for. */
	public record State(List<Place> places, List<Unit> units, boolean searching) implements CustomPacketPayload {
		public static final Type<State> TYPE = new Type<>(MilitaryMod.id("map_state"));
		public static final StreamCodec<RegistryFriendlyByteBuf, State> CODEC = StreamCodec.composite(
			Place.CODEC.apply(ByteBufCodecs.list(2048)), State::places,
			Unit.CODEC.apply(ByteBufCodecs.list(32)), State::units,
			ByteBufCodecs.BOOL, State::searching,
			State::new);

		@Override
		public Type<? extends CustomPacketPayload> type() {
			return TYPE;
		}
	}

	// ------------------------------------------------------------------ client -> server

	public enum Action {
		OPEN, REFRESH, SEND, STATION
	}

	/** {@code place} and {@code unit} are meant for sending a unit to a place. */
	public record Act(int action, String place, Optional<UUID> unit) implements CustomPacketPayload {
		public static final Type<Act> TYPE = new Type<>(MilitaryMod.id("map_act"));
		public static final StreamCodec<RegistryFriendlyByteBuf, Act> CODEC = StreamCodec.composite(
			ByteBufCodecs.VAR_INT, Act::action,
			ByteBufCodecs.stringUtf8(64), Act::place,
			UUIDUtil.STREAM_CODEC.apply(ByteBufCodecs::optional), Act::unit,
			Act::new);

		@Override
		public Type<? extends CustomPacketPayload> type() {
			return TYPE;
		}
	}

	static void register() {
		PayloadTypeRegistry.clientboundPlay().register(Ground.TYPE, Ground.CODEC);
		PayloadTypeRegistry.clientboundPlay().register(State.TYPE, State.CODEC);
		PayloadTypeRegistry.serverboundPlay().register(Act.TYPE, Act.CODEC);
	}
}
