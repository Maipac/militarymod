package de.militarymod.missile;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import de.militarymod.MilitaryMod;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.datafix.DataFixTypes;
import net.minecraft.world.level.saveddata.SavedData;
import net.minecraft.world.level.saveddata.SavedDataType;
import net.minecraft.world.phys.Vec3;

/** Reconnaissance satellites in orbit (world-wide). Satellite terminals need at least one. */
public class SatelliteNetwork extends SavedData {
	public static final Codec<SatelliteNetwork> CODEC = RecordCodecBuilder.create(
		i -> i.group(Codec.INT.optionalFieldOf("satellites", 0).forGetter(n -> n.satellites)).apply(i, SatelliteNetwork::new));
	public static final SavedDataType<SatelliteNetwork> TYPE = new SavedDataType<>(
		MilitaryMod.id("satellites"), SatelliteNetwork::new, CODEC, DataFixTypes.SAVED_DATA_COMMAND_STORAGE);

	private int satellites;

	public SatelliteNetwork() {
		this(0);
	}

	public SatelliteNetwork(int satellites) {
		this.satellites = satellites;
	}

	public static SatelliteNetwork get(MinecraftServer server) {
		return server.getDataStorage().computeIfAbsent(TYPE);
	}

	public int satellites() {
		return satellites;
	}

	/** Called when a satellite rocket leaves the atmosphere. */
	public static void reachOrbit(ServerLevel level, Vec3 pos) {
		SatelliteNetwork net = get(level.getServer());
		net.satellites++;
		net.setDirty();
		for (ServerPlayer p : level.getServer().getPlayerList().getPlayers()) {
			p.sendSystemMessage(Component.translatable("message.militarymod.satellite_orbit", net.satellites).withStyle(ChatFormatting.AQUA));
			if (p.level() == level && p.distanceToSqr(pos.x, p.getY(), pos.z) < 512 * 512) {
				level.playSound(null, p.getX(), p.getY(), p.getZ(), SoundEvents.BEACON_ACTIVATE, SoundSource.BLOCKS, 0.8F, 1.6F);
			}
		}
	}
}
