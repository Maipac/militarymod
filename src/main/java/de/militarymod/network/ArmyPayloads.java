package de.militarymod.network;

import de.militarymod.MilitaryMod;
import net.fabricmc.fabric.api.networking.v1.PayloadTypeRegistry;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.ComponentSerialization;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;

/** What the server tells a general about their army and the next place to take. */
public final class ArmyPayloads {
	private ArmyPayloads() {}

	/**
	 * Server -> client, whenever something changes. {@code capacity} is 0 if there is no limit; {@code toNext} is the number
	 * of places still to take for the rank {@code next} (0: the highest rank is reached). {@code difficulty} of the suggested
	 * place runs from 0 (unguarded) to 4; -1 if there is no suggestion.
	 */
	public record State(Component rank, Component next, int toNext, int places, int troops, int capacity, Component target,
		int x, int z, int difficulty) implements CustomPacketPayload {
		public static final Type<State> TYPE = new Type<>(MilitaryMod.id("army_state"));
		public static final StreamCodec<RegistryFriendlyByteBuf, State> CODEC = StreamCodec.of(State::write, State::read);

		private static void write(RegistryFriendlyByteBuf buf, State s) {
			ComponentSerialization.TRUSTED_STREAM_CODEC.encode(buf, s.rank);
			ComponentSerialization.TRUSTED_STREAM_CODEC.encode(buf, s.next);
			buf.writeVarInt(s.toNext);
			buf.writeVarInt(s.places);
			buf.writeVarInt(s.troops);
			buf.writeVarInt(s.capacity);
			ComponentSerialization.TRUSTED_STREAM_CODEC.encode(buf, s.target);
			buf.writeInt(s.x);
			buf.writeInt(s.z);
			buf.writeByte(s.difficulty);
		}

		private static State read(RegistryFriendlyByteBuf buf) {
			return new State(ComponentSerialization.TRUSTED_STREAM_CODEC.decode(buf), ComponentSerialization.TRUSTED_STREAM_CODEC.decode(buf),
				buf.readVarInt(), buf.readVarInt(), buf.readVarInt(), buf.readVarInt(),
				ComponentSerialization.TRUSTED_STREAM_CODEC.decode(buf), buf.readInt(), buf.readInt(), buf.readByte());
		}

		@Override
		public Type<? extends CustomPacketPayload> type() {
			return TYPE;
		}
	}

	public static void register() {
		PayloadTypeRegistry.clientboundPlay().register(State.TYPE, State.CODEC);
	}
}
