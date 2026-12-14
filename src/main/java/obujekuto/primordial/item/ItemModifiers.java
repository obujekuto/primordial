package obujekuto.primordial.item;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import net.minecraft.ChatFormatting;
import net.minecraft.core.Holder;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.tags.TagKey;
import net.minecraft.world.entity.EquipmentSlotGroup;
import net.minecraft.world.entity.ai.attributes.Attribute;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.AttributeModifier.Operation;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.component.ItemAttributeModifiers;
import net.minecraft.world.item.component.ItemLore;
import net.minecraft.world.item.equipment.Equippable;
import obujekuto.primordial.Primordial;
import obujekuto.primordial.core.config.PrimordialConfig;
import obujekuto.primordial.core.data.ItemData;
import obujekuto.primordial.rarity.ModifierDefinition;
import obujekuto.primordial.rarity.ModifierRoll;
import obujekuto.primordial.rarity.ModifierRolls;
import obujekuto.primordial.rarity.Rarity;

/**
 * Rolling item modifiers and writing them onto items. Modifiers with a vanilla attribute become attribute
 * modifiers, which vanilla clients show in the tooltip; the rest are listed in the lore and handled in code.
 */
public final class ItemModifiers {
	private static final List<String> TYPES = ModifierDefinition.ITEM_TYPES;
	private static final List<TagKey<Item>> TYPE_TAGS = TYPES.stream()
			.map(type -> TagKey.create(Registries.ITEM, Primordial.id("modifier_types/" + type))).toList();

	private record AttributeEffect(Holder<Attribute> attribute, Operation operation, double sign) {
	}

	/** Modifiers backed by a vanilla attribute. Every other modifier is custom (lore plus code). */
	private static final Map<String, AttributeEffect> ATTRIBUTES = Map.ofEntries(
			Map.entry("heavy", new AttributeEffect(Attributes.ATTACK_KNOCKBACK, Operation.ADD_VALUE, 1)),
			Map.entry("long_reach", new AttributeEffect(Attributes.ENTITY_INTERACTION_RANGE, Operation.ADD_VALUE, 1)),
			Map.entry("sharp", new AttributeEffect(Attributes.ATTACK_DAMAGE, Operation.ADD_VALUE, 1)),
			Map.entry("swift_strike", new AttributeEffect(Attributes.ATTACK_SPEED, Operation.ADD_MULTIPLIED_BASE, 1)),
			Map.entry("fireproof", new AttributeEffect(Attributes.BURNING_TIME, Operation.ADD_MULTIPLIED_BASE, -1)),
			Map.entry("reinforced", new AttributeEffect(Attributes.ARMOR, Operation.ADD_VALUE, 1)),
			Map.entry("steadfast", new AttributeEffect(Attributes.KNOCKBACK_RESISTANCE, Operation.ADD_VALUE, 1)),
			Map.entry("tough", new AttributeEffect(Attributes.ARMOR_TOUGHNESS, Operation.ADD_VALUE, 1)),
			Map.entry("vital", new AttributeEffect(Attributes.MAX_HEALTH, Operation.ADD_VALUE, 1)),
			Map.entry("cushioned", new AttributeEffect(Attributes.SAFE_FALL_DISTANCE, Operation.ADD_VALUE, 1)),
			Map.entry("swimmer", new AttributeEffect(Attributes.WATER_MOVEMENT_EFFICIENCY, Operation.ADD_VALUE, 1)),
			Map.entry("fleet", new AttributeEffect(Attributes.MOVEMENT_SPEED, Operation.ADD_MULTIPLIED_BASE, 1)),
			Map.entry("sneaky", new AttributeEffect(Attributes.SNEAKING_SPEED, Operation.ADD_MULTIPLIED_BASE, 1)),
			Map.entry("springy", new AttributeEffect(Attributes.JUMP_STRENGTH, Operation.ADD_MULTIPLIED_BASE, 1)),
			Map.entry("stepping", new AttributeEffect(Attributes.STEP_HEIGHT, Operation.ADD_VALUE, 1)),
			Map.entry("efficient", new AttributeEffect(Attributes.MINING_EFFICIENCY, Operation.ADD_VALUE, 1)),
			Map.entry("breathing", new AttributeEffect(Attributes.OXYGEN_BONUS, Operation.ADD_VALUE, 1)),
			Map.entry("far_reach", new AttributeEffect(Attributes.BLOCK_INTERACTION_RANGE, Operation.ADD_VALUE, 1)),
			Map.entry("lucky", new AttributeEffect(Attributes.LUCK, Operation.ADD_VALUE, 1)));

	private ItemModifiers() {
	}

	/** The stack's modifier item type, or null when no modifier can roll on it. */
	public static String type(ItemStack stack) {
		for (int i = 0; i < TYPES.size(); i++) {
			if (stack.is(TYPE_TAGS.get(i))) {
				return TYPES.get(i);
			}
		}
		return null;
	}

	/**
	 * Makes the stack a modified item: rarity from the number of modifiers, attribute modifiers, and lore listing
	 * every modifier and the item level. Replaces any earlier Primordial modifiers on the stack.
	 */
	public static void apply(ItemStack stack, int itemLevel, List<ModifierRoll> rolls) {
		Map<String, ModifierDefinition> pool = PrimordialConfig.get().itemModifiers();
		Rarity rarity = Rarity.forCount(rolls.size());
		Equippable equippable = stack.get(DataComponents.EQUIPPABLE);
		EquipmentSlotGroup slots = equippable != null ? EquipmentSlotGroup.bySlot(equippable.slot())
				: stack.has(DataComponents.BLOCKS_ATTACKS) ? EquipmentSlotGroup.HAND : EquipmentSlotGroup.MAINHAND;

		ItemAttributeModifiers attributes = new ItemAttributeModifiers(stack.getOrDefault(DataComponents.ATTRIBUTE_MODIFIERS, ItemAttributeModifiers.EMPTY)
				.modifiers().stream().filter(entry -> !entry.modifier().id().getNamespace().equals(Primordial.MOD_ID)).toList());
		List<Component> lore = new ArrayList<>();
		for (ModifierRoll roll : rolls) {
			ModifierDefinition modifier = pool.get(roll.id());
			AttributeEffect effect = ATTRIBUTES.get(roll.id());
			if (effect != null) {
				Identifier id = Primordial.id(roll.id() + "." + slots.getSerializedName());
				attributes = attributes.withModifierAdded(effect.attribute(), new AttributeModifier(id, effect.sign() * roll.value(), effect.operation()), slots);
				lore.add(line(modifier.name(), ChatFormatting.GRAY));
			} else {
				lore.add(line(modifier.name() + " " + ModifierRolls.format(roll.value(), modifier.unit()), ChatFormatting.GRAY));
			}
		}
		lore.add(line("Item level " + itemLevel, ChatFormatting.DARK_GRAY));
		ItemData data = ItemData.get(stack).orElse(ItemData.DEFAULT);
		if (data.broken()) {
			lore.add(BrokenItems.LORE);
		}

		stack.set(DataComponents.ATTRIBUTE_MODIFIERS, attributes);
		stack.set(DataComponents.LORE, new ItemLore(lore));
		stack.set(DataComponents.RARITY, net.minecraft.world.item.Rarity.valueOf(rarity.name()));
		ItemData.set(stack, new ItemData(rarity, itemLevel, List.copyOf(rolls), data.broken(), data.shard()));
	}

	private static Component line(String text, ChatFormatting color) {
		return Component.literal(text).withStyle(style -> style.withColor(color).withItalic(false));
	}
}
