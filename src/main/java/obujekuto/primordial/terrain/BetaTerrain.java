package obujekuto.primordial.terrain;

import com.mojang.serialization.Codec;
import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import net.minecraft.core.HolderSet;
import net.minecraft.core.Registry;
import net.minecraft.core.RegistryAccess;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.data.worldgen.Carvers;
import net.minecraft.resources.ResourceKey;
import net.minecraft.util.datafix.DataFixTypes;
import net.minecraft.world.level.chunk.ChunkGenerator;
import net.minecraft.world.level.dimension.LevelStem;
import net.minecraft.world.level.levelgen.NoiseBasedChunkGenerator;
import net.minecraft.world.level.levelgen.NoiseGeneratorSettings;
import net.minecraft.world.level.levelgen.carver.WorldCarver;
import net.minecraft.world.level.levelgen.densityfunction.DensityFunction;
import net.minecraft.world.level.saveddata.SavedData;
import net.minecraft.world.level.saveddata.SavedDataType;
import net.minecraft.world.level.storage.SavedDataStorage;
import obujekuto.primordial.Primordial;
import obujekuto.primordial.core.config.PrimordialConfig;

/**
 * Beta 1.7.3 hills and caves above Y 0 in the Overworld. The world's own files keep saying vanilla terrain, so a world still
 * opens without the mod.
 */
public final class BetaTerrain {
	public static final ResourceKey<NoiseGeneratorSettings> SETTINGS = ResourceKey.create(Registries.NOISE_SETTINGS, Primordial.id("beta_overworld"));
	private static final ResourceKey<WorldCarver> CAVE = ResourceKey.create(Registries.CARVER, Primordial.id("beta_cave"));

	/** What a world remembers about its terrain. */
	private static final class History extends SavedData {
		static final Codec<History> CODEC = RecordCodecBuilder.create(instance -> instance.group(
				Codec.BOOL.fieldOf("older_than_mod").forGetter(history -> history.olderThanMod),
				Codec.BOOL.fieldOf("beta").forGetter(history -> history.beta)
		).apply(instance, History::new));
		static final SavedDataType<History> TYPE = new SavedDataType<>(Primordial.id("terrain"), () -> new History(false, false), CODEC, DataFixTypes.LEVEL);

		final boolean olderThanMod;
		boolean beta;

		History(boolean olderThanMod, boolean beta) {
			this.olderThanMod = olderThanMod;
			this.beta = beta;
		}
	}

	public static void register() {
		register("beta_land", BetaLand.CODEC);
		register("surface_height", SurfaceHeight.CODEC);
		register("sea_size", SeaSize.CODEC);
		register("deep_sea", DeepSea.CODEC);
		register("mushroom_island", MushroomIsland.CODEC);
		register("biome_shape", BiomeShape.CODEC);
	}

	private static void register(String name, MapCodec<? extends DensityFunction> codec) {
		Registry.register(BuiltInRegistries.DENSITY_FUNCTION_TYPE, Primordial.id(name), codec);
	}

	/** The Overworld to load: Beta's, unless the setting is off, the world is older than the mod, or it isn't of the default type. */
	public static LevelStem overworld(LevelStem overworld, RegistryAccess registries, SavedDataStorage storage, boolean newWorld) {
		if (!(overworld.generator() instanceof NoiseBasedChunkGenerator generator) || !generator.stable(NoiseGeneratorSettings.OVERWORLD)) {
			return overworld;
		}
		boolean wanted = PrimordialConfig.get().world().betaTerrain();
		History history = storage.get(History.TYPE);
		if (history == null) {
			history = new History(!newWorld, newWorld && wanted);
			storage.set(History.TYPE, history);
		}
		if (history.olderThanMod) {
			return overworld;
		}
		if (history.beta != wanted) {
			Primordial.LOGGER.warn("Beta terrain is now {}. New chunks will not line up with the old ones.", wanted ? "on" : "off");
			history.beta = wanted;
			history.setDirty();
		}
		return wanted ? new LevelStem(overworld.type(), generator(generator, registries)) : overworld;
	}

	public static NoiseBasedChunkGenerator generator(NoiseBasedChunkGenerator vanilla, RegistryAccess registries) {
		var beta = new NoiseBasedChunkGenerator(vanilla.getBiomeSource(), registries.getOrThrow(SETTINGS));
		((CarverOverride) (Object) beta).primordial$setCarvers(HolderSet.direct(
				registries.getOrThrow(CAVE), registries.getOrThrow(Carvers.CAVE_EXTRA_UNDERGROUND), registries.getOrThrow(Carvers.CANYON)));
		return beta;
	}

	public static boolean isBeta(ChunkGenerator generator) {
		return generator instanceof NoiseBasedChunkGenerator noise && noise.stable(SETTINGS);
	}

	/** A generator whose caves don't come from its biomes. */
	public interface CarverOverride {
		void primordial$setCarvers(HolderSet<WorldCarver> carvers);
	}

	private BetaTerrain() {
	}
}
