package obujekuto.primordial;

import obujekuto.primordial.loot.NuggetEconomy;
import obujekuto.primordial.core.config.ConfigLoader;
import java.nio.file.Path;
import java.nio.file.Files;
import java.io.IOException;
import java.util.List;
import java.util.Optional;
import net.minecraft.core.Holder;
import net.minecraft.core.registries.Registries;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.enchantment.Enchantment;
import net.minecraft.world.item.enchantment.EnchantmentHelper;
import net.minecraft.world.item.enchantment.EnchantmentInstance;
import net.minecraft.world.item.trading.ItemCost;
import net.minecraft.world.item.trading.MerchantOffer;
import obujekuto.primordial.loot.Trades;
import net.fabricmc.fabric.api.gametest.v1.GameTest;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.entity.animal.golem.IronGolem;
import net.minecraft.world.entity.monster.zombie.Zombie;
import net.minecraft.world.level.GameType;
import net.minecraft.world.item.Items;
import obujekuto.primordial.core.config.PrimordialConfig;
import obujekuto.primordial.core.data.MobData;
import obujekuto.primordial.mob.MobRarity;
import obujekuto.primordial.loot.KillRules;
import obujekuto.primordial.rarity.Rarity;
import obujekuto.primordial.item.VanillaRanks;

public class LootGameTest {
	private static Zombie zombie(GameTestHelper helper) {
		Zombie zombie = helper.spawn(EntityTypes.ZOMBIE, new BlockPos(1, 2, 1));
		MobRarity.assign(zombie, MobData.COMMON);
		zombie.setHealth(zombie.getMaxHealth());
		return zombie;
	}

	private static ServerPlayer player(GameTestHelper helper) {
		ServerPlayer player = helper.makeMockServerPlayerInLevel();
		player.setGameMode(GameType.SURVIVAL);
		return player;
	}

	@GameTest
	public void playerKillsNearbyTireTheArea(GameTestHelper helper) {
		ServerPlayer player = player(helper);
		Zombie probe = zombie(helper);
		double before = KillRules.fatigueMultiplier(probe);
		for (int i = 0; i < 4; i++) {
			zombie(helper).hurtServer(helper.getLevel(), player.damageSources().playerAttack(player), 1000);
		}
		double perKill = PrimordialConfig.get().loot().fatiguePerKill();
		helper.assertTrue(KillRules.fatigueMultiplier(probe) <= before - 4 * perKill + 1e-9,
				Component.literal("multiplier " + before + " → " + KillRules.fatigueMultiplier(probe)));
		helper.succeed();
	}

	@GameTest
	public void otherDeathsDontTireTheArea(GameTestHelper helper) {
		Zombie probe = zombie(helper);
		double before = KillRules.fatigueMultiplier(probe);
		IronGolem golem = helper.spawn(EntityTypes.IRON_GOLEM, new BlockPos(3, 2, 3));
		for (int i = 0; i < 4; i++) {
			zombie(helper).kill(helper.getLevel());
			zombie(helper).hurtServer(helper.getLevel(), helper.getLevel().damageSources().mobAttack(golem), 1000);
		}
		helper.assertTrue(KillRules.fatigueMultiplier(probe) >= before - 1e-9,
				Component.literal("multiplier " + before + " → " + KillRules.fatigueMultiplier(probe)));
		helper.succeed();
	}

	@GameTest
	public void legendaryMobsAlwaysDropTreasure(GameTestHelper helper) {
		ServerPlayer player = player(helper);
		Zombie zombie = zombie(helper);
		MobRarity.assign(zombie, new MobData(Rarity.LEGENDARY, List.of()));
		zombie.hurtServer(helper.getLevel(), player.damageSources().playerAttack(player), 100000);
		helper.runAfterDelay(1, () -> {
			var books = helper.getEntities(EntityTypes.ITEM).stream().map(item -> item.getItem()).filter(stack -> stack.is(Items.ENCHANTED_BOOK)).toList();
			helper.assertValueEqual(books.size(), 1, Component.literal("a Legendary always drops a book"));
			int maxRank = PrimordialConfig.get().enchanting().maxRank();
			helper.assertTrue(books.getFirst().get(net.minecraft.core.component.DataComponents.STORED_ENCHANTMENTS).entrySet().stream()
					.anyMatch(entry -> entry.getIntValue() == maxRank), Component.literal("with a rank X enchantment"));
			helper.succeed();
		});
	}

	@GameTest
	public void commonMobsDropNoTreasure(GameTestHelper helper) {
		ServerPlayer player = player(helper);
		zombie(helper).hurtServer(helper.getLevel(), player.damageSources().playerAttack(player), 100000);
		helper.runAfterDelay(1, () -> {
			helper.assertTrue(helper.getEntities(EntityTypes.ITEM).stream().noneMatch(item -> item.getItem().is(Items.ENCHANTED_BOOK)),
					Component.literal("no book"));
			helper.succeed();
		});
	}

	@GameTest
	public void killXpDropsAsOrbs(GameTestHelper helper) {
		ServerPlayer player = player(helper);
		zombie(helper).hurtServer(helper.getLevel(), player.damageSources().playerAttack(player), 100000);
		helper.runAfterDelay(1, () -> {
			helper.assertFalse(helper.getEntities(EntityTypes.EXPERIENCE_ORB).isEmpty(), Component.literal("orbs anyone can pick up"));
			helper.succeed();
		});
	}

	@GameTest
	public void mobsNobodyHurtDropNoBook(GameTestHelper helper) {
		Zombie zombie = zombie(helper);
		MobRarity.assign(zombie, new MobData(Rarity.LEGENDARY, List.of()));
		zombie.kill(helper.getLevel());
		helper.runAfterDelay(1, () -> {
			helper.assertTrue(helper.getEntities(EntityTypes.ITEM).stream().noneMatch(item -> item.getItem().is(Items.ENCHANTED_BOOK)),
					Component.literal("no book without a player"));
			helper.succeed();
		});
	}

	private static MerchantOffer bookOffer(Holder<Enchantment> enchantment, int rank) {
		ItemStack book = EnchantmentHelper.createBook(new EnchantmentInstance(enchantment, rank));
		return new MerchantOffer(new ItemCost(Items.EMERALD, 64), Optional.of(new ItemCost(Items.BOOK)), book, 12, 1, 0.2f);
	}

	@GameTest
	public void tradedBooksStopAtTradeRank(GameTestHelper helper) {
		Holder<Enchantment> sharpness = helper.getLevel().registryAccess().lookupOrThrow(Registries.ENCHANTMENT).getOrThrow(VanillaRanks.SHARPNESS);
		MerchantOffer vanilla = Trades.cap(bookOffer(sharpness, 10));
		helper.assertValueEqual(EnchantmentHelper.getEnchantmentsForCrafting(vanilla.getResult()).getLevel(sharpness), PrimordialConfig.get().enchanting().tradeRank(), Component.literal("Sharpness"));
		Holder<Enchantment> reinforced = TestItems.enchantment(helper, "reinforced");
		int top = Math.min(reinforced.value().getMaxLevel(), PrimordialConfig.get().enchanting().tradeRank());
		MerchantOffer primordial = Trades.cap(bookOffer(reinforced, reinforced.value().getMaxLevel()));
		helper.assertValueEqual(EnchantmentHelper.getEnchantmentsForCrafting(primordial.getResult()).getLevel(reinforced), top, Component.literal("Primordial rank"));
		helper.assertTrue(primordial.getItemCostA().count() <= 2 + 4 + 13 * top, Component.literal("price follows the rank: " + primordial.getItemCostA().count()));
		helper.succeed();
	}

	/** Turns the loot system off and back on within one tick, so no other test sees it. */
	@GameTest
	public void nuggetPricesNeedTheLootSystem(GameTestHelper helper) throws IOException {
		MerchantOffer diamond = new MerchantOffer(new ItemCost(Items.DIAMOND), new ItemStack(Items.EMERALD), 12, 10, 0.05f);
		helper.assertTrue(NuggetEconomy.adjust(diamond) != diamond, Component.literal("diamond nuggets wanted with loot on"));
		Path dir = Files.createTempDirectory("primordial-loot-off");
		Files.writeString(dir.resolve("primordial.json"), "{\"systems\": {\"loot\": false}}");
		try {
			ConfigLoader.load(dir);
			helper.assertTrue(NuggetEconomy.adjust(diamond) == diamond, Component.literal("diamonds wanted with loot off"));
		} finally {
			ConfigLoader.load(Primordial.configDir());
		}
		helper.succeed();
	}
}
