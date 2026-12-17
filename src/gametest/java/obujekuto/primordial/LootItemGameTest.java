package obujekuto.primordial;

import java.util.concurrent.ThreadLocalRandom;
import net.fabricmc.fabric.api.gametest.v1.GameTest;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.ItemStack;
import java.util.List;
import net.minecraft.core.component.DataComponents;
import obujekuto.primordial.core.data.ItemData;
import obujekuto.primordial.item.ItemModifiers;
import obujekuto.primordial.loot.ModifiedGear;
import obujekuto.primordial.rarity.Rarity;

public class LootItemGameTest {
	@GameTest
	public void lootMatchesItsRarity(GameTestHelper helper) {
		var registries = helper.getLevel().registryAccess();
		var random = ThreadLocalRandom.current();
		for (int i = 0; i < 50; i++) {
			for (Rarity rarity : List.of(Rarity.UNCOMMON, Rarity.RARE, Rarity.EPIC, Rarity.LEGENDARY)) {
				ItemStack book = ModifiedGear.book(rarity, registries, random);
				helper.assertValueEqual(ItemData.get(book).orElseThrow().rarity(), rarity, Component.literal("book " + book.get(DataComponents.STORED_ENCHANTMENTS)));
				helper.assertTrue(ItemModifiers.enchantmentCount(book) <= 10, Component.literal("at most 10 enchantments"));

				ItemStack gear = ModifiedGear.gear(rarity, registries, random);
				String id = BuiltInRegistries.ITEM.getKey(gear.getItem()).getPath();
				helper.assertTrue(ItemModifiers.type(gear) != null && ItemData.get(gear).orElseThrow().rarity().compareTo(rarity) <= 0,
						Component.literal(rarity + " " + id + " " + gear.getEnchantments()));
				if (rarity == Rarity.UNCOMMON) {
					helper.assertFalse(id.startsWith("diamond") || id.startsWith("netherite") || id.startsWith("iron") || id.equals("elytra"),
							Component.literal("Uncommon gave " + id));
				}
			}
		}
		helper.succeed();
	}
}
