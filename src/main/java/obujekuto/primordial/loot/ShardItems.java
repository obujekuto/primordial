package obujekuto.primordial.loot;

import java.util.List;
import java.util.Optional;
import net.minecraft.ChatFormatting;
import net.minecraft.core.component.DataComponents;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.component.ItemLore;
import obujekuto.primordial.core.config.PrimordialConfig;
import obujekuto.primordial.core.data.ItemData;
import obujekuto.primordial.rarity.Rarity;

/**
 * Shard and fragment items: the shard's look-alike vanilla item marked in its Primordial data, with a name, rarity
 * color and one lore line. Shards glint, fragments don't. Vanilla shards are never shards.
 */
public final class ShardItems {
	private static final String FRAGMENT = "_fragment";

	private ShardItems() {
	}

	public static ItemStack shard(Shard shard, int count) {
		ItemStack stack = stack(shard, count, "Shard of " + shard.title(), shard.id(), shard.effect());
		stack.set(DataComponents.ENCHANTMENT_GLINT_OVERRIDE, true);
		stack.set(DataComponents.LORE, stack.get(DataComponents.LORE).withLineAdded(
				Component.literal("Use in a Smithing Table").withStyle(style -> style.withItalic(false).withColor(ChatFormatting.DARK_GRAY))));
		return stack;
	}

	public static ItemStack fragment(Shard shard, int count) {
		int perShard = PrimordialConfig.get().loot().shard(shard).fragmentsPerShard();
		return stack(shard, count, shard.title() + " Fragment", shard.id() + FRAGMENT, perShard + " make a Shard of " + shard.title());
	}

	/** The shard the stack is, if it is one (not a fragment). */
	public static Optional<Shard> ofShard(ItemStack stack) {
		return marker(stack).flatMap(Shard::byId);
	}

	/** The shard the stack is a fragment of, if it is one. */
	public static Optional<Shard> ofFragment(ItemStack stack) {
		return marker(stack).filter(id -> id.endsWith(FRAGMENT)).flatMap(id -> Shard.byId(id.substring(0, id.length() - FRAGMENT.length())));
	}

	private static ItemStack stack(Shard shard, int count, String name, String marker, String lore) {
		Item looksLike = switch (shard) {
			case TIDES -> Items.PRISMARINE_SHARD;
			case RESONANCE -> Items.AMETHYST_SHARD;
			case ECHOES -> Items.ECHO_SHARD;
		};
		ItemStack stack = new ItemStack(looksLike, count);
		stack.set(DataComponents.ITEM_NAME, Component.literal(name));
		stack.set(DataComponents.RARITY, net.minecraft.world.item.Rarity.valueOf(shard.usedOn().name()));
		stack.set(DataComponents.LORE, new ItemLore(List.of(Component.literal(lore).withStyle(style -> style.withItalic(false).withColor(ChatFormatting.GRAY)))));
		ItemData.set(stack, new ItemData(Rarity.COMMON, 0, false, Optional.of(marker)));
		return stack;
	}

	private static Optional<String> marker(ItemStack stack) {
		return stack.isEmpty() ? Optional.empty() : ItemData.get(stack).flatMap(ItemData::shard);
	}
}
