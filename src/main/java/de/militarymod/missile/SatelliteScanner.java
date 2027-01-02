package de.militarymod.missile;

import de.militarymod.MilitaryMod;
import de.militarymod.block.DefenceTowers;
import de.militarymod.block.RadarStationBlockEntity;
import de.militarymod.network.ModNetworking;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.Iterator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Registry;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.level.TicketType;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.chunk.LevelChunk;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.material.MapColor;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

/**
 * Builds reconnaissance images for satellite terminals. Chunks are loaded (or generated) asynchronously,
 * a few per tick, so even a 256x256 block scan of unexplored land does not freeze the server.
 */
public final class SatelliteScanner {
	public static final int SIZE = 128;
	private static final int MAX_LOADING = 8;
	private static final int MAX_RENDER_PER_TICK = 6;
	/** A chunk that has not loaded after this many ticks is left black instead of holding the whole picture back. */
	private static final int CHUNK_TIMEOUT = 20 * 90;
	/** A chunk that reported "done" but is not visible yet gets this many ticks before it is given up. */
	private static final int CHUNK_SETTLE = 10;
	/** The whole picture is sent after this many ticks at the latest, with whatever has been scanned so far. */
	private static final int JOB_TIMEOUT = 20 * 300;
	/** The client is told how far the scan is at least this often, so it can tell "slow" from "lost". */
	private static final int HEARTBEAT = 10;
	private static final TicketType TICKET = Registry.register(BuiltInRegistries.TICKET_TYPE, MilitaryMod.id("satellite_scan"),
		new TicketType(200L, TicketType.FLAG_LOADING));
	private static final Map<UUID, Job> JOBS = new HashMap<>();

	private SatelliteScanner() {}

	public static void init() {}

	private static final class Job {
		final ServerLevel level;
		final int centerX;
		final int centerZ;
		final int scale;
		final int x0;
		final int z0;
		final int[] heights = new int[SIZE * SIZE];
		final byte[] colorIds = new byte[SIZE * SIZE];
		final byte[] depth = new byte[SIZE * SIZE];
		final ArrayDeque<ChunkPos> pending = new ArrayDeque<>();
		final Map<ChunkPos, Load> loading = new LinkedHashMap<>();
		/** Defence towers seen in the scanned chunks. */
		final List<BlockEntity> towers = new ArrayList<>();
		final int total;
		int done;
		int skipped;
		int age;
		int lastPercent = -1;
		int lastSent;

		Job(ServerLevel level, int centerX, int centerZ, int scale) {
			this.level = level;
			this.centerX = centerX;
			this.centerZ = centerZ;
			this.scale = scale;
			this.x0 = centerX - SIZE / 2 * scale;
			this.z0 = centerZ - SIZE / 2 * scale;
			int cx0 = x0 >> 4;
			int cz0 = z0 >> 4;
			int cx1 = (x0 + SIZE * scale - 1) >> 4;
			int cz1 = (z0 + SIZE * scale - 1) >> 4;
			for (int cz = cz0; cz <= cz1; cz++) {
				for (int cx = cx0; cx <= cx1; cx++) {
					pending.add(new ChunkPos(cx, cz));
				}
			}
			this.total = pending.size();
		}
	}

	/** One chunk on its way: the future, whether this job put a ticket on it, when it started and how often it was "done" but still invisible. */
	private static final class Load {
		final CompletableFuture<?> future;
		final boolean ticket;
		final int since;
		int settle;

		Load(CompletableFuture<?> future, boolean ticket, int since) {
			this.future = future;
			this.ticket = ticket;
			this.since = since;
		}
	}

	public static boolean busy(ServerPlayer player) {
		return JOBS.containsKey(player.getUUID());
	}

	/**
	 * Tells the client how far its scan is, or that there is none. A screen that was closed and reopened (or one that
	 * missed the end of a scan) would otherwise keep showing an old progress bar for ever.
	 */
	public static void syncProgress(ServerPlayer player) {
		Job job = JOBS.get(player.getUUID());
		ServerPlayNetworking.send(player, new ModNetworking.SatelliteProgressPayload(job == null ? -1 : job.done * 100 / Math.max(1, job.total)));
	}

	public static void start(ServerPlayer player, int x, int z, int scale) {
		JOBS.put(player.getUUID(), new Job(de.militarymod.station.SpaceStation.surface(player), x, z, Mth.clamp(scale, 1, 4)));
		ServerPlayNetworking.send(player, new ModNetworking.SatelliteProgressPayload(0));
	}

	public static void tick(MinecraftServer server) {
		if (JOBS.isEmpty()) {
			return;
		}
		Iterator<Map.Entry<UUID, Job>> it = JOBS.entrySet().iterator();
		while (it.hasNext()) {
			Map.Entry<UUID, Job> entry = it.next();
			ServerPlayer player = server.getPlayerList().getPlayer(entry.getKey());
			Job job = entry.getValue();
			if (player == null) {
				release(job);
				it.remove();
				continue;
			}
			if (de.militarymod.station.SpaceStation.surface(player) != job.level) {
				// the player left the dimension the picture is taken for: the client must not wait for it
				release(job);
				it.remove();
				abort(player, "message.militarymod.satellite_aborted");
				continue;
			}
			boolean drop = false;
			try {
				job.age++;
				boolean finished = step(job);
				if (!finished && job.age >= JOB_TIMEOUT) {
					// whatever could not be loaded in time stays black, but the picture still arrives
					MilitaryMod.LOGGER.warn("Satellite scan for {} timed out after {} of {} chunks", player.getGameProfile().name(), job.done, job.total);
					job.skipped += job.pending.size() + job.loading.size();
					finished = true;
				}
				if (finished) {
					drop = true;
					ServerPlayNetworking.send(player, finish(job, player));
					if (job.skipped > 0) {
						ServerPlayNetworking.send(player, new ModNetworking.SatelliteStatusPayload(
							Component.translatable("message.militarymod.satellite_partial").withStyle(ChatFormatting.YELLOW), false));
					}
				} else {
					int percent = job.done * 100 / Math.max(1, job.total);
					if (percent / 5 != job.lastPercent / 5 || job.age - job.lastSent >= HEARTBEAT) {
						job.lastPercent = percent;
						job.lastSent = job.age;
						ServerPlayNetworking.send(player, new ModNetworking.SatelliteProgressPayload(percent));
					}
				}
			} catch (RuntimeException e) {
				// a broken chunk must not take the server down, and the client must not wait for a picture that never comes
				MilitaryMod.LOGGER.error("Satellite scan for {} failed", player.getGameProfile().name(), e);
				drop = true;
				abort(player, "message.militarymod.satellite_aborted");
			}
			if (drop) {
				release(job);
				it.remove();
			}
		}
	}

	/** Ends the scan of a player without a picture: the client drops its progress bar and shows why. */
	private static void abort(ServerPlayer player, String key) {
		Component message = Component.translatable(key).withStyle(ChatFormatting.RED);
		player.sendOverlayMessage(message);
		ServerPlayNetworking.send(player, new ModNetworking.SatelliteProgressPayload(-1));
		ServerPlayNetworking.send(player, new ModNetworking.SatelliteStatusPayload(message, false));
	}

	private static void release(Job job) {
		for (Map.Entry<ChunkPos, Load> e : job.loading.entrySet()) {
			if (e.getValue().ticket) {
				job.level.getChunkSource().removeTicketWithRadius(TICKET, e.getKey(), 0);
			}
		}
		job.loading.clear();
	}

	/** Advances a job; true when every chunk has been rendered. */
	private static boolean step(Job job) {
		int rendered = 0;
		Iterator<Map.Entry<ChunkPos, Load>> it = job.loading.entrySet().iterator();
		while (it.hasNext() && rendered < MAX_RENDER_PER_TICK) {
			Map.Entry<ChunkPos, Load> e = it.next();
			Load load = e.getValue();
			ChunkPos pos = e.getKey();
			if (!load.future.isDone()) {
				if (job.age - load.since > CHUNK_TIMEOUT) {
					// this chunk never loads: give it up instead of waiting for it for ever
					giveUp(job, pos, load);
					it.remove();
				}
				continue;
			}
			LevelChunk chunk = job.level.getChunkSource().getChunkNow(pos.x(), pos.z());
			if (chunk == null && ++load.settle < CHUNK_SETTLE) {
				// loaded a moment ago, but the chunk map shows it only from the next tick on
				continue;
			}
			if (chunk != null) {
				render(job, chunk);
			} else {
				job.skipped++;
			}
			if (load.ticket) {
				job.level.getChunkSource().removeTicketWithRadius(TICKET, pos, 0);
			}
			it.remove();
			job.done++;
			rendered++;
		}
		// chunks that are already loaded can be rendered right away
		while (rendered < MAX_RENDER_PER_TICK && !job.pending.isEmpty()) {
			ChunkPos pos = job.pending.peek();
			LevelChunk chunk = job.level.getChunkSource().getChunkNow(pos.x(), pos.z());
			if (chunk == null) {
				break;
			}
			job.pending.poll();
			render(job, chunk);
			job.done++;
			rendered++;
		}
		while (job.loading.size() < MAX_LOADING && !job.pending.isEmpty()) {
			ChunkPos pos = job.pending.poll();
			if (job.level.getChunkSource().getChunkNow(pos.x(), pos.z()) != null) {
				job.loading.put(pos, new Load(CompletableFuture.completedFuture(null), false, job.age));
			} else {
				job.loading.put(pos, new Load(job.level.getChunkSource().addTicketAndLoadWithRadius(TICKET, pos, 0), true, job.age));
			}
		}
		return job.pending.isEmpty() && job.loading.isEmpty();
	}

	private static void giveUp(Job job, ChunkPos pos, Load load) {
		if (load.ticket) {
			job.level.getChunkSource().removeTicketWithRadius(TICKET, pos, 0);
		}
		job.done++;
		job.skipped++;
	}

	private static void render(Job job, LevelChunk chunk) {
		ChunkPos cp = chunk.getPos();
		int bx0 = cp.getMinBlockX();
		int bz0 = cp.getMinBlockZ();
		int pxMin = Math.max(0, Mth.positiveCeilDiv(bx0 - job.x0, job.scale));
		int pxMax = Math.min(SIZE - 1, Math.floorDiv(bx0 + 15 - job.x0, job.scale));
		int pzMin = Math.max(0, Mth.positiveCeilDiv(bz0 - job.z0, job.scale));
		int pzMax = Math.min(SIZE - 1, Math.floorDiv(bz0 + 15 - job.z0, job.scale));
		for (BlockPos at : chunk.getBlockEntitiesPos()) {
			if (DefenceTowers.is(chunk.getBlockState(at))) {
				BlockEntity tower = chunk.getBlockEntity(at);
				if (tower != null) {
					job.towers.add(tower);
				}
			}
		}
		int minY = job.level.getMinY();
		BlockPos.MutableBlockPos pos = new BlockPos.MutableBlockPos();
		for (int pz = pzMin; pz <= pzMax; pz++) {
			for (int px = pxMin; px <= pxMax; px++) {
				int bx = job.x0 + px * job.scale;
				int bz = job.z0 + pz * job.scale;
				int y = chunk.getHeight(Heightmap.Types.WORLD_SURFACE, bx, bz) + 1;
				BlockState state;
				MapColor color = MapColor.NONE;
				int waterDepth = 0;
				if (y <= minY) {
					color = MapColor.COLOR_BLACK;
				} else {
					do {
						pos.set(bx, --y, bz);
						state = chunk.getBlockState(pos);
						color = state.getMapColor(job.level, pos);
					} while (color == MapColor.NONE && y > minY);
					if (!state.getFluidState().isEmpty()) {
						int sy = y - 1;
						BlockState below;
						do {
							pos.set(bx, sy--, bz);
							below = chunk.getBlockState(pos);
							waterDepth++;
						} while (sy > minY && !below.getFluidState().isEmpty() && waterDepth < 40);
					}
				}
				int i = pz * SIZE + px;
				job.heights[i] = y;
				job.colorIds[i] = (byte) color.id;
				job.depth[i] = (byte) waterDepth;
			}
		}
	}

	private static ModNetworking.SatelliteImagePayload finish(Job job, ServerPlayer viewer) {
		byte[] out = new byte[SIZE * SIZE];
		for (int pz = 0; pz < SIZE; pz++) {
			for (int px = 0; px < SIZE; px++) {
				int i = pz * SIZE + px;
				MapColor color = MapColor.byId(job.colorIds[i] & 0x3F);
				MapColor.Brightness b;
				if (color == MapColor.WATER) {
					double diff = job.depth[i] * 0.1 + ((px + pz) & 1) * 0.2;
					b = diff < 0.5 ? MapColor.Brightness.HIGH : diff > 0.9 ? MapColor.Brightness.LOW : MapColor.Brightness.NORMAL;
				} else {
					int prev = pz > 0 ? job.heights[i - SIZE] : job.heights[i];
					double diff = (job.heights[i] - prev) * 4.0 / (job.scale + 4) + (((px + pz) & 1) - 0.5) * 0.4;
					b = diff > 0.6 ? MapColor.Brightness.HIGH : diff < -0.6 ? MapColor.Brightness.LOW : MapColor.Brightness.NORMAL;
				}
				out[i] = color.getPackedId(b);
			}
		}
		double half = SIZE / 2.0 * job.scale;
		AABB area = new AABB(job.centerX - half, job.level.getMinY(), job.centerZ - half, job.centerX + half, job.level.getMaxY() + 600, job.centerZ + half);
		List<ModNetworking.RadarContact> markers = new ArrayList<>();
		Vec3 centre = new Vec3(job.centerX, 0.0, job.centerZ);
		for (BlockEntity tower : job.towers) {
			BlockPos at = tower.getBlockPos();
			if (markers.size() < 200 && area.contains(at.getX() + 0.5, at.getY(), at.getZ() + 0.5)) {
				markers.add(DefenceTowers.contact(tower, centre, viewer));
			}
		}
		for (Entity e : job.level.getEntities((Entity) null, area, e -> e.isAlive() && RadarStationBlockEntity.radarType(e) >= 0 && !de.militarymod.entity.Stealth.invisible(e))) {
			if (markers.size() >= 500) {
				break;
			}
			String label = e instanceof Player p ? p.getGameProfile().name() : e.getType().getDescriptionId();
			markers.add(new ModNetworking.RadarContact(RadarStationBlockEntity.radarType(e), (float) (e.getX() - job.centerX), (float) (e.getZ() - job.centerZ),
				e instanceof de.militarymod.entity.ShipEntity ? (int) Math.round(e.getY() + de.militarymod.entity.ShipEntity.DRAFT) : (int) e.getY(), label, (float) e.getDeltaMovement().x, (float) e.getDeltaMovement().z, Float.NaN, Float.NaN));
		}
		return new ModNetworking.SatelliteImagePayload(job.centerX, job.centerZ, job.scale, out, markers);
	}
}
