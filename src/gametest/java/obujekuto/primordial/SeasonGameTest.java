package obujekuto.primordial;

import net.fabricmc.fabric.api.gametest.v1.GameTest;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.network.chat.Component;
import net.minecraft.world.level.block.Blocks;
import obujekuto.primordial.core.config.PrimordialConfig;
import obujekuto.primordial.season.Season;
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
}
