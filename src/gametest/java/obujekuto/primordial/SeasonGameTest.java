package obujekuto.primordial;

import net.fabricmc.fabric.api.gametest.v1.GameTest;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Holder;
import net.minecraft.core.Registry;
import net.minecraft.core.registries.Registries;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.core.component.DataComponents;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.entity.npc.villager.VillagerType;
import net.minecraft.world.level.biome.Biomes;
import net.minecraft.tags.TagKey;
import net.minecraft.world.level.biome.Biome;
import net.minecraft.world.level.chunk.LevelChunk;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.network.chat.Component;
import net.minecraft.world.level.block.Blocks;
import obujekuto.primordial.core.config.PrimordialConfig;
import obujekuto.primordial.season.Season;
import obujekuto.primordial.season.SeasonalBiomes;
import obujekuto.primordial.season.SeasonalSnow;
import obujekuto.primordial.season.SeasonsConfig;
import obujekuto.primordial.season.Seasons;

/** The test world's season isn't changed here, since tests share the clock; expectations follow the current season. */
public class SeasonGameTest {
	@GameTest
	public void cropsOutdoorsFollowTheSeason(GameTestHelper helper) {
		BlockPos crop = new BlockPos(1, 2, 1);
		helper.setBlock(crop.below(), Blocks.FARMLAND);
		helper.setBlock(crop, Blocks.WHEAT);
		SeasonsConfig config = PrimordialConfig.get().seasons();
		Season season = Seasons.current(helper.getLevel());
		double expected = season == Season.WINTER ? config.winterCropGrowth() : season == Season.SPRING ? config.springCropGrowth() : 1;
		helper.assertValueEqual(Seasons.cropGrowth(helper.getLevel(), helper.absolutePos(crop)), expected, Component.literal(season.label()));
		helper.succeed();
	}

	@GameTest
	public void greenhousesGrowAllYear(GameTestHelper helper) {
		BlockPos crop = new BlockPos(1, 2, 1);
		helper.setBlock(crop.below(), Blocks.FARMLAND);
		helper.setBlock(crop, Blocks.WHEAT);
		helper.setBlock(crop.above(2), Blocks.GLASS);
		helper.setBlock(new BlockPos(3, 2, 1), Blocks.CAMPFIRE);
		helper.assertValueEqual(Seasons.cropGrowth(helper.getLevel(), helper.absolutePos(crop)), PrimordialConfig.get().seasons().springCropGrowth(),
				Component.literal("roof and heat grow at spring speed"));
		helper.succeed();
	}

	@GameTest
	public void variantsShareTheirBaseBiomeTags(GameTestHelper helper) {
		Registry<Biome> biomes = helper.getLevel().registryAccess().lookupOrThrow(Registries.BIOME);
		int variants = 0;
		for (Holder.Reference<Biome> variant : biomes.listElements().toList()) {
			Holder<Biome> base = SeasonalBiomes.base(variant);
			if (base == variant) {
				continue;
			}
			variants++;
			helper.assertValueEqual(VillagerType.byBiome(variant), VillagerType.byBiome(base), Component.literal("villagers of " + variant.getRegisteredName()));
			for (TagKey<Biome> tag : base.tags().filter(tag -> tag.location().getNamespace().equals("minecraft")).toList()) {
				helper.assertTrue(variant.is(tag), Component.literal(variant.getRegisteredName() + " is missing from #" + tag.location()));
			}
		}
		helper.assertValueEqual(variants, 60, Component.literal("variants"));
		helper.succeed();
	}

	@GameTest
	public void autumnForestsKeepTheirWolves(GameTestHelper helper) {
		ServerLevel level = helper.getLevel();
		BlockPos pos = helper.absolutePos(new BlockPos(1, 2, 1));
		LevelChunk chunk = level.getChunkAt(pos);
		Holder<Biome> before = level.getBiome(pos);
		Holder<Biome> forest = level.registryAccess().lookupOrThrow(Registries.BIOME).getOrThrow(Biomes.FOREST);
		chunk.fillBiomes((x, y, z) -> forest);
		SeasonalBiomes.convert(chunk, Season.AUTUMN);
		var wolf = EntityTypes.WOLF.spawn(level, pos, EntitySpawnReason.NATURAL);
		helper.assertValueEqual(wolf.get(DataComponents.WOLF_VARIANT).getRegisteredName(), "minecraft:woods", Component.literal("coat"));
		wolf.discard();
		chunk.fillBiomes((x, y, z) -> before);
		helper.succeed();
	}

	@GameTest
	public void chunksConvertAndConvertBack(GameTestHelper helper) {
		BlockPos pos = helper.absolutePos(new BlockPos(1, 2, 1));
		LevelChunk chunk = helper.getLevel().getChunkAt(pos);
		Holder<Biome> before = helper.getLevel().getBiome(pos);
		Holder<Biome> base = SeasonalBiomes.base(before);
		Season season = Seasons.current(helper.getLevel());
		SeasonalBiomes.convert(chunk, Season.WINTER);
		Holder<Biome> winter = helper.getLevel().getBiome(pos);
		helper.assertTrue(SeasonalBiomes.base(winter).equals(base), Component.literal("winter keeps the base biome"));
		SeasonalBiomes.convert(chunk, Season.SUMMER);
		helper.assertTrue(helper.getLevel().getBiome(pos).equals(base), Component.literal("summer is the base biome"));
		SeasonalBiomes.convert(chunk, season);
		helper.succeed();
	}

	@GameTest
	public void springMeltsOnlyNaturalSnow(GameTestHelper helper) {
		ServerLevel level = helper.getLevel();
		BlockPos natural = helper.absolutePos(new BlockPos(1, 2, 1));
		BlockPos placed = helper.absolutePos(new BlockPos(1, 2, 3));
		LevelChunk chunk = level.getChunkAt(natural);
		Holder<Biome> plains = level.registryAccess().lookupOrThrow(Registries.BIOME).getOrThrow(Biomes.PLAINS);
		// the test world's biome may not be seasonal; this column is plains for the test
		chunk.fillBiomes((x, y, z) -> plains);
		helper.setBlock(new BlockPos(1, 1, 1), Blocks.STONE);
		helper.setBlock(new BlockPos(1, 1, 3), Blocks.STONE);
		helper.setBlock(new BlockPos(1, 2, 1), Blocks.SNOW);
		helper.setBlock(new BlockPos(1, 2, 3), Blocks.SNOW);
		SeasonalSnow.placed(level, placed, Blocks.SNOW.defaultBlockState());
		SeasonalSnow.thaw(level, natural);
		SeasonalSnow.thaw(level, placed);
		helper.assertBlockPresent(Blocks.AIR, new BlockPos(1, 2, 1));
		helper.assertBlockPresent(Blocks.SNOW, new BlockPos(1, 2, 3));
		helper.succeed();
	}
	@GameTest
	public void onlySeasonalBiomesOfAMixedChunkConvert(GameTestHelper helper) {
		ServerLevel level = helper.getLevel();
		BlockPos pos = helper.absolutePos(new BlockPos(1, 2, 1));
		LevelChunk chunk = level.getChunkAt(pos);
		Holder<Biome> before = level.getBiome(pos);
		Registry<Biome> biomes = level.registryAccess().lookupOrThrow(Registries.BIOME);
		Holder<Biome> forest = biomes.getOrThrow(Biomes.FOREST);
		Holder<Biome> desert = biomes.getOrThrow(Biomes.DESERT);
		int x0 = chunk.getPos().getMinBlockX();
		int z0 = chunk.getPos().getMinBlockZ();
		chunk.fillBiomes((x, y, z) -> x - x0 < 5 ? desert : forest);
		helper.assertTrue(SeasonalBiomes.convert(chunk, Season.AUTUMN), Component.literal("a chunk with forest changes"));
		for (int x = 0; x < 16; x++) {
			String expected = x < 5 ? "minecraft:desert" : "primordial:forest_autumn";
			helper.assertValueEqual(chunk.getBiome(x0 + x, pos.getY(), z0 + 3).getRegisteredName(), expected, Component.literal("biome at x " + x));
		}
		chunk.fillBiomes((x, y, z) -> desert);
		helper.assertFalse(SeasonalBiomes.convert(chunk, Season.WINTER), Component.literal("a desert chunk doesn't change"));
		chunk.fillBiomes((x, y, z) -> before);
		helper.succeed();
	}
}
