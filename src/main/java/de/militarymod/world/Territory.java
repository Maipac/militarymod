package de.militarymod.world;

import de.militarymod.block.AirDefenseBlockEntity;
import de.militarymod.block.CramBlockEntity;
import de.militarymod.block.LandmineBlock;
import de.militarymod.block.LongRadarBlockEntity;
import de.militarymod.block.ModBlocks;
import de.militarymod.block.SamSiteBlockEntity;
import de.militarymod.block.SentryTurretBlockEntity;
import de.militarymod.entity.SoldierEntity;
import de.militarymod.entity.TankEntity;
import de.militarymod.structure.BaseBuilder;
import de.militarymod.structure.BasePiece;
import de.militarymod.structure.ModStructures;
import de.militarymod.structure.OutpostPiece;
import de.militarymod.team.Team;
import de.militarymod.team.TeamTower;
import de.militarymod.team.Teams;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.DyeColor;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.chunk.LevelChunk;
import net.minecraft.world.level.levelgen.structure.BoundingBox;
import net.minecraft.world.level.levelgen.structure.StructurePiece;
import net.minecraft.world.level.levelgen.structure.StructureStart;
import net.minecraft.world.phys.AABB;
import org.jspecify.annotations.Nullable;

/**
 * Every place of the world that can be held: the cities, bases and special places of the Militärwelt's map, and the enemy
 * outposts and bases that are structures (in any world). Each has an id that never changes; who holds it is saved in
 * {@link CityState} under that id, and {@link #holder} answers it.
 */
public final class Territory {
	public enum Kind {
		METROPOLIS, CITY, TOWN, BASE, AIRBASE, NAVY, FORT, OUTPOST, AIRPORT, HARBOR, ISLAND;

		public String key() {
			return name().toLowerCase(Locale.ROOT);
		}

		public boolean city() {
			return this == METROPOLIS || this == CITY || this == TOWN;
		}
	}

	/**
	 * One place. {@code area} is x0, z0, x1, z1 of its ground, {@code side} the team the world gave it (null: nobody's),
	 * {@code post} the spot to hold in order to take it.
	 */
	public record Place(String id, Kind kind, String name, int x, int z, int[] area, @Nullable Team side, BlockPos post) {
		public boolean contains(int px, int pz) {
			return px >= area[0] && px <= area[2] && pz >= area[1] && pz <= area[3];
		}
	}

	/** Who holds a place; {@code taken} once somebody has conquered it (then the team may be null: a winner without one). */
	public record Holder(@Nullable Team team, boolean taken) {
		public boolean heldBy(@Nullable Team of) {
			return taken && team == null || team != null && team == of;
		}
	}

	private static final String[] BASE_NAMES = {"Adler", "Falke", "Wolf", "Bär", "Luchs", "Habicht", "Keiler", "Greif", "Uhu", "Marder",
		"Bussard", "Hirsch", "Kranich", "Otter", "Panther", "Rabe"};
	private static final String[] POST_NAMES = {"Anton", "Berta", "Cäsar", "Dora", "Emil", "Friedrich", "Gustav", "Heinrich", "Ida",
		"Julius", "Konrad", "Ludwig", "Martha", "Nordpol", "Otto", "Paula"};

	private Territory() {}

	public static Holder holder(MinecraftServer server, Place place) {
		CityState state = CityState.get(server);
		return state.taken(place.id()) ? new Holder(Team.byName(state.teamOf(place.id())), true) : new Holder(place.side(), false);
	}

	/** A place somebody has taken, with the team that holds it now (null: a winner without a team). */
	public record Claim(String id, Kind kind, String name, int x, int z, @Nullable Team team) {}

	/**
	 * Every place that has been taken. What the world gave a side from the start is not in here (the map is endless, so
	 * there is no list of all of it).
	 */
	public static List<Claim> claims(MinecraftServer server) {
		CityState state = CityState.get(server);
		WorldLayout layout = server.overworld().getChunkSource().getGenerator() instanceof MilitaryChunkGenerator generator
			? generator.layout() : null;
		List<Claim> claims = new ArrayList<>();
		state.holders().forEach((id, team) -> {
			CityState.Entry entry = state.entry(id);
			if (entry != null) {
				claims.add(new Claim(id, Kind.valueOf(entry.kind().toUpperCase(Locale.ROOT)), entry.name(), entry.x(), entry.z(),
					Team.byName(team)));
			} else if (layout != null) {
				// a city freed before anything but its cell was noted
				String[] at = id.split(",");
				WorldLayout.City city = layout.cell(Integer.parseInt(at[0]), Integer.parseInt(at[1])).city();
				if (city != null) {
					Place place = of(city);
					claims.add(new Claim(id, place.kind(), place.name(), place.x(), place.z(), Team.byName(team)));
				}
			}
		});
		return claims;
	}

	/** The one spot where a place changes hands: everything that takes a place goes through here. */
	static void claim(MinecraftServer server, Place place, @Nullable Team team) {
		CityState.get(server).take(place.id(), team == null ? "" : team.getSerializedName(),
			new CityState.Entry(place.kind().key(), place.name(), place.x(), place.z()));
		de.militarymod.economy.Economy.claimed(server, place, team);
		de.militarymod.army.Army.claimed(server, place, team);
	}

	// ------------------------------------------------------------------ the places of the map

	public static Place of(WorldLayout.City city) {
		Kind kind = city.kind == WorldLayout.Kind.METROPOLIS ? Kind.METROPOLIS : city.kind == WorldLayout.Kind.CITY ? Kind.CITY : Kind.TOWN;
		BlockPos post = city.occupied ? CityPlan.garrisonPost(city) : new BlockPos(city.x, WorldLayout.SURFACE_Y + 1, city.z);
		return new Place(city.id(), kind, city.name, city.x, city.z,
			new int[] {city.x - city.half, city.z - city.half, city.x + city.half, city.z + city.half},
			city.occupied ? CityBuilder.ENEMY : null, post);
	}

	private static Place of(WorldLayout layout, int i, int j, WorldLayout.Base base) {
		BlockPos origin = new BlockPos(base.x(), WorldLayout.SURFACE_Y + 1, base.z());
		Direction facing = base.facingEast() ? Direction.EAST : Direction.WEST;
		String name = BASE_NAMES[(int) Math.floorMod(WorldLayout.mix(layout.seed(), i, j, 77), (long) BASE_NAMES.length)];
		return new Place("base:" + i + "," + j, Kind.BASE, name, base.x(), base.z(), WorldLayout.baseArea(base),
			Team.values()[base.team()], BaseBuilder.commandPost(origin, facing));
	}

	private static Place of(WorldLayout layout, int i, int j, Site site) {
		boolean stronghold = site.type() == Site.Type.ISLAND
			&& (site.variant() == Site.ISLAND_MILITARY || site.variant() == Site.ISLAND_AIRSTRIP);
		Kind kind = switch (site.type()) {
			case AIRPORT -> Kind.AIRPORT;
			case AIRBASE -> Kind.AIRBASE;
			case HARBOR -> Kind.HARBOR;
			case NAVY -> Kind.NAVY;
			case ISLAND -> stronghold ? Kind.FORT : Kind.ISLAND;
		};
		boolean military = kind == Kind.AIRBASE || kind == Kind.NAVY || kind == Kind.FORT;
		// the open spot of each kind, in the frame of the site
		int r = switch (site.type()) {
			case AIRPORT -> 42;
			case AIRBASE -> 30;
			case HARBOR -> -36;
			case NAVY -> -14;
			case ISLAND -> site.variant() == Site.ISLAND_AIRSTRIP ? 12 : 0;
		};
		int px = site.wx(0, r);
		int pz = site.wz(0, r);
		return new Place("site:" + i + "," + j, kind, site.name(), site.x(), site.z(), site.area(),
			military ? Team.values()[site.team()] : null, new BlockPos(px, layout.height(px, pz) + 1, pz));
	}

	/** The places in one cell of the map. */
	private static void cell(WorldLayout layout, int i, int j, List<Place> out) {
		WorldLayout.Cell cell = layout.cell(i, j);
		if (cell.city() != null) {
			out.add(of(cell.city()));
		}
		if (cell.base() != null) {
			out.add(of(layout, i, j, cell.base()));
		}
		if (cell.site() != null) {
			out.add(of(layout, i, j, cell.site()));
		}
	}

	/** The places of the map whose cells are within {@code radius} blocks of the point. */
	static List<Place> mapPlaces(WorldLayout layout, int x, int z, int radius) {
		List<Place> places = new ArrayList<>();
		for (int i = WorldLayout.cellOf(x - radius); i <= WorldLayout.cellOf(x + radius); i++) {
			for (int j = WorldLayout.cellOf(z - radius); j <= WorldLayout.cellOf(z + radius); j++) {
				cell(layout, i, j, places);
			}
		}
		return places;
	}

	/** The places of the Militärwelt's map around this spot (none in other worlds); what is a structure is not among them. */
	public static List<Place> around(ServerLevel level, int x, int z, int radius) {
		return level.getChunkSource().getGenerator() instanceof MilitaryChunkGenerator generator && generator.layout() != null
			? mapPlaces(generator.layout(), x, z, radius) : List.of();
	}

	/** True if the world had given the place to nobody: taking it needed no fight. */
	public static boolean neutral(MinecraftServer server, Claim claim) {
		for (Place place : around(server.overworld(), claim.x(), claim.z(), 0)) {
			if (place.id().equals(claim.id())) {
				return place.side() == null;
			}
		}
		return false;
	}

	// ------------------------------------------------------------------ the places that are structures

	static @Nullable Place of(StructurePiece piece, ChunkPos chunk) {
		String id = "struct:" + chunk.x() + "," + chunk.z();
		long mixed = WorldLayout.mix(chunk.x(), chunk.z(), 0, 78);
		BoundingBox box = piece.getBoundingBox();
		int[] area = {box.minX(), box.minZ(), box.maxX(), box.maxZ()};
		if (piece instanceof OutpostPiece outpost) {
			BlockPos origin = outpost.origin();
			// a number too, since there are far more outposts than names
			String name = POST_NAMES[(int) Math.floorMod(mixed, (long) POST_NAMES.length)] + "-" + (1 + Math.floorMod(mixed >>> 8, 99L));
			return new Place(id, Kind.OUTPOST, name, origin.getX(), origin.getZ(), area, outpost.team(), origin);
		}
		if (piece instanceof BasePiece base) {
			BlockPos origin = base.origin();
			String name = BASE_NAMES[(int) Math.floorMod(mixed, (long) BASE_NAMES.length)];
			return new Place(id, Kind.BASE, name, origin.getX(), origin.getZ(), area, base.team(),
				BaseBuilder.commandPost(origin, base.facing()));
		}
		return null;
	}

	/** The place the position lies in, or null. */
	public static @Nullable Place at(ServerLevel level, BlockPos pos) {
		WorldLayout layout = level.getChunkSource().getGenerator() instanceof MilitaryChunkGenerator generator ? generator.layout() : null;
		if (layout != null) {
			List<Place> places = new ArrayList<>(2);
			cell(layout, WorldLayout.cellOf(pos.getX()), WorldLayout.cellOf(pos.getZ()), places);
			for (Place place : places) {
				if (place.contains(pos.getX(), pos.getZ())) {
					return place;
				}
			}
		}
		if (!level.isLoaded(pos)) {
			return null;
		}
		StructureStart start = level.structureManager().getStructureWithPieceAt(pos, holder ->
			holder.value().type() == ModStructures.ENEMY_OUTPOST || holder.value().type() == ModStructures.MILITARY_BASE);
		return start.isValid() ? of(start.getPieces().getFirst(), start.getChunkPos()) : null;
	}

	// ------------------------------------------------------------------ taking over

	private static DyeColor dye(@Nullable Team team) {
		if (team == null) {
			return DyeColor.WHITE;
		}
		return switch (team) {
			case RED -> DyeColor.RED;
			case BLUE -> DyeColor.BLUE;
			case GREEN -> DyeColor.GREEN;
			case YELLOW -> DyeColor.YELLOW;
		};
	}

	/**
	 * Hands what the side {@code from} still has standing in a place over to {@code to}: its soldiers change sides (or leave,
	 * for a winner without a team), its tanks and defences too. Only what is loaded; call it again for the rest.
	 */
	static void handOver(ServerLevel level, Place place, Team from, @Nullable Team to, ServerPlayer player) {
		if (from == to) {
			return;
		}
		int[] a = place.area();
		AABB box = new AABB(a[0] - 8, place.post().getY() - 24, a[1] - 8, a[2] + 9, place.post().getY() + 64, a[3] + 9);
		for (SoldierEntity soldier : level.getEntitiesOfClass(SoldierEntity.class, box,
			s -> s.isAlive() && s.isGarrison() && s.team() == from)) {
			if (to == null) {
				soldier.discard();
				continue;
			}
			soldier.changeTeam(to);
			// pilots stay the guard of the place and keep scrambling for it
			if (soldier.getVehicle() == null) {
				soldier.setGarrison(false);
				soldier.orderGuard(soldier.blockPosition(), 12);
			}
		}
		for (TankEntity tank : level.getEntitiesOfClass(TankEntity.class, box, t -> t.isAlive() && t.garrison() == from)) {
			tank.setGarrison(to);
		}
		for (LevelChunk chunk : loadedChunks(level, a)) {
			for (BlockEntity be : List.copyOf(chunk.getBlockEntities().values())) {
				// only what the world built: what a player placed stays theirs
				if (be instanceof TeamTower tower && tower.team() == from && tower.owner() == null) {
					tower.setTeam(to);
					own(be, player);
				}
			}
		}
	}

	private static void own(BlockEntity be, ServerPlayer player) {
		switch (be) {
			case SentryTurretBlockEntity turret -> turret.setOwner(player.getUUID());
			case SamSiteBlockEntity sam -> sam.setOwner(player.getUUID());
			case CramBlockEntity cram -> cram.setOwner(player.getUUID());
			case AirDefenseBlockEntity battery -> battery.setOwner(player.getUUID());
			case LongRadarBlockEntity radar -> radar.setOwner(player.getUUID());
			default -> {
			}
		}
		be.setChanged();
	}

	private static List<LevelChunk> loadedChunks(ServerLevel level, int[] area) {
		List<LevelChunk> chunks = new ArrayList<>();
		for (int cx = area[0] >> 4; cx <= area[2] >> 4; cx++) {
			for (int cz = area[1] >> 4; cz <= area[3] >> 4; cz++) {
				LevelChunk chunk = level.getChunkSource().getChunkNow(cx, cz);
				if (chunk != null) {
					chunks.add(chunk);
				}
			}
		}
		return chunks;
	}

	/** The minefield of a taken place now knows its new owners; without a team there is nobody it could spare, so it is cleared. */
	static void mines(ServerLevel level, Place place, Team from, @Nullable Team to) {
		if (from == to) {
			return;
		}
		int[] a = place.area();
		BlockPos.MutableBlockPos pos = new BlockPos.MutableBlockPos();
		for (LevelChunk chunk : loadedChunks(level, a)) {
			ChunkPos at = chunk.getPos();
			for (int x = Math.max(a[0], at.getMinBlockX()); x <= Math.min(a[2], at.getMaxBlockX()); x++) {
				for (int z = Math.max(a[1], at.getMinBlockZ()); z <= Math.min(a[3], at.getMaxBlockZ()); z++) {
					for (int y = place.post().getY() - 4; y <= place.post().getY() + 4; y++) {
						BlockState state = chunk.getBlockState(pos.set(x, y, z));
						if (state.is(ModBlocks.LANDMINE) && state.getValue(LandmineBlock.TEAM).team() == from) {
							level.setBlock(pos.immutable(), to == null ? Blocks.AIR.defaultBlockState()
								: state.setValue(LandmineBlock.TEAM, LandmineBlock.Marking.of(to)), Block.UPDATE_CLIENTS);
						}
					}
				}
			}
		}
	}

	/** Banners and painted concrete around the command post change from the old colour to the new one. */
	static void repaint(ServerLevel level, Place place, Team from, @Nullable Team to) {
		if (from == to) {
			return;
		}
		Block concrete = Blocks.CONCRETE.pick(dye(from));
		Block banner = Blocks.BANNER.pick(dye(from));
		BlockPos post = place.post();
		for (BlockPos pos : BlockPos.betweenClosed(post.offset(-30, -2, -30), post.offset(30, 14, 30))) {
			if (!level.isLoaded(pos)) {
				continue;
			}
			BlockState state = level.getBlockState(pos);
			if (state.is(concrete)) {
				level.setBlock(pos, Blocks.CONCRETE.pick(dye(to)).defaultBlockState(), Block.UPDATE_CLIENTS);
			} else if (state.is(banner)) {
				level.setBlock(pos, Blocks.BANNER.pick(dye(to)).withPropertiesOf(state), Block.UPDATE_CLIENTS);
			}
		}
	}

	// ------------------------------------------------------------------ rebuilding after a fight

	/**
	 * What to put back where {@code original} was destroyed: as the place looks today, for whoever holds it now. Mines and
	 * colours of a place that has changed hands since are the new owner's. Null: leave the spot empty.
	 */
	public static @Nullable BlockState rebuilt(ServerLevel level, BlockPos pos, BlockState original) {
		Place place = at(level, pos);
		if (place == null || place.side() == null) {
			return original;
		}
		Holder holder = holder(level.getServer(), place);
		Team from = place.side();
		Team to = holder.team();
		if (!holder.taken() || to == from) {
			return original;
		}
		if (original.is(ModBlocks.LANDMINE) && original.getValue(LandmineBlock.TEAM).team() == from) {
			return to == null ? null : original.setValue(LandmineBlock.TEAM, LandmineBlock.Marking.of(to));
		}
		BlockPos post = place.post();
		if (place.kind().city()) {
			for (BlockPos cloth : CityBuilder.flagCloth(post)) {
				if (cloth.equals(pos) && original == CityBuilder.flag(from)) {
					return CityBuilder.flag(to);
				}
			}
		} else if (Math.abs(pos.getX() - post.getX()) <= 30 && Math.abs(pos.getZ() - post.getZ()) <= 30
			&& pos.getY() - post.getY() >= -2 && pos.getY() - post.getY() <= 14) {
			if (original.is(Blocks.CONCRETE.pick(dye(from)))) {
				return Blocks.CONCRETE.pick(dye(to)).defaultBlockState();
			}
			if (original.is(Blocks.BANNER.pick(dye(from)))) {
				return Blocks.BANNER.pick(dye(to)).withPropertiesOf(original);
			}
		}
		return original;
	}

	/** A rebuilt gun or radar of a place that has changed hands goes to the new owner, like the ones left standing. */
	public static void handBack(ServerLevel level, BlockEntity be) {
		if (!(be instanceof TeamTower tower) || tower.owner() != null) {
			return;
		}
		Place place = at(level, be.getBlockPos());
		if (place == null || place.side() == null || tower.team() != place.side()) {
			return;
		}
		Holder holder = holder(level.getServer(), place);
		if (!holder.taken() || holder.team() == place.side()) {
			return;
		}
		for (ServerPlayer player : level.players()) {
			if (Teams.of(player) == holder.team()) {
				tower.setTeam(holder.team());
				own(be, player);
				return;
			}
		}
	}
}
