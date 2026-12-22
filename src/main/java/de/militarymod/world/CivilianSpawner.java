package de.militarymod.world;

import de.militarymod.ModGameRules;
import de.militarymod.entity.CivilianEntity;
import de.militarymod.entity.ModEntities;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;

/**
 * Keeps the cities of the Militärwelt populated around the players: civilians appear on pavements a little way off and go
 * again when nobody is near. So cities that were generated before have people too. Big cities are busier, nights quieter,
 * and in occupied cities only few people dare to go out. Airports and harbours have their travellers and dockers. Out in the
 * country a farmer walks the field paths now and then.
 */
public final class CivilianSpawner {
	private static final int INTERVAL = 20;
	private static final int PER_CYCLE = 4;
	private static final int ATTEMPTS = 40;
	/** Most civilians in the whole world at once. */
	private static final int LIMIT = 96;
	private static final double COUNT_RANGE = 90.0;
	private static final double DESPAWN_RANGE = 128.0;

	private static int timer;

	private CivilianSpawner() {}

	static void tick(MinecraftServer server) {
		if (++timer < INTERVAL) {
			return;
		}
		timer = 0;
		ServerLevel level = server.getLevel(Level.OVERWORLD);
		if (level == null) {
			return;
		}
		WorldLayout layout = CityWatcher.layout(level);
		if (layout == null) {
			return;
		}
		boolean wanted = level.getGameRules().get(ModGameRules.CIVILIANS);
		List<CivilianEntity> present = new ArrayList<>();
		for (CivilianEntity civilian : level.getEntities(ModEntities.CIVILIAN, Entity::isAlive)) {
			if (!wanted || level.getNearestPlayer(civilian, DESPAWN_RANGE) == null) {
				civilian.discard();
			} else {
				present.add(civilian);
			}
		}
		if (!wanted) {
			return;
		}
		int total = present.size();
		for (ServerPlayer player : level.players()) {
			total += populate(level, layout, player, present, LIMIT - total);
		}
	}

	/** How many civilians belong around {@code (x, z)} right now. */
	private static int target(ServerLevel level, WorldLayout.City city, Site site) {
		if (site != null) {
			return level.isBrightOutside() ? 16 : 5;
		}
		if (city == null) {
			return level.isBrightOutside() ? 3 : 0;
		}
		int count = switch (city.kind) {
			case METROPOLIS -> 36;
			case CITY -> 24;
			default -> 14;
		};
		if (!level.isBrightOutside()) {
			count /= 3;
		}
		if (city.occupied && !CityState.isLiberated(city.id())) {
			count /= 4;
		}
		return count;
	}

	private static int populate(ServerLevel level, WorldLayout layout, ServerPlayer player, List<CivilianEntity> present, int room) {
		int px = player.getBlockX();
		int pz = player.getBlockZ();
		WorldLayout.City city = layout.cityAt(px, pz, 40);
		Site near = city == null ? layout.siteAt(px, pz, 40) : null;
		Site site = near != null && (near.type() == Site.Type.AIRPORT || near.type() == Site.Type.HARBOR) ? near : null;
		int count = 0;
		for (CivilianEntity civilian : present) {
			if (civilian.distanceToSqr(px, civilian.getY(), pz) <= COUNT_RANGE * COUNT_RANGE) {
				count++;
			}
		}
		int wanted = target(level, city, site);
		if (count > wanted) {
			goHome(level, present, px, pz);
			return 0;
		}
		int missing = Math.min(Math.min(wanted - count, PER_CYCLE), room);
		RandomSource random = level.getRandom();
		int added = 0;
		for (int i = 0; i < ATTEMPTS && added < missing; i++) {
			double angle = random.nextDouble() * Math.PI * 2.0;
			double distance = 16.0 + random.nextDouble() * 56.0;
			int x = px + (int) (Math.cos(angle) * distance);
			int z = pz + (int) (Math.sin(angle) * distance);
			// nobody should pop up right in front of the player's eyes
			Vec3 look = player.getLookAngle();
			if (distance < 32.0 && look.x * Math.cos(angle) + look.z * Math.sin(angle) > 0.5) {
				continue;
			}
			if (city != null && !city.contains(x, z, 0) || site != null && !visitable(site, x, z)) {
				continue;
			}
			BlockPos at = new BlockPos(x, WorldLayout.SURFACE_Y + 1, z);
			boolean country = city == null && site == null;
			if (!level.isPositionEntityTicking(at) || !standable(level, at, country)) {
				continue;
			}
			CivilianEntity civilian = ModEntities.CIVILIAN.create(level, EntitySpawnReason.NATURAL);
			if (civilian == null) {
				break;
			}
			int skins = CivilianEntity.SKINS - CivilianEntity.FARMER_SKINS;
			civilian.settle(country ? skins + random.nextInt(CivilianEntity.FARMER_SKINS) : random.nextInt(skins), at);
			float yaw = random.nextFloat() * 360.0F;
			civilian.snapTo(x + 0.5, at.getY(), z + 0.5, yaw, 0.0F);
			civilian.setYHeadRot(yaw);
			civilian.setYBodyRot(yaw);
			level.addFreshEntity(civilian);
			present.add(civilian);
			added++;
		}
		return added;
	}

	/** It got late, or the player moved on to a quieter place: one civilian out of sight goes home. */
	private static void goHome(ServerLevel level, List<CivilianEntity> present, int px, int pz) {
		for (CivilianEntity civilian : present) {
			double distance = civilian.distanceToSqr(px, civilian.getY(), pz);
			if (distance <= COUNT_RANGE * COUNT_RANGE && level.getNearestPlayer(civilian, 40.0) == null) {
				civilian.discard();
				present.remove(civilian);
				return;
			}
		}
	}

	/** Travellers stay at the terminal and the car park, off the runway; dockers stay on the quay side. */
	private static boolean visitable(Site site, int x, int z) {
		int r = site.r(x, z);
		return site.contains(x, z, 0) && (site.type() == Site.Type.AIRPORT ? r >= -24 : r <= -2);
	}

	private static boolean standable(ServerLevel level, BlockPos at, boolean countryside) {
		BlockState ground = level.getBlockState(at.below());
		// in the country only the field paths, in town every pavement, square and lawn
		if (countryside ? !ground.is(Blocks.DIRT_PATH) : !CivilianEntity.pavement(ground)) {
			return false;
		}
		return level.getBlockState(at).isAir() && level.getBlockState(at.above()).isAir();
	}
}
