package de.militarymod.repair;

import de.militarymod.ModGameRules;
import de.militarymod.block.ModBlocks;
import de.militarymod.structure.ModStructures;
import de.militarymod.world.MilitaryChunkGenerator;
import de.militarymod.world.Territory;
import de.militarymod.world.WorldLayout;
import it.unimi.dsi.fastutil.ints.Int2ObjectMap;
import it.unimi.dsi.fastutil.longs.Long2BooleanOpenHashMap;
import it.unimi.dsi.fastutil.longs.Long2LongOpenHashMap;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import net.fabricmc.fabric.api.command.v2.CommandRegistrationCallback;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.BlockTags;
import net.minecraft.util.ProblemReporter;
import net.minecraft.world.Container;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.BaseFireBlock;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.FallingBlock;
import net.minecraft.world.level.block.LiquidBlock;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.chunk.LevelChunk;
import net.minecraft.world.level.levelgen.structure.BoundingBox;
import net.minecraft.world.level.levelgen.structure.StructureStart;
import net.minecraft.world.level.material.FluidState;
import net.minecraft.world.level.storage.TagValueInput;
import net.minecraft.world.phys.AABB;
import org.jspecify.annotations.Nullable;

/**
 * Cities, bases and the other places of the mod repair themselves: what battle destroys there is remembered and, once it has
 * been quiet for a while, put back block by block, from the ground up.
 *
 * <p>Only damage counts (see {@link Damage}), so nothing a player changes by hand is undone, and a spot a player has built
 * on is left to them. Game rules {@code militarymod:repair_places} and {@code militarymod:repair_delay_seconds};
 * {@code /arsenal repair} rebuilds at once.
 */
public final class Repairs {
	/** More ruins than this are not remembered. */
	private static final int MOST = 400_000;
	/** Ticks between two steps of rebuilding, and how many blocks all chunks together may get in one. */
	private static final int STEP = 2;
	private static final int PER_STEP = 200;
	/** A chunk with more ruins gets more blocks per step: one more for every so many. */
	private static final int FASTER_EVERY = 600;
	/** Fighting within this many chunks keeps the builders away. */
	private static final int CALM_CHUNKS = 2;
	/** How far beyond its ground a place still counts (porches, palms, moored ships). */
	private static final int MARGIN = 8;
	private static final int PLACE = Block.UPDATE_CLIENTS | Block.UPDATE_KNOWN_SHAPE | Block.UPDATE_SUPPRESS_DROPS;

	/** Which block columns belong to a place, as far as asked before. */
	private static final Map<ResourceKey<Level>, Long2BooleanOpenHashMap> BUILT = new HashMap<>();
	/** Shooting that breaks nothing: game time of the latest, by chunk. */
	private static final Map<ResourceKey<Level>, Long2LongOpenHashMap> SHOTS = new HashMap<>();
	private static int turn;

	private Repairs() {}

	public static void init() {
		ServerTickEvents.END_SERVER_TICK.register(Repairs::tick);
		ServerLifecycleEvents.SERVER_STOPPED.register(server -> {
			BUILT.clear();
			SHOTS.clear();
		});
		CommandRegistrationCallback.EVENT.register((dispatcher, registryAccess, environment) ->
			dispatcher.register(Commands.literal("arsenal").then(Commands.literal("repair")
				.requires(Commands.hasPermission(Commands.LEVEL_GAMEMASTERS))
				.executes(ctx -> now(ctx.getSource())))));
	}

	private static boolean enabled(ServerLevel level) {
		return level.getGameRules().get(ModGameRules.REPAIR_PLACES);
	}

	// ------------------------------------------------------------------ remembering

	/** A block of a loaded chunk is about to change (called for every change on the server). */
	public static void changing(ServerLevel level, LevelChunk chunk, BlockPos pos, BlockState now) {
		boolean damage = Damage.active();
		boolean building = !damage && Damage.isBuilding();
		if (!damage && !building && !now.isAir() || !level.getServer().isSameThread()) {
			return;
		}
		RepairData data = RepairData.get(level);
		if (damage) {
			if (enabled(level)) {
				remember(level, chunk, data, pos, now);
			}
		} else if (building) {
			// shapes that only adjust to the new neighbour (fences, panes) keep their block
			if (!now.isAir() && chunk.getBlockState(pos).getBlock() != now.getBlock() && built(level, data, pos)) {
				data.own(pos);
				return;
			}
		}
		if (now.isAir()) {
			data.disown(pos.asLong());
		}
	}

	private static void remember(ServerLevel level, LevelChunk chunk, RepairData data, BlockPos pos, BlockState now) {
		BlockState old = chunk.getBlockState(pos);
		if (old == now) {
			return;
		}
		long time = level.getGameTime();
		boolean lights = now.getBlock() instanceof BaseFireBlock;
		RepairData.Broken known = data.broken(pos);
		if (known != null) {
			known.left = now;
			if (lights) {
				data.ignited(pos);
			}
			// what a fire eats does not count as fighting, or one that never goes out would keep the builders away for good
			if (!Damage.isFire() && old.getBlock() != now.getBlock()) {
				data.hit(pos, time);
			}
			return;
		}
		// open air only matters where a fire is lit: that one is put out again
		if (old.isAir() ? !lights
			: old.getBlock() instanceof LiquidBlock || old.getBlock() instanceof BaseFireBlock) {
			return;
		}
		if (data.size() >= MOST || data.owned.contains(pos.asLong()) || old.getDestroySpeed(level, pos) < 0 || !built(level, data, pos)) {
			return;
		}
		CompoundTag saved = null;
		if (old.hasBlockEntity()) {
			BlockEntity entity = chunk.getBlockEntity(pos);
			if (entity != null) {
				saved = entity.saveWithFullMetadata(level.registryAccess());
				// what was in a chest falls out when it breaks: rebuilding it full again would double everything
				if (entity instanceof Container) {
					saved.remove("Items");
					saved.remove("LootTable");
					saved.remove("LootTableSeed");
				}
			}
		}
		data.add(pos.immutable(), new RepairData.Broken(old, now, saved), time);
		if (lights) {
			data.ignited(pos);
		}
	}

	/** Whether what breaks here comes back, and so should not also drop as an item. */
	public static boolean willRebuild(ServerLevel level, BlockPos pos) {
		if (!enabled(level)) {
			return false;
		}
		RepairData data = RepairData.get(level);
		return data.size() < MOST && !data.owned.contains(pos.asLong()) && built(level, data, pos);
	}

	/** Weapons fire here: the builders wait, even if nothing breaks. */
	public static void fighting(ServerLevel level, double x, double z) {
		SHOTS.computeIfAbsent(level.dimension(), k -> new Long2LongOpenHashMap())
			.put(ChunkPos.pack((int) Math.floor(x) >> 4, (int) Math.floor(z) >> 4), level.getGameTime());
	}

	/** Adds a place built by command to those that are repaired. */
	public static void protect(ServerLevel level, BoundingBox box) {
		RepairData data = RepairData.get(level);
		data.boxes.add(box);
		data.setDirty();
		BUILT.remove(level.dimension());
	}

	/** Whether the block column belongs to a city, base or other place. */
	private static boolean built(ServerLevel level, RepairData data, BlockPos pos) {
		Long2BooleanOpenHashMap columns = BUILT.computeIfAbsent(level.dimension(), k -> new Long2BooleanOpenHashMap());
		long column = ChunkPos.pack(pos.getX(), pos.getZ());
		if (columns.containsKey(column)) {
			return columns.get(column);
		}
		if (columns.size() > 500_000) {
			columns.clear();
		}
		boolean built = lookUp(level, data, pos.getX(), pos.getZ());
		columns.put(column, built);
		return built;
	}

	private static boolean lookUp(ServerLevel level, RepairData data, int x, int z) {
		for (BoundingBox box : data.boxes) {
			if (covers(box, x, z)) {
				return true;
			}
		}
		if (level.dimension() != Level.OVERWORLD) {
			return false;
		}
		// the cities, bases, special places and highways of the Militärwelt
		if (level.getChunkSource().getGenerator() instanceof MilitaryChunkGenerator generator) {
			WorldLayout layout = generator.layout();
			if (layout != null && !layout.free(x, z, x, z, MARGIN)) {
				return true;
			}
		}
		// outposts, bases and carriers that are structures, in any world
		for (StructureStart start : level.structureManager().startsForStructure(x >> 4, z >> 4,
			structure -> structure.type() == ModStructures.ENEMY_OUTPOST || structure.type() == ModStructures.MILITARY_BASE
				|| structure.type() == ModStructures.AIRCRAFT_CARRIER)) {
			if (start.isValid() && covers(start.getBoundingBox(), x, z)) {
				return true;
			}
		}
		return false;
	}

	private static boolean covers(BoundingBox box, int x, int z) {
		return x >= box.minX() - MARGIN && x <= box.maxX() + MARGIN && z >= box.minZ() - MARGIN && z <= box.maxZ() + MARGIN;
	}

	// ------------------------------------------------------------------ rebuilding

	private static void tick(MinecraftServer server) {
		if (server.getTickCount() % STEP != 0) {
			return;
		}
		turn++;
		for (ServerLevel level : server.getAllLevels()) {
			RepairData data = RepairData.get(level);
			if (data.patches.isEmpty() || !enabled(level)) {
				continue;
			}
			long calmSince = level.getGameTime() - level.getGameRules().get(ModGameRules.REPAIR_DELAY) * 20L;
			long[] chunks = data.patches.keySet().toLongArray();
			int budget = PER_STEP;
			for (int i = 0; i < chunks.length && budget > 0; i++) {
				long chunk = chunks[(turn + i) % chunks.length];
				RepairData.Patch patch = data.patches.get(chunk);
				if (patch != null && loaded(level, chunk) && calm(level, data, chunk, calmSince)) {
					extinguish(level, data, chunk, patch);
					budget -= rebuild(level, data, chunk, patch, Math.min(budget, 1 + patch.blocks.size() / FASTER_EVERY));
				}
			}
		}
	}

	private static boolean loaded(ServerLevel level, long chunk) {
		return level.getChunkSource().getChunkNow(ChunkPos.getX(chunk), ChunkPos.getZ(chunk)) != null && level.areEntitiesLoaded(chunk);
	}

	private static boolean calm(ServerLevel level, RepairData data, long chunk, long since) {
		Long2LongOpenHashMap shots = SHOTS.get(level.dimension());
		for (int dx = -CALM_CHUNKS; dx <= CALM_CHUNKS; dx++) {
			for (int dz = -CALM_CHUNKS; dz <= CALM_CHUNKS; dz++) {
				long near = ChunkPos.pack(ChunkPos.getX(chunk) + dx, ChunkPos.getZ(chunk) + dz);
				RepairData.Patch patch = data.patches.get(near);
				if (patch != null && patch.lastHit > since || shots != null && shots.getOrDefault(near, Long.MIN_VALUE) > since) {
					return false;
				}
			}
		}
		return true;
	}

	/** The builders put out the fires first, so that what they put back does not burn again. */
	private static void extinguish(ServerLevel level, RepairData data, long chunk, RepairData.Patch patch) {
		if (!patch.burning) {
			return;
		}
		patch.burning = false;
		for (int local : patch.blocks.keySet().toIntArray()) {
			RepairData.Broken broken = patch.blocks.get(local);
			boolean open = broken.original.isAir();
			if (open || broken.left.getBlock() instanceof BaseFireBlock) {
				BlockPos pos = RepairData.position(chunk, local);
				if (level.getBlockState(pos).getBlock() instanceof BaseFireBlock) {
					level.setBlock(pos, Blocks.AIR.defaultBlockState(), PLACE);
				}
				if (open) {
					data.remove(chunk, local);
				}
			}
		}
	}

	private record Next(int local, RepairData.Broken broken) {}

	/** Puts up to {@code most} blocks of a chunk back, the lowest first; answers how many. */
	private static int rebuild(ServerLevel level, RepairData data, long chunk, RepairData.Patch patch, int most) {
		List<Next> next = new ArrayList<>();
		int looked = 0;
		for (Int2ObjectMap.Entry<RepairData.Broken> block : patch.blocks.int2ObjectEntrySet()) {
			if (next.size() >= most || looked++ >= most + 64) {
				break;
			}
			// wait while somebody stands there
			if (!occupied(level, RepairData.position(chunk, block.getIntKey()), block.getValue().original)) {
				next.add(new Next(block.getIntKey(), block.getValue()));
			}
		}
		int done = 0;
		for (Next block : next) {
			data.remove(chunk, block.local());
			if (place(level, RepairData.position(chunk, block.local()), block.broken())) {
				done++;
			}
		}
		return done;
	}

	private static boolean occupied(ServerLevel level, BlockPos pos, BlockState state) {
		// a mine put back next to somebody would go off at once
		double room = state.is(ModBlocks.LANDMINE) || state.is(ModBlocks.CLAYMORE) ? 4.0 : 0.0;
		return !level.getEntitiesOfClass(LivingEntity.class, new AABB(pos).inflate(room), e -> e.isAlive() && !e.isSpectator()).isEmpty();
	}

	private static boolean place(ServerLevel level, BlockPos pos, RepairData.Broken broken) {
		BlockState current = level.getBlockState(pos);
		if (current == broken.original || !clear(current, broken.left)) {
			return false;
		}
		BlockState state = Territory.rebuilt(level, pos, broken.original);
		if (state == null) {
			return false;
		}
		level.setBlock(pos, state, PLACE);
		drain(level, pos);
		BlockEntity entity = level.getBlockEntity(pos);
		if (entity != null) {
			if (broken.entity != null) {
				entity.loadWithComponents(TagValueInput.create(ProblemReporter.DISCARDING, level.registryAccess(), broken.entity));
			}
			Territory.handBack(level, entity);
			entity.setChanged();
			level.sendBlockUpdated(pos, state, state, Block.UPDATE_CLIENTS);
		}
		if (level.getRandom().nextInt(6) == 0) {
			SoundType sound = state.getSoundType();
			level.playSound(null, pos, sound.getPlaceSound(), SoundSource.BLOCKS, 0.6F, sound.getPitch() * 0.9F);
			level.sendParticles(ParticleTypes.POOF, pos.getX() + 0.5, pos.getY() + 0.5, pos.getZ() + 0.5, 2, 0.3, 0.3, 0.3, 0.01);
		}
		return true;
	}

	/** Water that ran in through the hole notices that it has been closed (blocks are put back without telling neighbours). */
	private static void drain(ServerLevel level, BlockPos pos) {
		for (Direction side : Direction.values()) {
			BlockPos next = pos.relative(side);
			FluidState fluid = level.getFluidState(next);
			if (!fluid.isEmpty()) {
				level.scheduleTick(next, fluid.getType(), fluid.getType().getTickDelay(level));
			}
		}
	}

	/** Whether there is nothing at the spot but what the damage (or nature since) has left, so that it can be built over. */
	private static boolean clear(BlockState current, BlockState left) {
		return current.isAir() || current.canBeReplaced() || current.getBlock() == left.getBlock()
			|| current.getBlock() instanceof FallingBlock || current.is(BlockTags.DIRT) && left.is(BlockTags.DIRT);
	}

	private static int now(CommandSourceStack source) {
		int done = 0;
		int waiting = 0;
		for (ServerLevel level : source.getServer().getAllLevels()) {
			RepairData data = RepairData.get(level);
			for (long chunk : data.patches.keySet().toLongArray()) {
				RepairData.Patch patch = data.patches.get(chunk);
				if (patch != null && loaded(level, chunk)) {
					extinguish(level, data, chunk, patch);
					done += rebuild(level, data, chunk, patch, patch.blocks.size());
				}
			}
			waiting += data.size();
		}
		int rebuilt = done;
		int left = waiting;
		source.sendSuccess(() -> Component.translatable("message.militarymod.repaired", rebuilt, left), true);
		return rebuilt;
	}
}
