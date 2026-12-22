package obujekuto.primordial.item;

import java.util.List;
import net.minecraft.ChatFormatting;
import net.minecraft.core.component.DataComponentType;
import net.minecraft.core.component.DataComponents;
import net.minecraft.network.chat.Component;
import net.fabricmc.fabric.api.event.player.UseBlockCallback;
import net.fabricmc.fabric.api.event.player.UseEntityCallback;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.animal.armadillo.Armadillo;
import net.minecraft.world.entity.animal.golem.CopperGolem;
import net.minecraft.world.entity.monster.Creeper;
import net.minecraft.world.entity.monster.cubemob.SulfurCube;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.BeehiveBlock;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.CandleCakeBlock;
import net.minecraft.world.level.block.CopperGolemStatueBlock;
import net.minecraft.world.level.block.PumpkinBlock;
import net.minecraft.world.level.block.TntBlock;
import net.minecraft.world.item.component.ItemLore;
import obujekuto.primordial.core.data.ItemData;

/**
 * Items at 0 durability stay as Broken items instead of disappearing. Broken items get a red [Broken] name tag
 * and a lore line, lose the components that make them work (so vanilla clients mine with them like a bare hand and
 * can't block or till), do nothing on a right-click, and give no attributes or enchantment effects. Everything is restored when the item is repaired above 0.
 */
public final class BrokenItems {
	static final Component TAG = Component.literal("[Broken] ").withStyle(ChatFormatting.RED);
	static final Component LORE = Component.literal("Repair to use").withStyle(style -> style.withColor(ChatFormatting.RED).withItalic(false));

	/** Components a Broken item loses; they come back from the item's defaults on repair. */
	private static final List<DataComponentType<?>> DISABLED = List.of(DataComponents.TOOL, DataComponents.BLOCKS_ATTACKS,
			DataComponents.BLOCK_TRANSFORMER, DataComponents.DISPENSE_BEHAVIOR);

	private BrokenItems() {
	}

	/** Blocks and mobs that look at the item clicking them, instead of the item being used on them (see ItemStackMixin). */
	public static void register() {
		UseBlockCallback.EVENT.register((player, level, hand, hit) -> {
			Block block = level.getBlockState(hit.getBlockPos()).getBlock();
			return player.getItemInHand(hand).isBroken() && (block instanceof BeehiveBlock || block instanceof PumpkinBlock || block instanceof TntBlock
					|| block instanceof CandleCakeBlock || block instanceof CopperGolemStatueBlock) ? InteractionResult.FAIL : InteractionResult.PASS;
		});
		UseEntityCallback.EVENT.register((player, level, hand, entity, hit) -> {
			ItemStack stack = player.getItemInHand(hand);
			// shears also cut leads and saddles off any mob
			return stack.isBroken() && (stack.is(Items.SHEARS) || entity instanceof Creeper || entity instanceof Armadillo
					|| entity instanceof CopperGolem || entity instanceof SulfurCube) ? InteractionResult.FAIL : InteractionResult.PASS;
		});
	}

	/** Brings the stack's Broken decorations in line with its durability. Called whenever its damage changes. */
	public static void update(ItemStack stack) {
		ItemData data = ItemData.get(stack).orElse(ItemData.DEFAULT);
		boolean broken = stack.isBroken();
		if (broken == data.broken()) {
			return;
		}
		ItemLore lore = stack.getOrDefault(DataComponents.LORE, ItemLore.EMPTY);
		if (broken) {
			Component name = stack.get(DataComponents.CUSTOM_NAME);
			if (name != null) {
				stack.set(DataComponents.CUSTOM_NAME, Component.empty().append(TAG).append(name));
			} else {
				stack.set(DataComponents.ITEM_NAME, Component.empty().append(TAG).append(stack.getItemName()));
			}
			stack.set(DataComponents.LORE, lore.withLineAdded(LORE));
			DISABLED.forEach(stack::remove);
			ItemData.set(stack, data.withBroken(true));
			return;
		}
		Component name = stack.get(DataComponents.CUSTOM_NAME);
		if (name != null && name.getSiblings().size() == 2 && name.getSiblings().getFirst().equals(TAG)) {
			stack.set(DataComponents.CUSTOM_NAME, name.getSiblings().get(1));
		}
		stack.set(DataComponents.ITEM_NAME, stack.getPrototype().get(DataComponents.ITEM_NAME));
		List<Component> lines = lore.lines().stream().filter(line -> !line.equals(LORE)).toList();
		stack.set(DataComponents.LORE, lines.isEmpty() ? stack.getPrototype().get(DataComponents.LORE) : new ItemLore(lines));
		DISABLED.forEach(type -> restore(stack, type));
		ItemData repaired = data.withBroken(false);
		if (repaired.equals(ItemData.DEFAULT)) {
			ItemData.remove(stack);
		} else {
			ItemData.set(stack, repaired);
		}
		if (ItemModifiers.type(stack) != null) {
			ItemModifiers.draw(stack);
		}
	}

	private static <T> void restore(ItemStack stack, DataComponentType<T> type) {
		stack.set(type, stack.getPrototype().get(type));
	}
}
