package de.militarymod.world;

import static de.militarymod.world.Blox.G;

import de.militarymod.structure.AirBaseBuilder;
import de.militarymod.structure.AirportBuilder;
import de.militarymod.structure.HarborBuilder;
import de.militarymod.structure.IslandBuilder;
import de.militarymod.structure.NavyBuilder;
import de.militarymod.structure.StrongholdBuilder;
import de.militarymod.team.Team;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.level.levelgen.structure.BoundingBox;

/** Draws the part of a special place (see {@link Site}) that lies in one chunk. */
final class SiteBuilders {
	private SiteBuilders() {}

	static void build(Canvas canvas, WorldLayout layout, Site site) {
		// some things (crowns of palms, ships) reach a little beyond the area
		if (!site.overlaps(canvas.minX, canvas.minZ, canvas.maxX, canvas.maxZ, 8)) {
			return;
		}
		BlockPos origin = new BlockPos(site.x(), G, site.z());
		Direction facing = direction(site.facing());
		Team team = Team.values()[site.team()];
		BoundingBox box = canvas.box();
		switch (site.type()) {
			case AIRPORT -> AirportBuilder.build(canvas.level, box, origin, facing, site.seed());
			case AIRBASE -> AirBaseBuilder.build(canvas.level, box, origin, facing, team);
			case HARBOR -> HarborBuilder.build(canvas.level, box, origin, facing, site.seed());
			case NAVY -> NavyBuilder.build(canvas.level, box, origin, facing, team);
			case ISLAND -> IslandBuilder.build(canvas.level, box, layout, site, facing);
			case STRONGHOLD -> StrongholdBuilder.build(canvas.level, box, origin, facing, team, WorldLayout.generalName(site), site.name());
		}
	}

	static Direction direction(Site.Facing facing) {
		return switch (facing) {
			case EAST -> Direction.EAST;
			case SOUTH -> Direction.SOUTH;
			case WEST -> Direction.WEST;
			case NORTH -> Direction.NORTH;
		};
	}
}
