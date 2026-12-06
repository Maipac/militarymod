package de.militarymod.client;

import de.militarymod.MilitaryMod;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.renderer.texture.DynamicTexture;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.Identifier;
import net.minecraft.util.Mth;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.material.MapColor;
import net.minecraft.world.phys.Vec3;
import org.jspecify.annotations.Nullable;

/**
 * Ground map for the strike fighter's radar screen, drawn from the chunks the client has loaded (unloaded ground
 * stays dark). Built a few rows per tick into a buffer and uploaded when complete, then re-centred on the jet.
 */
final class RadarMap {
	static final int SIZE = 128;
	static final Identifier IMAGE = MilitaryMod.id("strike_radar_map");
	private static final int ROWS_PER_TICK = 16;
	private static final int UNKNOWN = 0xFF0A120C;

	private static @Nullable DynamicTexture texture;
	private static final int[] buffer = new int[SIZE * SIZE];
	private static final int[] lastHeight = new int[SIZE];
	/** Centre and radius of the uploaded image. */
	static double cx;
	static double cz;
	static double range;
	static boolean ready;
	private static double workCx;
	private static double workCz;
	private static double workRange;
	private static int row = -1;

	private RadarMap() {}

	static void reset() {
		ready = false;
		row = -1;
	}

	static void tick(Minecraft mc, Vec3 centre, double radius) {
		ClientLevel level = mc.level;
		if (level == null) {
			return;
		}
		if (row < 0) {
			workCx = centre.x;
			workCz = centre.z;
			workRange = radius;
			row = 0;
		}
		double step = workRange * 2.0 / SIZE;
		BlockPos.MutableBlockPos pos = new BlockPos.MutableBlockPos();
		int end = Math.min(SIZE, row + ROWS_PER_TICK);
		for (; row < end; row++) {
			int z = Mth.floor(workCz - workRange + (row + 0.5) * step);
			for (int col = 0; col < SIZE; col++) {
				int x = Mth.floor(workCx - workRange + (col + 0.5) * step);
				buffer[row * SIZE + col] = sample(level, pos, x, z, col, row == 0);
			}
		}
		if (row >= SIZE) {
			upload();
			cx = workCx;
			cz = workCz;
			range = workRange;
			ready = true;
			row = -1;
		}
	}

	private static int sample(ClientLevel level, BlockPos.MutableBlockPos pos, int x, int z, int col, boolean firstRow) {
		if (!level.hasChunk(x >> 4, z >> 4)) {
			lastHeight[col] = Integer.MIN_VALUE;
			return UNKNOWN;
		}
		int y = level.getHeight(Heightmap.Types.WORLD_SURFACE, x, z) - 1;
		MapColor color = MapColor.NONE;
		BlockState state;
		int tries = 0;
		while (y > level.getMinY() && tries++ < 8) {
			pos.set(x, y, z);
			state = level.getBlockState(pos);
			color = state.getMapColor(level, pos);
			if (color != MapColor.NONE) {
				break;
			}
			y--;
		}
		int prev = lastHeight[col];
		lastHeight[col] = y;
		if (color == MapColor.NONE) {
			return UNKNOWN;
		}
		MapColor.Brightness b = MapColor.Brightness.NORMAL;
		if (color != MapColor.WATER && !firstRow && prev != Integer.MIN_VALUE) {
			b = y > prev ? MapColor.Brightness.HIGH : y < prev ? MapColor.Brightness.LOW : MapColor.Brightness.NORMAL;
		}
		int argb = color.calculateARGBColor(b);
		// darkened and tinted green, so the contacts stand out like on a radar display
		int r = (argb >> 16 & 0xFF) * 55 / 100;
		int g = (argb >> 8 & 0xFF) * 60 / 100 + 18;
		int bl = (argb & 0xFF) * 55 / 100;
		return 0xFF000000 | Math.min(255, r) << 16 | Math.min(255, g) << 8 | Math.min(255, bl);
	}

	private static void upload() {
		if (texture == null) {
			texture = new DynamicTexture(() -> "militarymod strike radar map", SIZE, SIZE, true);
			Minecraft.getInstance().getTextureManager().register(IMAGE, texture);
		}
		for (int z = 0; z < SIZE; z++) {
			for (int x = 0; x < SIZE; x++) {
				texture.getPixels().setPixel(x, z, buffer[z * SIZE + x]);
			}
		}
		texture.upload();
	}
}
