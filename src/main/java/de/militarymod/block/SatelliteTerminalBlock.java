package de.militarymod.block;

import de.militarymod.missile.OrbitalStrikes;
import de.militarymod.missile.SatelliteNetwork;
import de.militarymod.missile.SatelliteScanner;
import de.militarymod.network.ModNetworking;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import de.militarymod.team.Team;
import de.militarymod.team.Teams;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.phys.BlockHitResult;

/**
 * Ground station for the satellites: request a reconnaissance image of any place in the world from a spy satellite,
 * and fire the orbital weapons of the combat satellites ({@link OrbitalStrikes}) at the target on your target memory.
 * A satellite launched by a team is only used by that team; satellites of nobody are for everyone.
 */
public class SatelliteTerminalBlock extends Block {
	public static final int MAX_DISTANCE = 30000;

	public SatelliteTerminalBlock(Properties properties) {
		super(properties);
	}

	@Override
	protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hit) {
		if (!level.isClientSide() && player instanceof ServerPlayer sp) {
			SatelliteNetwork net = SatelliteNetwork.get(sp.level().getServer());
			Team team = Teams.of(sp);
			int sats = net.usableRecon(team);
			if (sats + net.usableWeapons(team) <= 0) {
				sp.sendOverlayMessage(Component.translatable("message.militarymod.no_satellite").withStyle(ChatFormatting.RED));
				level.playSound(null, pos, SoundEvents.NOTE_BLOCK_BASS.value(), SoundSource.BLOCKS, 0.8F, 0.6F);
				return InteractionResult.SUCCESS;
			}
			level.playSound(null, pos, SoundEvents.BEACON_POWER_SELECT, SoundSource.BLOCKS, 0.6F, 1.6F);
			BlockPos center = de.militarymod.station.SpaceStation.surfaceCenter(sp);
			ServerPlayNetworking.send(sp, new ModNetworking.OpenSatellitePayload(pos, sats, center.getX(), center.getZ()));
			// a screen that is opened again shows the real state of the scan, not what it remembers from before
			SatelliteScanner.syncProgress(sp);
		}
		return InteractionResult.SUCCESS;
	}

	public static void handleAction(ServerPlayer player, BlockPos pos, int action, int x, int z, int scale) {
		if (!player.blockPosition().closerThan(pos, 10.0) || !player.level().getBlockState(pos).is(ModBlocks.SATELLITE_TERMINAL)) {
			reject(player, action, Component.translatable("message.militarymod.satellite_away"));
			return;
		}
		if (SatelliteNetwork.get(player.level().getServer()).usableRecon(Teams.of(player)) <= 0) {
			reject(player, action, Component.translatable("message.militarymod.no_recon_satellite"));
			return;
		}
		BlockPos center = de.militarymod.station.SpaceStation.surfaceCenter(player);
		if (Math.abs(x - center.getX()) > MAX_DISTANCE || Math.abs(z - center.getZ()) > MAX_DISTANCE) {
			reject(player, action, Component.translatable("message.militarymod.satellite_too_far", MAX_DISTANCE));
			return;
		}
		if (action == ModNetworking.SAT_SCAN) {
			if (SatelliteScanner.busy(player)) {
				feedback(player, Component.translatable("message.militarymod.satellite_busy"), false);
				SatelliteScanner.syncProgress(player);
				return;
			}
			SatelliteScanner.start(player, x, z, scale);
			player.level().playSound(null, pos, SoundEvents.BEACON_AMBIENT, SoundSource.BLOCKS, 1.0F, 1.8F);
		} else if (action == ModNetworking.SAT_DESIGNATE) {
			ServerLevel level = de.militarymod.station.SpaceStation.surface(player);
			int y = level.hasChunk(x >> 4, z >> 4) ? level.getHeight(Heightmap.Types.MOTION_BLOCKING, x, z) : level.getSeaLevel();
			BlockPos target = new BlockPos(x, y, z);
			if (!de.militarymod.item.TargetMemoryItem.store(player, target)) {
				feedback(player, Component.translatable("message.militarymod.satellite_no_designator"), false);
				return;
			}
			feedback(player, Component.translatable("message.militarymod.satellite_designated", x, z), true);
		}
	}

	/** A refused request: says why, and a refused scan also tells the screen to stop waiting for a picture. */
	private static void reject(ServerPlayer player, int action, Component message) {
		feedback(player, message, false);
		if (action == ModNetworking.SAT_SCAN) {
			SatelliteScanner.syncProgress(player);
		}
	}

	/** Opens the orbital weapons screen, or fires a combat satellite at the target stored on the player's target memory. */
	public static void handleOrbitAction(ServerPlayer player, BlockPos pos, int action, int satelliteId) {
		if (!player.blockPosition().closerThan(pos, 10.0) || !player.level().getBlockState(pos).is(ModBlocks.SATELLITE_TERMINAL)) {
			return;
		}
		if (action == ModNetworking.ORBIT_OPEN) {
			sendTracks(player, pos, true);
			return;
		}
		if (action == ModNetworking.ORBIT_BOARD) {
			Component error = de.militarymod.station.SpaceStation.board(player, satelliteId);
			if (error != null) {
				feedback(player, error, false);
				sendTracks(player, pos, false);
			}
			return;
		}
		OrbitalStrikes.Weapon weapon = action == ModNetworking.ORBIT_LASER ? OrbitalStrikes.Weapon.LASER
			: action == ModNetworking.ORBIT_ROD ? OrbitalStrikes.Weapon.ROD : null;
		if (weapon == null) {
			return;
		}
		Component error = OrbitalStrikes.fire(player, satelliteId, weapon);
		if (error != null) {
			feedback(player, error, false);
		} else {
			BlockPos target = de.militarymod.item.TargetMemoryItem.target(player);
			feedback(player, Component.translatable(weapon == OrbitalStrikes.Weapon.LASER ? "message.militarymod.orbital_fired_laser" : "message.militarymod.orbital_fired_rod",
				"SAT-" + satelliteId, target == null ? 0 : target.getX(), target == null ? 0 : target.getZ()), true);
		}
		sendTracks(player, pos, false);
	}

	private static void sendTracks(ServerPlayer player, BlockPos pos, boolean open) {
		MinecraftServer server = player.level().getServer();
		BlockPos target = de.militarymod.item.TargetMemoryItem.target(player);
		ServerPlayNetworking.send(player, new ModNetworking.SpaceTracksPayload(pos, open, target != null,
			target == null ? 0 : target.getX(), target == null ? 0 : target.getZ(),
			de.militarymod.station.SpaceStation.aboard(player), SatelliteNetwork.get(server).tracks(server, Teams.of(player))));
	}

	/** The screen covers the action bar, so results are also shown inside the satellite screen. */
	private static void feedback(ServerPlayer player, Component message, boolean ok) {
		player.sendOverlayMessage(message.copy().withStyle(ok ? ChatFormatting.GREEN : ChatFormatting.RED));
		ServerPlayNetworking.send(player, new ModNetworking.SatelliteStatusPayload(message, ok));
	}
}
