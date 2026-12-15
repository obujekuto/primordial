package obujekuto.primordial;

import java.util.concurrent.ThreadLocalRandom;
import net.fabricmc.fabric.api.gametest.v1.GameTest;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import obujekuto.primordial.core.data.ItemData;
import obujekuto.primordial.item.ItemModifiers;
import obujekuto.primordial.loot.ModifiedGear;
import obujekuto.primordial.loot.Shard;
import obujekuto.primordial.loot.ShardItems;
import obujekuto.primordial.rarity.Rarity;

public class LootItemGameTest {
	@GameTest
	public void modifiedGearMatchesItsLevel(GameTestHelper helper) {
		for (int i = 0; i < 200; i++) {
			ItemStack low = ModifiedGear.create(5, helper.getLevel().registryAccess(), ThreadLocalRandom.current());
			String id = BuiltInRegistries.ITEM.getKey(low.getItem()).getPath();
			helper.assertFalse(id.startsWith("diamond") || id.startsWith("netherite") || id.startsWith("iron") || id.equals("elytra"),
					Component.literal("level 5 gave " + id));
			ItemData data = ItemData.get(low).orElseThrow();
			helper.assertTrue(data.rarity() != Rarity.COMMON && data.itemLevel() == 5 && ItemModifiers.type(low) != null,
					Component.literal("level 5 " + id + " " + data));
			helper.assertTrue(low.getEnchantments().entrySet().stream().allMatch(e -> e.getIntValue() <= Math.max(1, Math.ceil(e.getKey().value().getMaxLevel() * 5.0 / 80))),
					Component.literal("level 5 ranks stay low: " + low.getEnchantments()));

			ItemStack high = ModifiedGear.create(75, helper.getLevel().registryAccess(), ThreadLocalRandom.current());
			String highId = BuiltInRegistries.ITEM.getKey(high.getItem()).getPath();
			helper.assertFalse(highId.startsWith("iron") || highId.startsWith("leather") || highId.startsWith("wooden"),
					Component.literal("level 75 gave " + highId));
		}
		helper.succeed();
	}

	@GameTest
	public void shardsAreMarkedLookAlikes(GameTestHelper helper) {
		ItemStack shard = ShardItems.shard(Shard.TIDES, 1);
		helper.assertTrue(shard.is(Items.PRISMARINE_SHARD), Component.literal("looks like a prismarine shard"));
		helper.assertValueEqual(ShardItems.ofShard(shard).orElseThrow(), Shard.TIDES, Component.literal("is a shard"));
		helper.assertTrue(ShardItems.ofFragment(shard).isEmpty(), Component.literal("not a fragment"));
		helper.assertValueEqual(ShardItems.ofFragment(ShardItems.fragment(Shard.ECHOES, 3)).orElseThrow(), Shard.ECHOES, Component.literal("fragment"));
		helper.assertTrue(ShardItems.ofShard(new ItemStack(Items.PRISMARINE_SHARD)).isEmpty(), Component.literal("vanilla shard isn't one"));
		helper.assertValueEqual(shard.getHoverName().getString(), "Shard of Tides", Component.literal("name"));
		helper.succeed();
	}
}
