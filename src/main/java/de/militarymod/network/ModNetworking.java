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

	/** Server -> client: open the missile console screen with its current status. */
	public record OpenConsolePayload(BlockPos pos, int mode, int vehicleId, int targetX, int targetZ, int pads, int cruise, int ballistic, int icbm)
		implements CustomPacketPayload {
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

	private ModNetworking() {}

	public static void init() {
		PayloadTypeRegistry.serverboundPlay().register(ReloadPayload.TYPE, ReloadPayload.CODEC);
		PayloadTypeRegistry.serverboundPlay().register(TankFirePayload.TYPE, TankFirePayload.CODEC);
		PayloadTypeRegistry.serverboundPlay().register(ConsoleActionPayload.TYPE, ConsoleActionPayload.CODEC);
		PayloadTypeRegistry.serverboundPlay().register(TruckConsolePayload.TYPE, TruckConsolePayload.CODEC);
		PayloadTypeRegistry.clientboundPlay().register(OpenConsolePayload.TYPE, OpenConsolePayload.CODEC);

		ServerPlayNetworking.registerGlobalReceiver(ConsoleActionPayload.TYPE, (payload, context) ->
			CommandCenterBlock.handleAction(context.player(), payload.pos(), payload.vehicleId(), payload.targetX(), payload.targetZ(), payload.action()));
		ServerPlayNetworking.registerGlobalReceiver(TruckConsolePayload.TYPE, (payload, context) -> {
			if (context.player().getVehicle() instanceof de.militarymod.entity.MissileTruckEntity truck) {
				truck.openConsole(context.player());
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
