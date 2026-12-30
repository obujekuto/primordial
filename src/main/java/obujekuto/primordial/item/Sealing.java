package obujekuto.primordial.item;

import net.minecraft.ChatFormatting;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.enchantment.Enchantment;
import obujekuto.primordial.Primordial;
import obujekuto.primordial.core.config.PrimordialConfig;

/** Curse of Sealing: the item never gains another enchantment. It comes on gear from smiths, mobs and chests. */
public final class Sealing {
	public static final ResourceKey<Enchantment> CURSE = ResourceKey.create(Registries.ENCHANTMENT, Primordial.id("sealing_curse"));
	static final Component LORE = Component.literal("Can't gain enchantments").withStyle(style -> style.withColor(ChatFormatting.RED).withItalic(false));

	private Sealing() {
	}

	public static boolean isSealed(ItemStack stack) {
		return ItemModifiers.enchantments(stack).keySet().stream().anyMatch(enchantment -> enchantment.is(CURSE));
	}

	public static void seal(ItemStack stack, HolderLookup.Provider registries) {
		stack.enchant(registries.lookupOrThrow(Registries.ENCHANTMENT).getOrThrow(CURSE), 1);
		ItemModifiers.draw(stack);
	}

	/** Seals most enchanted gear a mob drops. {@code preserved} gear is what it picked up, which stays as it was. */
	public static void sealDrop(Mob mob, ItemStack gear, boolean preserved) {
		if (!preserved && gear.isEnchanted() && mob.getRandom().nextDouble() < PrimordialConfig.get().loot().mobSealedChance()) {
			VanillaRanks.convert(gear, mob.registryAccess());
			seal(gear, mob.registryAccess());
		}
	}
}
