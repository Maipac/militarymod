package de.militarymod.ireal;

import de.militarymod.MilitaryMod;
import de.militarymod.entity.BigJahuEntity;
import de.militarymod.entity.ModEntities;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.portal.TeleportTransition;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

/**
 * The Ireal realm: a dimension of floating islands under a violet sky (see data/militarymod/dimension). Its heart is a
 * floating arena above the world origin, where Big Jahu waits. The arena is built on the first visit; the bedrock block
 * in its centre marks it as built.
 */
public final class Ireal {
	public static final ResourceKey<Level> LEVEL = ResourceKey.create(Registries.DIMENSION, MilitaryMod.id("ireal"));
	/** Centre of the arena floor. */
	public static final BlockPos CENTER = new BlockPos(0, 170, 0);
	public static final int RADIUS = 20;
	/** How close (horizontally) to the arena centre the Jahu horn works. */
	public static final double HORN_RANGE = 48.0;

	private Ireal() {}

	public static boolean isIreal(Level level) {
		return level.dimension() == LEVEL;
	}

	/** Sends the player into Ireal (onto the arena), or from Ireal back to their respawn point. */
	public static void travel(ServerPlayer player) {
		player.stopRiding();
		if (isIreal(player.level())) {
			player.teleport(TeleportTransition.createDefault(player, TeleportTransition.PLAY_PORTAL_SOUND));
			return;
		}
		ServerLevel ireal = player.level().getServer().getLevel(LEVEL);
		if (ireal == null) {
			MilitaryMod.LOGGER.error("Dimension {} is missing", LEVEL.identifier());
			return;
		}
		boolean newArena = buildArenaIfMissing(ireal);
		Vec3 arrival = new Vec3(CENTER.getX() + 0.5, CENTER.getY() + 1, CENTER.getZ() + RADIUS - 3 + 0.5);
		player.teleport(new TeleportTransition(ireal, arrival, Vec3.ZERO, 180.0F, 0.0F, TeleportTransition.PLAY_PORTAL_SOUND));
		player.sendSystemMessage(Component.translatable("message.militarymod.ireal_welcome").withStyle(ChatFormatting.LIGHT_PURPLE));
		if (newArena) {
			summonBoss(ireal);
		}
	}

	/** True if a Big Jahu is alive (and loaded) near the arena. */
	public static boolean bossAlive(ServerLevel level) {
		return !level.getEntitiesOfClass(BigJahuEntity.class, new AABB(CENTER).inflate(160.0, 128.0, 160.0), BigJahuEntity::isAlive).isEmpty();
	}

	public static void summonBoss(ServerLevel level) {
		BigJahuEntity jahu = ModEntities.BIG_JAHU.create(level, EntitySpawnReason.EVENT);
		if (jahu == null) {
			return;
		}
		jahu.snapTo(CENTER.getX() + 0.5, CENTER.getY() + 1, CENTER.getZ() - 6 + 0.5, 0.0F, 0.0F);
		level.addFreshEntity(jahu);
		level.sendParticles(ParticleTypes.REVERSE_PORTAL, jahu.getX(), jahu.getY() + 3, jahu.getZ(), 200, 1.5, 3.0, 1.5, 0.2);
		level.playSound(null, jahu.getX(), jahu.getY(), jahu.getZ(), SoundEvents.WITHER_SPAWN, SoundSource.HOSTILE, 4.0F, 0.7F);
		level.getServer().getPlayerList().broadcastSystemMessage(
			Component.translatable("message.militarymod.big_jahu_awakens").withStyle(ChatFormatting.DARK_PURPLE, ChatFormatting.BOLD), false);
	}

	/** Builds the floating arena unless it already exists. Returns true if it was built now. */
	public static boolean buildArenaIfMissing(ServerLevel level) {
		if (level.getBlockState(CENTER).is(Blocks.BEDROCK)) {
			return false;
		}
		int cx = CENTER.getX(), cy = CENTER.getY(), cz = CENTER.getZ();
		BlockPos.MutableBlockPos pos = new BlockPos.MutableBlockPos();
		int r = RADIUS;
		for (int dx = -r - 2; dx <= r + 2; dx++) {
			for (int dz = -r - 2; dz <= r + 2; dz++) {
				double d = Math.sqrt(dx * dx + dz * dz);
				if (d > r + 1.5) {
					continue;
				}
				// Clear the space above the floor (floating islands may reach into it).
				for (int dy = 1; dy <= 16; dy++) {
					set(level, pos.set(cx + dx, cy + dy, cz + dz), Blocks.AIR.defaultBlockState());
				}
				if (d > r + 0.5) {
					continue;
				}
				// Floor.
				BlockState floor;
				if (d >= r - 1) {
					floor = Blocks.CRYING_OBSIDIAN.defaultBlockState();
				} else if (((int) d) % 5 == 0) {
					floor = Blocks.AMETHYST_BLOCK.defaultBlockState();
				} else {
					floor = Blocks.POLISHED_BLACKSTONE_BRICKS.defaultBlockState();
				}
				set(level, pos.set(cx + dx, cy, cz + dz), floor);
				// Rim wall, two blocks high.
				if (d >= r - 0.5) {
					set(level, pos.set(cx + dx, cy + 1, cz + dz), Blocks.POLISHED_BLACKSTONE_BRICKS.defaultBlockState());
					set(level, pos.set(cx + dx, cy + 2, cz + dz), Blocks.POLISHED_BLACKSTONE_BRICK_WALL.defaultBlockState());
				}
				// Tapered rock underneath, like a floating island.
				for (int k = 1; k <= 8; k++) {
					if (d <= r - k * 2.2) {
						set(level, pos.set(cx + dx, cy - k, cz + dz), k == 1 ? Blocks.OBSIDIAN.defaultBlockState() : Blocks.BLACKSTONE.defaultBlockState());
					}
				}
			}
		}
		// Four pillars with lights.
		for (int i = 0; i < 4; i++) {
			double a = Math.PI / 4 + i * Math.PI / 2;
			int px = cx + (int) Math.round(Math.cos(a) * (r - 5));
			int pz = cz + (int) Math.round(Math.sin(a) * (r - 5));
			for (int dy = 1; dy <= 7; dy++) {
				set(level, pos.set(px, cy + dy, pz), Blocks.CRYING_OBSIDIAN.defaultBlockState());
			}
			set(level, pos.set(px, cy + 8, pz), Blocks.PEARLESCENT_FROGLIGHT.defaultBlockState());
		}
		// Lights in the floor so nothing spawns on the arena.
		for (int i = 0; i < 12; i++) {
			double a = i * Math.PI * 2 / 12;
			for (int ring : new int[] {6, 13}) {
				set(level, pos.set(cx + (int) Math.round(Math.cos(a) * ring), cy, cz + (int) Math.round(Math.sin(a) * ring)),
					Blocks.PEARLESCENT_FROGLIGHT.defaultBlockState());
			}
		}
		// Centre: the (unbreakable) marker with a ring of gilded blackstone.
		for (int dx = -1; dx <= 1; dx++) {
			for (int dz = -1; dz <= 1; dz++) {
				set(level, pos.set(cx + dx, cy, cz + dz), Blocks.GILDED_BLACKSTONE.defaultBlockState());
			}
		}
		set(level, pos.set(cx, cy, cz), Blocks.BEDROCK.defaultBlockState());
		return true;
	}

	private static void set(ServerLevel level, BlockPos pos, BlockState state) {
		level.setBlock(pos, state, Block.UPDATE_CLIENTS);
	}
}
