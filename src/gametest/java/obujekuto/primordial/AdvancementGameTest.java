package obujekuto.primordial;

import net.fabricmc.fabric.api.gametest.v1.GameTest;
import net.minecraft.advancements.AdvancementHolder;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.network.chat.Component;
import net.minecraft.server.ServerAdvancementManager;
import net.minecraft.server.level.ServerPlayer;
import obujekuto.primordial.advancement.Advancements;

public class AdvancementGameTest {
	@GameTest
	public void allTabsLoad(GameTestHelper helper) {
		ServerAdvancementManager manager = helper.getLevel().getServer().getAdvancements();
		long count = manager.getAllAdvancements().stream().filter(holder -> holder.id().getNamespace().equals(Primordial.MOD_ID)
				&& !holder.id().getPath().startsWith("recipes/")).count();
		helper.assertValueEqual(count, 38L, Component.literal("advancements"));
		helper.succeed();
	}

	@GameTest
	public void grantingFromCodeAlsoShowsTheTab(GameTestHelper helper) {
		ServerPlayer player = helper.makeMockServerPlayerInLevel();
		ServerAdvancementManager manager = helper.getLevel().getServer().getAdvancements();
		Advancements.grant(player, "treasure/book");
		helper.assertTrue(player.getAdvancements().getOrStartProgress(manager.get(Primordial.id("treasure/book"))).isDone(), Component.literal("granted"));
		helper.assertTrue(player.getAdvancements().getOrStartProgress(manager.get(Primordial.id("treasure/root"))).isDone(), Component.literal("tab root"));
		for (String season : new String[] {"spring", "summer", "autumn"}) {
			Advancements.grant(player, "survival/full_year", season);
		}
		AdvancementHolder fullYear = manager.get(Primordial.id("survival/full_year"));
		helper.assertFalse(player.getAdvancements().getOrStartProgress(fullYear).isDone(), Component.literal("three seasons"));
		Advancements.grant(player, "survival/full_year", "winter");
		helper.assertTrue(player.getAdvancements().getOrStartProgress(fullYear).isDone(), Component.literal("all four"));
		helper.succeed();
	}
}
