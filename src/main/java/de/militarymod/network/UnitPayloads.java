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

/** What the menu of the units (key J) and the server say to each other. */
public final class UnitPayloads {
	private UnitPayloads() {}

	// ------------------------------------------------------------------ server -> client

	/** How a member is doing. */
	public static final int HERE = 0;
	/** Too far away to be seen: its surroundings are not loaded. */
	public static final int AWAY = 1;
	public static final int FALLEN = 2;

	/** One member: {@code vehicle} is the translation key of the vehicle of its post ("" on foot). */
	public record Member(UUID id, String role, String vehicle, boolean driver, boolean seated, int status, int health) {
		static final StreamCodec<RegistryFriendlyByteBuf, Member> CODEC = StreamCodec.composite(
			UUIDUtil.STREAM_CODEC, Member::id,
			ByteBufCodecs.STRING_UTF8, Member::role,
			ByteBufCodecs.STRING_UTF8, Member::vehicle,
			ByteBufCodecs.BOOL, Member::driver,
			ByteBufCodecs.BOOL, Member::seated,
			ByteBufCodecs.VAR_INT, Member::status,
			ByteBufCodecs.VAR_INT, Member::health,
			Member::new);
	}

	public record Unit(UUID id, String name, Component order, List<Member> members, Optional<BlockPos> home, boolean atHome) {
		static final StreamCodec<RegistryFriendlyByteBuf, Unit> CODEC = StreamCodec.composite(
			UUIDUtil.STREAM_CODEC, Unit::id,
			ByteBufCodecs.STRING_UTF8, Unit::name,
			ComponentSerialization.STREAM_CODEC, Unit::order,
			Member.CODEC.apply(ByteBufCodecs.list(128)), Unit::members,
			BlockPos.STREAM_CODEC.apply(ByteBufCodecs::optional), Unit::home,
			ByteBufCodecs.BOOL, Unit::atHome,
			Unit::new);
	}

	/** A soldier of the player's nearby who could join; {@code unit} is the name of the unit they are in now ("" none). */
	public record Recruit(UUID id, String role, int distance, String unit) {
		static final StreamCodec<RegistryFriendlyByteBuf, Recruit> CODEC = StreamCodec.composite(
			UUIDUtil.STREAM_CODEC, Recruit::id,
			ByteBufCodecs.STRING_UTF8, Recruit::role,
			ByteBufCodecs.VAR_INT, Recruit::distance,
			ByteBufCodecs.STRING_UTF8, Recruit::unit,
			Recruit::new);
	}

	/** A vehicle or aircraft a post can be given in, or that can be escorted ({@code own}: the chosen unit has a post in it). */
	public record Vehicle(UUID id, Component name, int distance, int taken, int seats, boolean aircraft, boolean own) {
		static final StreamCodec<RegistryFriendlyByteBuf, Vehicle> CODEC = StreamCodec.composite(
			UUIDUtil.STREAM_CODEC, Vehicle::id,
			ComponentSerialization.STREAM_CODEC, Vehicle::name,
			ByteBufCodecs.VAR_INT, Vehicle::distance,
			ByteBufCodecs.VAR_INT, Vehicle::taken,
			ByteBufCodecs.VAR_INT, Vehicle::seats,
			ByteBufCodecs.BOOL, Vehicle::aircraft,
			ByteBufCodecs.BOOL, Vehicle::own,
			Vehicle::new);
	}

	/** A city that can be taken ({@code enemy}) or defended; {@code heading} is the eighth of the compass. */
	public record City(String name, int x, int z, int distance, int heading, boolean enemy) {
		static final StreamCodec<RegistryFriendlyByteBuf, City> CODEC = StreamCodec.composite(
			ByteBufCodecs.STRING_UTF8, City::name,
			ByteBufCodecs.VAR_INT, City::x,
			ByteBufCodecs.VAR_INT, City::z,
			ByteBufCodecs.VAR_INT, City::distance,
			ByteBufCodecs.VAR_INT, City::heading,
			ByteBufCodecs.BOOL, City::enemy,
			City::new);
	}

	/**
	 * The player's units and what is around. {@code open} opens the menu, otherwise only an open one is updated.
	 * {@code aim} is what the player looked at when the menu was opened.
	 */
	public record State(boolean open, Optional<UUID> selected, List<Unit> units, List<Recruit> recruits, List<Vehicle> vehicles,
			List<City> cities, Optional<BlockPos> aim) implements CustomPacketPayload {
		public static final Type<State> TYPE = new Type<>(MilitaryMod.id("units_state"));
		public static final StreamCodec<RegistryFriendlyByteBuf, State> CODEC = StreamCodec.composite(
			ByteBufCodecs.BOOL, State::open,
			UUIDUtil.STREAM_CODEC.apply(ByteBufCodecs::optional), State::selected,
			Unit.CODEC.apply(ByteBufCodecs.list(32)), State::units,
			Recruit.CODEC.apply(ByteBufCodecs.list(64)), State::recruits,
			Vehicle.CODEC.apply(ByteBufCodecs.list(64)), State::vehicles,
			City.CODEC.apply(ByteBufCodecs.list(32)), State::cities,
			BlockPos.STREAM_CODEC.apply(ByteBufCodecs::optional), State::aim,
			State::new);

		@Override
		public Type<? extends CustomPacketPayload> type() {
			return TYPE;
		}
	}

	// ------------------------------------------------------------------ client -> server

	public enum Action {
		OPEN, REFRESH, CREATE, RENAME, DISBAND, SELECT, ADD, ADD_ALL, REMOVE, POST, MOUNT, DISMOUNT, FOLLOW, HOLD, GUARD, ASSAULT, DEFEND,
		CITY, ESCORT, SET_HOME, GO_HOME, REINFORCE, SHOW
	}

	/**
	 * One click in the menu. {@code unit} is the unit meant, {@code subject} a soldier, {@code vehicle} a vehicle, x and z
	 * a city, {@code text} a new name.
	 */
	public record Act(int action, Optional<UUID> unit, Optional<UUID> subject, Optional<UUID> vehicle, int x, int z, String text)
			implements CustomPacketPayload {
		public static final Type<Act> TYPE = new Type<>(MilitaryMod.id("units_act"));
		public static final StreamCodec<RegistryFriendlyByteBuf, Act> CODEC = StreamCodec.composite(
			ByteBufCodecs.VAR_INT, Act::action,
			UUIDUtil.STREAM_CODEC.apply(ByteBufCodecs::optional), Act::unit,
			UUIDUtil.STREAM_CODEC.apply(ByteBufCodecs::optional), Act::subject,
			UUIDUtil.STREAM_CODEC.apply(ByteBufCodecs::optional), Act::vehicle,
			ByteBufCodecs.VAR_INT, Act::x,
			ByteBufCodecs.VAR_INT, Act::z,
			ByteBufCodecs.stringUtf8(64), Act::text,
			Act::new);

		@Override
		public Type<? extends CustomPacketPayload> type() {
			return TYPE;
		}
	}

	static void register() {
		PayloadTypeRegistry.clientboundPlay().register(State.TYPE, State.CODEC);
		PayloadTypeRegistry.serverboundPlay().register(Act.TYPE, Act.CODEC);
	}
}
