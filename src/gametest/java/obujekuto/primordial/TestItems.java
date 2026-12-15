package obujekuto.primordial;

import java.util.Arrays;
import net.minecraft.core.Holder;
import net.minecraft.core.registries.Registries;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.enchantment.Enchantment;
import obujekuto.primordial.core.config.PrimordialConfig;
import obujekuto.primordial.rarity.ModifierDefinition;

/** Gear with Primordial enchantments for tests. */
final class TestItems {
	private TestItems() {
	}

	static Holder<Enchantment> enchantment(GameTestHelper helper, String id) {
		return helper.getLevel().registryAccess().lookupOrThrow(Registries.ENCHANTMENT).getOrThrow(ResourceKey.create(Registries.ENCHANTMENT, Primordial.id(id)));
	}

	/** The item with each modifier at the rank. */
	static ItemStack enchanted(GameTestHelper helper, Item item, int rank, String... modifiers) {
		ItemStack stack = new ItemStack(item);
		Arrays.stream(modifiers).forEach(id -> stack.enchant(enchantment(helper, id), rank));
		return stack;
	}

	/** A rank past the top where a chance modifier always triggers. */
	static int certain(String id) {
		var config = PrimordialConfig.get();
		ModifierDefinition modifier = config.itemModifiers().get(id);
		int rank = 1;
		while (modifier.value(rank, config.enchanting().maxRank()) < 1) {
			rank++;
		}
		return rank;
	}
}
