package de.militarymod.world;

import com.google.gson.JsonArray;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import de.militarymod.MilitaryMod;
import java.io.IOException;
import java.io.InputStream;
import java.nio.ByteBuffer;
import java.nio.charset.StandardCharsets;
import java.nio.file.DirectoryStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.HashSet;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.dimension.DimensionType;
import net.minecraft.world.level.storage.LevelResource;
import org.jspecify.annotations.Nullable;

/**
 * Keeps what a player has already seen as it was when the map changes. The first time a world is opened after a change, every
 * cell of the map in which a chunk has ever been saved is noted in the world folder, once for each change:
 * {@code cells} keep their old content, so the special places only appear elsewhere and no building is broken off, the
 * cities in {@code occupation} stay occupied or free as they were, and no stronghold is put into {@code strongholds}. A new
 * world has nothing to note.
 */
public final class ExploredArea {
	private static final String FILE = "militarymod_explored.json";
	private static final Pattern REGION = Pattern.compile("r\\.(-?\\d+)\\.(-?\\d+)\\.mca");

	private static volatile @Nullable MinecraftServer server;

	private ExploredArea() {}

	/** Called before the levels of a server are created. */
	static void starting(MinecraftServer starting) {
		server = starting;
		WorldLayout.protect(Set.of(), Set.of(), Set.of());
	}

	static void stopped() {
		server = null;
		WorldLayout.protect(Set.of(), Set.of(), Set.of());
	}

	/** Hands the explored cells of the running world to the map. Called by the generator of the Militärwelt. */
	static void apply() {
		MinecraftServer running = server;
		if (running == null) {
			return;
		}
		Path root = running.getWorldPath(LevelResource.ROOT);
		Path file = root.resolve(FILE);
		try {
			JsonObject json = Files.exists(file)
				? JsonParser.parseString(Files.readString(file, StandardCharsets.UTF_8)).getAsJsonObject()
				: new JsonObject();
			JsonArray explored = null;
			for (String part : new String[] {"cells", "occupation", "strongholds"}) {
				if (json.has(part)) {
					continue;
				}
				if (explored == null) {
					explored = list(scan(DimensionType.getStorageFolder(Level.OVERWORLD, root).resolve("region")));
					if (!explored.isEmpty()) {
						MilitaryMod.LOGGER.info("Militärwelt: {} already explored cells stay as they are ({})", explored.size(), part);
					}
				}
				json.add(part, explored);
			}
			if (explored != null) {
				Files.writeString(file, json.toString(), StandardCharsets.UTF_8);
			}
			WorldLayout.protect(keys(json.getAsJsonArray("cells")), keys(json.getAsJsonArray("occupation")),
				keys(json.getAsJsonArray("strongholds")));
		} catch (IOException | RuntimeException e) {
			MilitaryMod.LOGGER.error("Militärwelt: could not note the explored area", e);
		}
	}

	private static Set<Long> keys(JsonArray list) {
		Set<Long> cells = new HashSet<>();
		for (var element : list) {
			JsonArray cell = element.getAsJsonArray();
			cells.add(WorldLayout.key(cell.get(0).getAsInt(), cell.get(1).getAsInt()));
		}
		return cells;
	}

	private static JsonArray list(Set<Long> cells) {
		JsonArray list = new JsonArray();
		for (long key : cells) {
			JsonArray cell = new JsonArray();
			cell.add((int) (key >> 32));
			cell.add((int) key);
			list.add(cell);
		}
		return list;
	}

	/** The cells of all chunks the region files know. */
	private static Set<Long> scan(Path regions) throws IOException {
		Set<Long> cells = new HashSet<>();
		if (!Files.isDirectory(regions)) {
			return cells;
		}
		try (DirectoryStream<Path> files = Files.newDirectoryStream(regions)) {
			for (Path file : files) {
				Matcher name = REGION.matcher(file.getFileName().toString());
				if (!name.matches()) {
					continue;
				}
				int rx = Integer.parseInt(name.group(1));
				int rz = Integer.parseInt(name.group(2));
				// the file starts with one entry of four bytes per chunk; zero means the chunk was never saved
				byte[] header;
				try (InputStream in = Files.newInputStream(file)) {
					header = in.readNBytes(4096);
				}
				ByteBuffer entries = ByteBuffer.wrap(header);
				for (int index = 0; index < header.length / 4; index++) {
					if (entries.getInt(index * 4) != 0) {
						int x = (rx * 32 + (index & 31)) * 16;
						int z = (rz * 32 + (index >> 5)) * 16;
						cells.add(WorldLayout.key(WorldLayout.cellOf(x), WorldLayout.cellOf(z)));
					}
				}
			}
		}
		return cells;
	}
}
