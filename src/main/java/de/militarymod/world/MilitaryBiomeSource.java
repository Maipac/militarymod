package de.militarymod.world;

import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import de.militarymod.MilitaryMod;
import java.util.stream.Stream;
import net.minecraft.core.Holder;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.RegistryOps;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.level.biome.Biome;
import net.minecraft.world.level.biome.BiomeResolver;
import net.minecraft.world.level.biome.BiomeSource;
import net.minecraft.world.level.biome.Biomes;
import net.minecraft.world.level.biome.Climate;

/**
 * The biomes of the "Militärwelt" follow its map: oceans and beaches at the sea, a bare biome without monsters or plants over
 * cities and bases, and big regions of ordinary countryside in between.
 */
public class MilitaryBiomeSource extends BiomeSource {
	public static final ResourceKey<Biome> CITY = ResourceKey.create(Registries.BIOME, MilitaryMod.id("city"));

	public static final MapCodec<MilitaryBiomeSource> CODEC = RecordCodecBuilder.mapCodec(i -> i.group(
		RegistryOps.retrieveElement(CITY),
		RegistryOps.retrieveElement(Biomes.PLAINS),
		RegistryOps.retrieveElement(Biomes.MEADOW),
		RegistryOps.retrieveElement(Biomes.FLOWER_FOREST),
		RegistryOps.retrieveElement(Biomes.FOREST),
		RegistryOps.retrieveElement(Biomes.BIRCH_FOREST),
		RegistryOps.retrieveElement(Biomes.TAIGA),
		RegistryOps.retrieveElement(Biomes.SNOWY_PLAINS),
		RegistryOps.retrieveElement(Biomes.DESERT),
		RegistryOps.retrieveElement(Biomes.SAVANNA),
		RegistryOps.retrieveElement(Biomes.BEACH),
		RegistryOps.retrieveElement(Biomes.OCEAN),
		RegistryOps.retrieveElement(Biomes.DEEP_OCEAN),
		RegistryOps.retrieveElement(Biomes.SPARSE_JUNGLE)
	).apply(i, i.stable(MilitaryBiomeSource::new)));

	private final Holder<Biome> city;
	private final Holder<Biome> plains;
	private final Holder<Biome> meadow;
	private final Holder<Biome> flowers;
	private final Holder<Biome> forest;
	private final Holder<Biome> birch;
	private final Holder<Biome> taiga;
	private final Holder<Biome> snow;
	private final Holder<Biome> desert;
	private final Holder<Biome> savanna;
	private final Holder<Biome> beach;
	private final Holder<Biome> ocean;
	private final Holder<Biome> deepOcean;
	private final Holder<Biome> jungle;
	private volatile WorldLayout layout;

	private MilitaryBiomeSource(Holder.Reference<Biome> city, Holder.Reference<Biome> plains, Holder.Reference<Biome> meadow,
		Holder.Reference<Biome> flowers, Holder.Reference<Biome> forest, Holder.Reference<Biome> birch, Holder.Reference<Biome> taiga,
		Holder.Reference<Biome> snow, Holder.Reference<Biome> desert, Holder.Reference<Biome> savanna, Holder.Reference<Biome> beach,
		Holder.Reference<Biome> ocean, Holder.Reference<Biome> deepOcean, Holder.Reference<Biome> jungle) {
		this.city = city;
		this.plains = plains;
		this.meadow = meadow;
		this.flowers = flowers;
		this.forest = forest;
		this.birch = birch;
		this.taiga = taiga;
		this.snow = snow;
		this.desert = desert;
		this.savanna = savanna;
		this.beach = beach;
		this.ocean = ocean;
		this.deepOcean = deepOcean;
		this.jungle = jungle;
	}

	/** The map needs the world seed, which only the chunk generator learns. */
	void useSeed(long seed) {
		this.layout = WorldLayout.of(seed);
	}

	@Override
	protected MapCodec<? extends BiomeSource> codec() {
		return CODEC;
	}

	@Override
	protected Stream<Holder<Biome>> collectPossibleBiomes() {
		return Stream.of(city, plains, meadow, flowers, forest, birch, taiga, snow, desert, savanna, beach, ocean, deepOcean, jungle);
	}

	@Override
	public BiomeResolver createResolver(Climate.Sampler sampler) {
		return (quartX, quartY, quartZ) -> at((quartX << 2) + 2, (quartZ << 2) + 2);
	}

	private Holder<Biome> at(int x, int z) {
		WorldLayout map = layout;
		if (map == null) {
			return plains;
		}
		if (map.water(x, z)) {
			return map.depth(x, z) > 18 ? deepOcean : ocean;
		}
		if (map.beach(x, z)) {
			return beach;
		}
		Site site = map.siteAt(x, z, 8);
		if (site != null) {
			// warm and green on the holiday islands, no monsters or plants of their own everywhere else
			return site.type() == Site.Type.ISLAND && (site.variant() == Site.ISLAND_TROPICAL || site.variant() == Site.ISLAND_LIGHTHOUSE) ? jungle : city;
		}
		if (map.cityAt(x, z, 6) != null || map.baseAt(x, z, 8) != null) {
			return city;
		}
		return switch (map.countryside(x, z)) {
			case PLAINS -> plains;
			case MEADOW -> meadow;
			case FLOWERS -> flowers;
			case FOREST -> forest;
			case BIRCH -> birch;
			case TAIGA -> taiga;
			case SNOW -> snow;
			case DESERT -> desert;
			case SAVANNA -> savanna;
		};
	}
}
