package de.militarymod.missile;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import de.militarymod.MilitaryMod;
import de.militarymod.team.Team;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.ChatFormatting;
import net.minecraft.core.particles.ParticleTypes;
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
import org.jspecify.annotations.Nullable;

/**
 * Every satellite in orbit (world-wide): reconnaissance satellites feed the satellite terminals, combat satellites
 * fire from orbit ({@link OrbitalStrikes}), and an anti-satellite rocket can bring any of them down.
 */
public class SatelliteNetwork extends SavedData {
	/** Chance that an anti-satellite rocket destroys a reconnaissance satellite / a combat satellite (which shoots back). */
	public static final float ASAT_HIT_RECON = 0.9F;
	public static final float ASAT_HIT_WEAPON = 0.6F;

	public static final Codec<SatelliteNetwork> CODEC = RecordCodecBuilder.create(
		i -> i.group(
			// worlds from before the satellites had an identity only stored how many there were
			Codec.INT.optionalFieldOf("satellites", 0).forGetter(n -> 0),
			Satellite.CODEC.listOf().optionalFieldOf("list", List.of()).forGetter(n -> n.list),
			Codec.INT.optionalFieldOf("next", 1).forGetter(n -> n.next)).apply(i, SatelliteNetwork::new));
	public static final SavedDataType<SatelliteNetwork> TYPE = new SavedDataType<>(
		MilitaryMod.id("satellites"), SatelliteNetwork::new, CODEC, DataFixTypes.SAVED_DATA_COMMAND_STORAGE);

	private final List<Satellite> list = new ArrayList<>();
	private int next;

	public SatelliteNetwork() {
		this(0, List.of(), 1);
	}

	public SatelliteNetwork(int legacyRecon, List<Satellite> saved, int next) {
		this.list.addAll(saved);
		int max = 0;
		for (Satellite s : saved) {
			max = Math.max(max, s.id());
		}
		this.next = Math.max(next, max + 1);
		for (int i = 0; i < legacyRecon; i++) {
			this.list.add(new Satellite(this.next++, Satellite.Kind.RECON, Satellite.NO_TEAM, 0L, 0L));
		}
	}

	public static SatelliteNetwork get(MinecraftServer server) {
		return server.getDataStorage().computeIfAbsent(TYPE);
	}

	public List<Satellite> all() {
		return List.copyOf(list);
	}

	public @Nullable Satellite find(int id) {
		for (Satellite s : list) {
			if (s.id() == id) {
				return s;
			}
		}
		return null;
	}

	/** Reconnaissance satellites a viewer on this team may use. */
	public int usableRecon(@Nullable Team viewer) {
		return count(Satellite.Kind.RECON, viewer);
	}

	public int usableWeapons(@Nullable Team viewer) {
		return count(Satellite.Kind.WEAPON, viewer);
	}

	private int count(Satellite.Kind kind, @Nullable Team viewer) {
		int n = 0;
		for (Satellite s : list) {
			if (s.kind() == kind && s.usableBy(viewer)) {
				n++;
			}
		}
		return n;
	}

	/** Every satellite as the screens of a viewer on {@code viewer}'s team show it. */
	public List<de.militarymod.network.ModNetworking.SpaceTrack> tracks(@Nullable Team viewer, long now) {
		List<de.militarymod.network.ModNetworking.SpaceTrack> out = new ArrayList<>();
		for (Satellite s : list) {
			out.add(new de.militarymod.network.ModNetworking.SpaceTrack(s.id(), s.kind().ordinal(), s.team(),
				(int) Math.max(0, Math.min(Integer.MAX_VALUE, s.readyAt() - now)), s.usableBy(viewer)));
		}
		return out;
	}

	public Satellite add(Satellite.Kind kind, int team, long now) {
		Satellite s = new Satellite(next++, kind, team, now, now);
		list.add(s);
		setDirty();
		return s;
	}

	public boolean remove(int id) {
		boolean removed = list.removeIf(s -> s.id() == id);
		if (removed) {
			setDirty();
		}
		return removed;
	}

	/** A combat satellite is not ready again before {@code readyAt}. */
	public void setReadyAt(int id, long readyAt) {
		for (int i = 0; i < list.size(); i++) {
			Satellite s = list.get(i);
			if (s.id() == id) {
				list.set(i, new Satellite(s.id(), s.kind(), s.team(), s.launched(), readyAt));
				setDirty();
				return;
			}
		}
	}

	/** All satellites, forgotten (admin command). */
	public int clear() {
		int n = list.size();
		list.clear();
		setDirty();
		return n;
	}

	// ------------------------------------------------------------------ launches and kills

	/** Called when a satellite rocket leaves the atmosphere. */
	public static void reachOrbit(ServerLevel level, Vec3 pos, Satellite.Kind kind, int team) {
		SatelliteNetwork net = get(level.getServer());
		Satellite sat = net.add(kind, team, level.getServer().overworld().getGameTime());
		for (ServerPlayer p : level.getServer().getPlayerList().getPlayers()) {
			p.sendSystemMessage(Component.translatable("message.militarymod.satellite_orbit", sat.describe(), net.all().size()).withStyle(ChatFormatting.AQUA));
			if (p.level() == level && p.distanceToSqr(pos.x, p.getY(), pos.z) < 512 * 512) {
				level.playSound(null, p.getX(), p.getY(), p.getZ(), SoundEvents.BEACON_ACTIVATE, SoundSource.BLOCKS, 0.8F, 1.6F);
			}
		}
	}

	/**
	 * An anti-satellite rocket has left the atmosphere: it hits (or misses) satellite {@code id}. The satellite is
	 * brought down with a high chance, combat satellites defend themselves and are harder to hit.
	 */
	public static void asatStrike(ServerLevel level, Vec3 pos, int id, int shooterTeam) {
		MinecraftServer server = level.getServer();
		SatelliteNetwork net = get(server);
		Satellite sat = net.find(id);
		burst(level, pos);
		if (sat == null) {
			broadcast(server, Component.translatable("message.militarymod.asat_gone", "SAT-" + id).withStyle(ChatFormatting.GRAY));
			return;
		}
		float chance = sat.kind() == Satellite.Kind.WEAPON ? ASAT_HIT_WEAPON : ASAT_HIT_RECON;
		if (level.getRandom().nextFloat() < chance) {
			net.remove(id);
			broadcast(server, Component.translatable("message.militarymod.asat_hit", sat.describe(), Satellite.shooterName(shooterTeam)).withStyle(ChatFormatting.RED, ChatFormatting.BOLD));
			for (ServerPlayer p : server.getPlayerList().getPlayers()) {
				p.level().playSound(null, p.getX(), p.getY(), p.getZ(), SoundEvents.FIREWORK_ROCKET_TWINKLE_FAR, SoundSource.HOSTILE, 1.0F, 0.6F);
			}
		} else {
			broadcast(server, Component.translatable("message.militarymod.asat_missed", sat.describe(), Satellite.shooterName(shooterTeam)).withStyle(ChatFormatting.YELLOW));
		}
	}

	/** Flash and bang high in the sky where the rocket leaves the atmosphere. */
	private static void burst(ServerLevel level, Vec3 pos) {
		level.sendParticles(ParticleTypes.EXPLOSION_EMITTER, true, true, pos.x, pos.y, pos.z, 2, 3.0, 3.0, 3.0, 0);
		level.sendParticles(ParticleTypes.FIREWORK, true, true, pos.x, pos.y, pos.z, 120, 8.0, 8.0, 8.0, 0.35);
		level.sendParticles(ParticleTypes.END_ROD, true, true, pos.x, pos.y, pos.z, 60, 6.0, 6.0, 6.0, 0.25);
		level.playSound(null, pos.x, pos.y, pos.z, SoundEvents.FIREWORK_ROCKET_LARGE_BLAST_FAR, SoundSource.HOSTILE, 64.0F, 0.5F);
	}

	public static void broadcast(MinecraftServer server, Component message) {
		for (ServerPlayer p : server.getPlayerList().getPlayers()) {
			p.sendSystemMessage(message);
		}
	}
}
