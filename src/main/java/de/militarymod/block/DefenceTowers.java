package de.militarymod.block;

import de.militarymod.network.ModNetworking;
import de.militarymod.team.Team;
import de.militarymod.team.TeamTower;
import de.militarymod.team.Teams;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;

/**
 * The four defence towers (MG turret, SAM site, missile defence battery, C-RAM). Explosions destroy them, and radar and
 * satellite pictures show them so they can be picked as targets.
 */
public final class DefenceTowers {
	private DefenceTowers() {}

	public static boolean is(BlockState state) {
		return state.is(ModBlocks.SENTRY_TURRET) || state.is(ModBlocks.SAM_SITE) || state.is(ModBlocks.AIR_DEFENSE) || state.is(ModBlocks.CRAM);
	}

	/** Whether the tower is on the side of {@code viewer}: their own while it follows its owner, otherwise their team's. */
	private static boolean own(TeamTower tower, ServerPlayer viewer) {
		if (viewer.getUUID().equals(tower.sparedOwner())) {
			return true;
		}
		Team mine = Teams.of(viewer);
		if (mine == null) {
			return false;
		}
		return mine == (tower.team() != null ? tower.team() : Teams.ofPlayer(viewer.level().getServer(), tower.owner()));
	}

	/** A tower as a contact on a radar or satellite picture centred on {@code c}, as {@code viewer} sees it. */
	public static ModNetworking.RadarContact contact(BlockEntity tower, Vec3 c, ServerPlayer viewer) {
		BlockPos pos = tower.getBlockPos();
		int type = tower instanceof TeamTower t && own(t, viewer) ? RadarStationBlockEntity.TYPE_OWN_TOWER : RadarStationBlockEntity.TYPE_TOWER;
		// a short name of its own: the block names are too long for a map
		String label = "radar.militarymod.tower." + BuiltInRegistries.BLOCK.getKey(tower.getBlockState().getBlock()).getPath();
		return new ModNetworking.RadarContact(type, (float) (pos.getX() + 0.5 - c.x), (float) (pos.getZ() + 0.5 - c.z), pos.getY(), label,
			0.0F, 0.0F, Float.NaN, Float.NaN);
	}
}
