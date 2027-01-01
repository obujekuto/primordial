package obujekuto.primordial;

import net.minecraft.world.level.block.PitcherCropBlock;
import net.minecraft.world.level.Level;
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
import java.util.List;
import net.minecraft.nbt.NbtOps;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.DoublePlantBlock;
import net.minecraft.world.level.block.SnowLayerBlock;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.DoubleBlockHalf;
import obujekuto.primordial.core.data.PrimordialData;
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

	@GameTest
	public void grassComesBackAfterTheSnow(GameTestHelper helper) {
		ServerLevel level = helper.getLevel();
		BlockPos grass = new BlockPos(1, 2, 1), tall = new BlockPos(1, 2, 3), dug = new BlockPos(1, 2, 5);
		LevelChunk chunk = level.getChunkAt(helper.absolutePos(grass));
		for (BlockPos plant : List.of(grass, tall, dug)) {
			helper.setBlock(plant.below(), Blocks.GRASS_BLOCK);
			level.getChunkAt(helper.absolutePos(plant)).fillBiomes((x, y, z) -> level.registryAccess().lookupOrThrow(Registries.BIOME).getOrThrow(Biomes.FOREST));
			SeasonalBiomes.convert(level.getChunkAt(helper.absolutePos(plant)), Season.WINTER);
		}
		helper.setBlock(grass, Blocks.SHORT_GRASS);
		helper.setBlock(dug, Blocks.FERN);
		DoublePlantBlock.placeAt(level, Blocks.TALL_GRASS.defaultBlockState(), helper.absolutePos(tall), 2);
		for (BlockPos plant : List.of(grass, tall, dug)) {
			SeasonalSnow.snow(level, helper.absolutePos(plant));
			helper.getBlockState(plant.below()).randomTick(level, helper.absolutePos(plant.below()), level.getRandom());
			helper.assertBlockPresent(Blocks.GRASS_BLOCK, plant.below());
		}
		helper.assertBlockProperty(grass, SnowLayerBlock.LAYERS, 2);
		helper.assertBlockProperty(tall, SnowLayerBlock.LAYERS, 3);
		helper.assertBlockPresent(Blocks.AIR, tall.above());
		// saved and loaded
		var saved = PrimordialData.BURIED_PLANTS.persistenceCodec().encodeStart(level.registryAccess().createSerializationContext(NbtOps.INSTANCE),
				chunk.getAttached(PrimordialData.BURIED_PLANTS)).getOrThrow();
		chunk.setAttached(PrimordialData.BURIED_PLANTS, PrimordialData.BURIED_PLANTS.persistenceCodec()
				.parse(level.registryAccess().createSerializationContext(NbtOps.INSTANCE), saved).getOrThrow());
		// dug out by a player, then snowed on again
		helper.setBlock(dug, Blocks.AIR);
		SeasonalSnow.snow(level, helper.absolutePos(dug));
		for (BlockPos plant : List.of(grass, tall, dug)) {
			SeasonalSnow.thaw(level, helper.absolutePos(plant));
		}
		helper.assertBlockPresent(Blocks.SHORT_GRASS, grass);
		helper.assertBlockProperty(tall, DoublePlantBlock.HALF, DoubleBlockHalf.LOWER);
		helper.assertBlockProperty(tall.above(), DoublePlantBlock.HALF, DoubleBlockHalf.UPPER);
		helper.assertBlockPresent(Blocks.AIR, dug);
		helper.assertBlockProperty(grass.below(), BlockStateProperties.SNOWY, false);
		helper.succeed();
	}

	@GameTest(skyAccess = true)
	public void unloadedChunksCatchUpWithTheSnow(GameTestHelper helper) {
		ServerLevel level = helper.getLevel();
		BlockPos plant = new BlockPos(1, 2, 1), playerSnow = new BlockPos(2, 2, 1);
		LevelChunk chunk = level.getChunkAt(helper.absolutePos(plant));
		var forest = level.registryAccess().lookupOrThrow(Registries.BIOME).getOrThrow(Biomes.FOREST);
		chunk.fillBiomes((x, y, z) -> forest);
		if (level.getChunkAt(helper.absolutePos(playerSnow)) != chunk) {
			playerSnow = plant.west();
		}
		helper.setBlock(plant.below(), Blocks.GRASS_BLOCK);
		helper.setBlock(playerSnow.below(), Blocks.STONE);
		helper.setBlock(plant, Blocks.SHORT_GRASS);
		helper.setBlock(playerSnow, Blocks.SNOW);
		SeasonalSnow.placed(level, helper.absolutePos(playerSnow), Blocks.SNOW.defaultBlockState());
		long season = PrimordialConfig.get().seasons().seasonDays() * 24000L;

		SeasonalBiomes.convert(chunk, Season.WINTER);
		SeasonalSnow.catchUp(level, chunk, 3 * season + 40000, 2 * season + 5000);
		helper.assertBlockPresent(Blocks.SHORT_GRASS, plant); // it hasn't snowed this winter
		SeasonalSnow.catchUp(level, chunk, 3 * season + 60000, 3 * season + 50000);
		helper.assertBlockPresent(Blocks.SNOW, plant);

		SeasonalBiomes.convert(chunk, Season.SUMMER);
		SeasonalSnow.catchUp(level, chunk, 5 * season + 1000, 3 * season + 50000);
		helper.assertBlockPresent(Blocks.SNOW, plant); // the season just began: it melts as in loaded chunks
		SeasonalSnow.catchUp(level, chunk, 5 * season + 20000, 3 * season + 50000);
		helper.assertBlockPresent(Blocks.SHORT_GRASS, plant);
		helper.assertBlockPresent(Blocks.SNOW, playerSnow);

		// left snowy in one winter, loaded in the next before any snow
		SeasonalBiomes.convert(chunk, Season.WINTER);
		SeasonalSnow.catchUp(level, chunk, 7 * season + 60000, 7 * season + 50000);
		helper.assertBlockPresent(Blocks.SNOW, plant);
		SeasonalSnow.catchUp(level, chunk, 11 * season + 40000, 10 * season + 5000);
		helper.assertBlockPresent(Blocks.SHORT_GRASS, plant);
		helper.succeed();
	}

	/** Moves the shared clock to winter and back within one tick, so no other test sees it. */
	@GameTest(skyAccess = true)
	public void winterStopsPitcherCropsAndOnlyOverworldBreeding(GameTestHelper helper) {
		ServerLevel level = helper.getLevel();
		var server = level.getServer();
		BlockPos crop = new BlockPos(1, 2, 1);
		helper.setBlock(crop.below(), Blocks.FARMLAND);
		helper.setBlock(crop, Blocks.PITCHER_CROP);
		int days = 0;
		while (Seasons.current(level) != Season.WINTER) {
			Seasons.skipDays(server, 1);
			days++;
		}
		for (int i = 0; i < 400; i++) {
			helper.getBlockState(crop).randomTick(level, helper.absolutePos(crop), level.getRandom());
		}
		boolean overworld = EntityTypes.HOGLIN.create(level, EntitySpawnReason.COMMAND).canFallInLove();
		boolean nether = EntityTypes.HOGLIN.create(server.getLevel(Level.NETHER), EntitySpawnReason.COMMAND).canFallInLove();
		Seasons.skipDays(server, -days);
		helper.assertBlockProperty(crop, PitcherCropBlock.AGE, 0);
		helper.assertFalse(overworld, Component.literal("no breeding in an overworld winter"));
		helper.assertTrue(nether, Component.literal("the Nether has no winter"));
		helper.succeed();
	}
}
