package de.militarymod.ship;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import de.militarymod.MilitaryMod;
import de.militarymod.entity.ShipEntity;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.core.UUIDUtil;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.datafix.DataFixTypes;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.saveddata.SavedData;
import net.minecraft.world.level.saveddata.SavedDataType;
import net.minecraft.world.phys.Vec3;
import org.jspecify.annotations.Nullable;

/**
 * Which room of the interior dimension belongs to which ship. Every ship that was ever entered owns one plot; the
 * plots lie on a grid, {@link #SPACING} blocks apart. The data is saved with the world.
 */
public class ShipInteriors extends SavedData {
	/** The dimension (data/militarymod/dimension/ship_interior.json) all rooms are in. */
	public static final ResourceKey<Level> DIMENSION = ResourceKey.create(Registries.DIMENSION, MilitaryMod.id("ship_interior"));
	/** Distance between two plots, and plots per row. */
	public static final int SPACING = 128;
	public static final int PER_ROW = 16;
	/** The lowest layer of the shell of a room. */
	public static final int BASE_Y = 8;

	/** One room. {@code ship} is the ship it belongs to now, empty while the ship is packed up. */
	public static final class Plot {
		public final int id;
		public final int type;
		/** Which layout of the room was built (see {@link ShipInteriorBuilder#layout}); rooms from before layouts were counted are 1. */
		public int layout;
		/** The boat that is moored at the dock of the room (entity type, e.g. {@code minecraft:oak_boat}), or null. The boat in the pool is only its picture. */
		@Nullable String boat;
		@Nullable UUID ship;
		@Nullable ResourceKey<Level> dimension;
		@Nullable Vec3 pos;
		float yaw;

		Plot(int id, int type, int layout, Optional<String> boat, Optional<UUID> ship, Optional<ResourceKey<Level>> dimension, Optional<Vec3> pos, float yaw) {
			this.id = id;
			this.type = type;
			this.layout = layout;
			this.boat = boat.orElse(null);
			this.ship = ship.orElse(null);
			this.dimension = dimension.orElse(null);
			this.pos = pos.orElse(null);
			this.yaw = yaw;
		}

		public @Nullable String boat() {
			return boat;
		}

		public @Nullable UUID ship() {
			return ship;
		}

		/** Where the ship was seen last (dimension and position), for exits while it is not loaded. */
		public @Nullable ResourceKey<Level> dimension() {
			return dimension;
		}

		public @Nullable Vec3 pos() {
			return pos;
		}

		public float yaw() {
			return yaw;
		}

		static final Codec<Plot> CODEC = RecordCodecBuilder.create(i -> i.group(
			Codec.INT.fieldOf("id").forGetter(p -> p.id),
			Codec.INT.fieldOf("type").forGetter(p -> p.type),
			Codec.INT.optionalFieldOf("layout", 1).forGetter(p -> p.layout),
			Codec.STRING.optionalFieldOf("boat").forGetter(p -> Optional.ofNullable(p.boat)),
			UUIDUtil.CODEC.optionalFieldOf("ship").forGetter(p -> Optional.ofNullable(p.ship)),
			Level.RESOURCE_KEY_CODEC.optionalFieldOf("dimension").forGetter(p -> Optional.ofNullable(p.dimension)),
			Vec3.CODEC.optionalFieldOf("pos").forGetter(p -> Optional.ofNullable(p.pos)),
			Codec.FLOAT.optionalFieldOf("yaw", 0.0F).forGetter(p -> p.yaw)
		).apply(i, Plot::new));
	}

	public static final Codec<ShipInteriors> CODEC = RecordCodecBuilder.create(i -> i.group(
		Plot.CODEC.listOf().optionalFieldOf("plots", List.of()).forGetter(s -> s.plots),
		Codec.INT.optionalFieldOf("next", 0).forGetter(s -> s.next)
	).apply(i, ShipInteriors::new));
	public static final SavedDataType<ShipInteriors> TYPE = new SavedDataType<>(
		MilitaryMod.id("ship_interiors"), ShipInteriors::new, CODEC, DataFixTypes.SAVED_DATA_COMMAND_STORAGE);

	private final List<Plot> plots;
	private int next;

	public ShipInteriors() {
		this(List.of(), 0);
	}

	private ShipInteriors(List<Plot> plots, int next) {
		this.plots = new ArrayList<>(plots);
		this.next = next;
	}

	public static ShipInteriors get(MinecraftServer server) {
		return server.getDataStorage().computeIfAbsent(TYPE);
	}

	/** The interior dimension, or null when the data pack is missing. */
	public static @Nullable ServerLevel level(MinecraftServer server) {
		return server.getLevel(DIMENSION);
	}

	public @Nullable Plot plot(int id) {
		for (Plot p : plots) {
			if (p.id == id) {
				return p;
			}
		}
		return null;
	}

	/** Every plot in use. */
	public List<Plot> all() {
		return List.copyOf(plots);
	}

	/** The plot that contains this position of the interior dimension, or null. */
	public @Nullable Plot plotAt(BlockPos pos) {
		if (pos.getX() < -SPACING / 2 || pos.getZ() < -SPACING / 2) {
			return null;
		}
		int col = Math.floorDiv(pos.getX() + SPACING / 2, SPACING);
		int row = Math.floorDiv(pos.getZ() + SPACING / 2, SPACING);
		if (col >= PER_ROW) {
			return null;
		}
		return plot(row * PER_ROW + col);
	}

	/** The block position of the (west, bottom, north) corner of the inside of the room of this plot. */
	public static BlockPos origin(int id) {
		return new BlockPos((id % PER_ROW) * SPACING, BASE_Y + 1, (id / PER_ROW) * SPACING);
	}

	/** A new, still empty plot for a ship of this type. Plot 0 is never used so that 0 can mean "no interior". */
	public Plot allocate(int type, UUID ship) {
		int free = 1;
		while (plot(free) != null) {
			free++;
		}
		Plot plot = new Plot(free, type, ShipInteriorBuilder.layout(ShipEntity.Type.values()[type]), Optional.empty(), Optional.of(ship), Optional.empty(), Optional.empty(), 0.0F);
		plots.add(plot);
		next = Math.max(next, free + 1);
		this.setDirty();
		return plot;
	}

	/** A boat is moored at the dock (its entity type), or none. */
	public void setBoat(Plot plot, @Nullable String boat) {
		if (!java.util.Objects.equals(plot.boat, boat)) {
			plot.boat = boat;
			this.setDirty();
		}
	}

	/** The room was rebuilt in another layout. */
	public void setLayout(Plot plot, int layout) {
		plot.layout = layout;
		this.setDirty();
	}

	public void release(int id) {
		if (plots.removeIf(p -> p.id == id)) {
			this.setDirty();
		}
	}

	public void attach(Plot plot, UUID ship) {
		plot.ship = ship;
		this.setDirty();
	}

	/** The ship was packed up: the room stays, on the item. */
	public void detach(Plot plot) {
		plot.ship = null;
		plot.dimension = null;
		plot.pos = null;
		this.setDirty();
	}

	/** Remembers where the ship is, so that the way out also works while it is not loaded. */
	public void track(Plot plot, ResourceKey<Level> dimension, Vec3 pos, float yaw) {
		if (dimension.equals(plot.dimension) && plot.pos != null && plot.pos.distanceToSqr(pos) < 4.0) {
			return;
		}
		plot.dimension = dimension;
		plot.pos = pos;
		plot.yaw = yaw;
		this.setDirty();
	}
}
