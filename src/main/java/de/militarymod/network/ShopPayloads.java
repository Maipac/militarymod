package de.militarymod.network;

import de.militarymod.MilitaryMod;
import net.fabricmc.fabric.api.networking.v1.PayloadTypeRegistry;
import net.minecraft.core.BlockPos;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;

/** What the supply terminal and the server say to each other. */
public final class ShopPayloads {
	public static final int REFRESH = 0;
	public static final int BUY = 1;

	private ShopPayloads() {}

	/** Server -> client: the war chest, for the terminal at {@code pos}; {@code open} opens the screen. */
	public record State(BlockPos pos, boolean open, long balance, long perDay, int places, int seconds, boolean free)
		implements CustomPacketPayload {
		public static final Type<State> TYPE = new Type<>(MilitaryMod.id("shop_state"));
		public static final StreamCodec<RegistryFriendlyByteBuf, State> CODEC = StreamCodec.composite(
			BlockPos.STREAM_CODEC, State::pos,
			ByteBufCodecs.BOOL, State::open,
			ByteBufCodecs.VAR_LONG, State::balance,
			ByteBufCodecs.VAR_LONG, State::perDay,
			ByteBufCodecs.VAR_INT, State::places,
			ByteBufCodecs.VAR_INT, State::seconds,
			ByteBufCodecs.BOOL, State::free,
			State::new);

		@Override
		public Type<? extends CustomPacketPayload> type() {
			return TYPE;
		}
	}

	/** Client -> server: buy {@code times} packs of the offer number {@code offer}, or just ask for the state again. */
	public record Act(BlockPos pos, int action, int offer, int times) implements CustomPacketPayload {
		public static final Type<Act> TYPE = new Type<>(MilitaryMod.id("shop_act"));
		public static final StreamCodec<RegistryFriendlyByteBuf, Act> CODEC = StreamCodec.composite(
			BlockPos.STREAM_CODEC, Act::pos,
			ByteBufCodecs.VAR_INT, Act::action,
			ByteBufCodecs.VAR_INT, Act::offer,
			ByteBufCodecs.VAR_INT, Act::times,
			Act::new);

		@Override
		public Type<? extends CustomPacketPayload> type() {
			return TYPE;
		}
	}

	public static void register() {
		PayloadTypeRegistry.clientboundPlay().register(State.TYPE, State.CODEC);
		PayloadTypeRegistry.serverboundPlay().register(Act.TYPE, Act.CODEC);
	}
}
