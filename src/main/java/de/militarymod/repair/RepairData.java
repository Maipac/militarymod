package de.militarymod.repair;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import de.militarymod.MilitaryMod;
import it.unimi.dsi.fastutil.ints.Int2ObjectAVLTreeMap;
import it.unimi.dsi.fastutil.ints.Int2ObjectMap;
import it.unimi.dsi.fastutil.longs.Long2ObjectLinkedOpenHashMap;
import it.unimi.dsi.fastutil.longs.Long2ObjectMap;
import it.unimi.dsi.fastutil.longs.LongOpenHashSet;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.stream.IntStream;
import java.util.stream.LongStream;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.datafix.DataFixTypes;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.block.BaseFireBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.structure.BoundingBox;
import net.minecraft.world.level.saveddata.SavedData;
import net.minecraft.world.level.saveddata.SavedDataType;
import org.jspecify.annotations.Nullable;

/**
 * What of the places of one level lies in ruins and waits to be rebuilt, the spots players have built on themselves, and
 * the places that were built by command. Saved with the world.
 */
public class RepairData extends SavedData {
	/** One destroyed block: what stood there, and what the damage has left in its place. */
	static final class Broken {
		final BlockState original;
		BlockState left;
		/** The block entity of the original (a tower's team, a sign's text), without the contents of containers. */
		final @Nullable CompoundTag entity;

		Broken(BlockState original, BlockState left, @Nullable CompoundTag entity) {
			this.original = original;
			this.left = left;
			this.entity = entity;
		}
	}

	/** The ruins of one chunk, lowest first, so that walls grow up from the ground. */
	static final class Patch {
		final Int2ObjectAVLTreeMap<Broken> blocks = new Int2ObjectAVLTreeMap<>();
		/** The game time of the latest damage here. */
		long lastHit;
		/** Whether fires lit by the fighting burn among the ruins. */
		boolean burning;
	}

	final Long2ObjectLinkedOpenHashMap<Patch> patches = new Long2ObjectLinkedOpenHashMap<>();
	/** Positions where a player has put a block: nothing is ever rebuilt over them. */
	final LongOpenHashSet owned = new LongOpenHashSet();
	/** Places built by command, which neither the map nor a structure knows. */
	final List<BoundingBox> boxes = new ArrayList<>();
	private int size;

	public RepairData() {}

	static RepairData get(ServerLevel level) {
		return level.getDataStorage().computeIfAbsent(TYPE);
	}

	/** How many blocks wait to be rebuilt. */
	int size() {
		return size;
	}

	/** The position of a block within its chunk, ordered by height. */
	private static int local(BlockPos pos) {
		return pos.getY() + 2048 << 8 | (pos.getZ() & 15) << 4 | pos.getX() & 15;
	}

	static BlockPos position(long chunk, int local) {
		return new BlockPos(ChunkPos.getX(chunk) * 16 + (local & 15), (local >> 8) - 2048, ChunkPos.getZ(chunk) * 16 + (local >> 4 & 15));
	}

	@Nullable Broken broken(BlockPos pos) {
		Patch patch = patches.get(ChunkPos.pack(pos));
		return patch == null ? null : patch.blocks.get(local(pos));
	}

	void add(BlockPos pos, Broken broken, long time) {
		Patch patch = patches.computeIfAbsent(ChunkPos.pack(pos), k -> new Patch());
		if (patch.blocks.put(local(pos), broken) == null) {
			size++;
		}
		if (!Damage.isFire() || patch.lastHit == 0) {
			patch.lastHit = time;
		}
		setDirty();
	}

	void hit(BlockPos pos, long time) {
		Patch patch = patches.get(ChunkPos.pack(pos));
		if (patch != null) {
			patch.lastHit = time;
			setDirty();
		}
	}

	/** Notes that a fire is burning among the ruins of this chunk. */
	void ignited(BlockPos pos) {
		Patch patch = patches.get(ChunkPos.pack(pos));
		if (patch != null) {
			patch.burning = true;
		}
	}

	/** Takes a block off the list; the chunk goes with its last one. */
	void remove(long chunk, int local) {
		Patch patch = patches.get(chunk);
		if (patch != null && patch.blocks.remove(local) != null) {
			size--;
			if (patch.blocks.isEmpty()) {
				patches.remove(chunk);
			}
			setDirty();
		}
	}

	/** A player has built here: the spot is theirs, whatever stood there before. */
	void own(BlockPos pos) {
		if (owned.add(pos.asLong())) {
			setDirty();
		}
		remove(ChunkPos.pack(pos), local(pos));
	}

	void disown(long pos) {
		if (owned.remove(pos)) {
			setDirty();
		}
	}

	// ------------------------------------------------------------------ saving

	private record Entity(long pos, CompoundTag data) {
		static final Codec<Entity> CODEC = RecordCodecBuilder.create(i -> i.group(
			Codec.LONG.fieldOf("pos").forGetter(Entity::pos),
			CompoundTag.CODEC.fieldOf("data").forGetter(Entity::data)
		).apply(i, Entity::new));
	}

	/** The ruins as columns of numbers, with every block state written only once. */
	private record Stored(List<BlockState> states, LongStream positions, IntStream originals, IntStream lefts, List<Entity> entities,
		LongStream times, LongStream owned, List<BoundingBox> boxes) {
		static final Codec<Stored> CODEC = RecordCodecBuilder.create(i -> i.group(
			BlockState.CODEC.listOf().fieldOf("states").forGetter(Stored::states),
			Codec.LONG_STREAM.fieldOf("positions").forGetter(Stored::positions),
			Codec.INT_STREAM.fieldOf("originals").forGetter(Stored::originals),
			Codec.INT_STREAM.fieldOf("lefts").forGetter(Stored::lefts),
			Entity.CODEC.listOf().fieldOf("entities").forGetter(Stored::entities),
			Codec.LONG_STREAM.fieldOf("times").forGetter(Stored::times),
			Codec.LONG_STREAM.fieldOf("owned").forGetter(Stored::owned),
			BoundingBox.CODEC.listOf().fieldOf("boxes").forGetter(Stored::boxes)
		).apply(i, Stored::new));
	}

	private Stored store() {
		List<BlockState> states = new ArrayList<>();
		Map<BlockState, Integer> ids = new HashMap<>();
		long[] positions = new long[size];
		int[] originals = new int[size];
		int[] lefts = new int[size];
		long[] times = new long[patches.size() * 2];
		List<Entity> entities = new ArrayList<>();
		int n = 0;
		int t = 0;
		for (Long2ObjectMap.Entry<Patch> patch : patches.long2ObjectEntrySet()) {
			times[t++] = patch.getLongKey();
			times[t++] = patch.getValue().lastHit;
			for (Int2ObjectMap.Entry<Broken> block : patch.getValue().blocks.int2ObjectEntrySet()) {
				Broken broken = block.getValue();
				long pos = position(patch.getLongKey(), block.getIntKey()).asLong();
				positions[n] = pos;
				originals[n] = ids.computeIfAbsent(broken.original, state -> add(states, state));
				lefts[n] = ids.computeIfAbsent(broken.left, state -> add(states, state));
				if (broken.entity != null) {
					entities.add(new Entity(pos, broken.entity));
				}
				n++;
			}
		}
		return new Stored(states, LongStream.of(positions), IntStream.of(originals), IntStream.of(lefts), entities,
			LongStream.of(times), LongStream.of(owned.toLongArray()), boxes);
	}

	private static int add(List<BlockState> states, BlockState state) {
		states.add(state);
		return states.size() - 1;
	}

	private static RepairData load(Stored stored) {
		RepairData data = new RepairData();
		long[] positions = stored.positions().toArray();
		int[] originals = stored.originals().toArray();
		int[] lefts = stored.lefts().toArray();
		Map<Long, CompoundTag> entities = new HashMap<>();
		stored.entities().forEach(e -> entities.put(e.pos(), e.data()));
		for (int n = 0; n < positions.length; n++) {
			BlockPos pos = BlockPos.of(positions[n]);
			Broken broken = new Broken(stored.states().get(originals[n]), stored.states().get(lefts[n]), entities.get(positions[n]));
			data.add(pos, broken, 0);
			if (broken.left.getBlock() instanceof BaseFireBlock) {
				data.ignited(pos);
			}
		}
		long[] times = stored.times().toArray();
		for (int t = 0; t + 1 < times.length; t += 2) {
			Patch patch = data.patches.get(times[t]);
			if (patch != null) {
				patch.lastHit = times[t + 1];
			}
		}
		stored.owned().forEach(data.owned::add);
		data.boxes.addAll(stored.boxes());
		data.setDirty(false);
		return data;
	}

	public static final Codec<RepairData> CODEC = Stored.CODEC.xmap(RepairData::load, RepairData::store);
	public static final SavedDataType<RepairData> TYPE = new SavedDataType<>(
		MilitaryMod.id("repairs"), RepairData::new, CODEC, DataFixTypes.SAVED_DATA_COMMAND_STORAGE);
}
