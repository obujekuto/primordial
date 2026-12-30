package obujekuto.primordial.item;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.function.DoubleUnaryOperator;
import java.util.function.IntUnaryOperator;
import java.util.random.RandomGenerator;
import net.fabricmc.fabric.api.item.v1.DefaultItemComponentEvents;
import net.fabricmc.fabric.api.item.v1.EnchantingContext;
import net.fabricmc.fabric.api.item.v1.EnchantmentEvents;
import net.fabricmc.fabric.api.util.TriState;
import net.minecraft.ChatFormatting;
import net.minecraft.core.Holder;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.tags.EnchantmentTags;
import net.minecraft.tags.TagKey;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.EquipmentSlotGroup;
import net.minecraft.world.entity.ai.attributes.Attribute;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.AttributeModifier.Operation;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.component.ItemAttributeModifiers;
import net.minecraft.world.item.component.ItemLore;
import net.minecraft.world.item.enchantment.Enchantable;
import net.minecraft.world.item.enchantment.Enchantment;
import net.minecraft.world.item.enchantment.EnchantmentEffectComponents;
import net.minecraft.world.item.enchantment.EnchantmentHelper;
import net.minecraft.world.item.enchantment.Enchantments;
import net.minecraft.world.item.enchantment.LevelBasedValue;
import net.minecraft.world.item.enchantment.effects.AddValue;
import net.minecraft.world.item.equipment.Equippable;
import obujekuto.primordial.Primordial;
import obujekuto.primordial.core.config.PrimordialConfig;
import obujekuto.primordial.core.data.ItemData;
import obujekuto.primordial.mixin.enchanting.EnchantmentBuilderAccessor;
import obujekuto.primordial.rarity.ModifierDefinition;
import obujekuto.primordial.rarity.ModifierRolls;
import obujekuto.primordial.rarity.Rarity;

/**
 * Item modifiers are enchantments in the primordial namespace (tools/generate_enchantments.py writes them), with
 * ranks as levels, as are Primordial's copies of vanilla's enchantments (see {@link VanillaRanks}). This fits them to
 * the config at startup, decides which items take them,
 * adds random ones for loot, and draws an item's rarity, which follows the sum of its enchantment ranks.
 */
public final class ItemModifiers {
	private static final List<String> TYPES = ModifierDefinition.ITEM_TYPES;
	private static final Set<String> WEAPONS = Set.of("sword", "axe", "spear", "mace", "trident", "bow", "crossbow");
	/** Enchantments that make an element a weapon's main damage type. */
	private static final Set<String> ELEMENT_ENCHANTMENTS = Set.of("primordial:fire_aspect", "primordial:flame",
			"primordial:venomous", "primordial:withering", "primordial:frostbitten");
	private static final List<TagKey<Item>> TYPE_TAGS = TYPES.stream()
			.map(type -> TagKey.create(Registries.ITEM, Primordial.id("modifier_types/" + type))).toList();

	/**
	 * The attribute and what the enchantment's value adds to it. With {@code sheetText} the tooltip line is the sheet's
	 * unit, for attributes whose own number means little: +0.8 Submerged Mining Speed is 100% Underwater Mining.
	 */
	private record AttributeEffect(Holder<Attribute> attribute, Operation operation, DoubleUnaryOperator amount, boolean sheetText) {
	}

	/**
	 * Enchantments backed by a vanilla attribute, copies of vanilla's included where the sheet's text is the better
	 * tooltip. Every other modifier is read in code through {@link ItemEffects#value}.
	 */
	private static final Map<String, AttributeEffect> ATTRIBUTES = Map.ofEntries(
			Map.entry("long_reach", new AttributeEffect(Attributes.ENTITY_INTERACTION_RANGE, Operation.ADD_VALUE, value -> value, false)),
			Map.entry("swift_strike", new AttributeEffect(Attributes.ATTACK_SPEED, Operation.ADD_MULTIPLIED_BASE, value -> value, false)),
			Map.entry("reinforced", new AttributeEffect(Attributes.ARMOR, Operation.ADD_VALUE, value -> value, false)),
			Map.entry("steadfast", new AttributeEffect(Attributes.KNOCKBACK_RESISTANCE, Operation.ADD_VALUE, value -> value, true)),
			Map.entry("tough", new AttributeEffect(Attributes.ARMOR_TOUGHNESS, Operation.ADD_VALUE, value -> value, false)),
			Map.entry("vital", new AttributeEffect(Attributes.MAX_HEALTH, Operation.ADD_VALUE, value -> value, false)),
			Map.entry("surefooted", new AttributeEffect(Attributes.MOVEMENT_EFFICIENCY, Operation.ADD_VALUE, value -> value, true)),
			Map.entry("fleet", new AttributeEffect(Attributes.MOVEMENT_SPEED, Operation.ADD_MULTIPLIED_BASE, value -> value, false)),
			Map.entry("brisk", new AttributeEffect(Attributes.MOVEMENT_SPEED, Operation.ADD_MULTIPLIED_BASE, value -> value, false)),
			Map.entry("springy", new AttributeEffect(Attributes.JUMP_STRENGTH, Operation.ADD_MULTIPLIED_BASE, value -> value, false)),
			Map.entry("stepping", new AttributeEffect(Attributes.STEP_HEIGHT, Operation.ADD_VALUE, value -> value, false)),
			Map.entry("far_reach", new AttributeEffect(Attributes.BLOCK_INTERACTION_RANGE, Operation.ADD_VALUE, value -> value, false)),
			// players mine at 20% underwater without it
			Map.entry("aqua_affinity", new AttributeEffect(Attributes.SUBMERGED_MINING_SPEED, Operation.ADD_VALUE, value -> value - 0.2, true)),
			// vanilla's Blast Protection IV: 32% less damage, 60% less knockback
			Map.entry("blast_protection", new AttributeEffect(Attributes.EXPLOSION_KNOCKBACK_RESISTANCE, Operation.ADD_VALUE, value -> value * 0.0375, true)),
			Map.entry("depth_strider", new AttributeEffect(Attributes.WATER_MOVEMENT_EFFICIENCY, Operation.ADD_VALUE, value -> value, true)),
			// each point is 15 seconds
			Map.entry("respiration", new AttributeEffect(Attributes.OXYGEN_BONUS, Operation.ADD_VALUE, value -> value / 15, true)),
			Map.entry("sweeping_edge", new AttributeEffect(Attributes.SWEEPING_DAMAGE_RATIO, Operation.ADD_VALUE, value -> value, true)),
			Map.entry("swift_sneak", new AttributeEffect(Attributes.SNEAKING_SPEED, Operation.ADD_VALUE, value -> value, true)));

	/** Each vanilla enchantment copy's vanilla top rank. */
	private static final Map<ResourceKey<Enchantment>, Integer> VANILLA_TOP = new java.util.concurrent.ConcurrentHashMap<>();

	private ItemModifiers() {
	}

	/** The highest rank villagers and wandering traders sell: {@code trade_rank}, or lower where the enchantment's vanilla top rank is. */
	public static int tradeTop(Holder<Enchantment> enchantment) {
		int top = Math.min(enchantment.value().getMaxLevel(), PrimordialConfig.get().enchanting().tradeRank());
		return enchantment.unwrapKey().map(key -> Math.min(top, VANILLA_TOP.getOrDefault(key, top))).orElse(top);
	}

	/**
	 * Fits Primordial's enchantments to the config at startup: item modifiers and the copies of vanilla enchantments
	 * (top rank, weight, slots, ranked effects). Vanilla's own enchantments are left as they are.
	 */
	public static void register() {
		obujekuto.primordial.core.config.ReferenceCheck.register(List.copyOf(ELEMENT_ENCHANTMENTS));
		EnchantmentEvents.MODIFY.register((key, builder, source) -> {
			if (!key.identifier().getNamespace().equals(Primordial.MOD_ID)) {
				return;
			}
			EnchantmentBuilderAccessor accessor = (EnchantmentBuilderAccessor) builder;
			Enchantment.EnchantmentDefinition old = accessor.primordial$definition();
			var config = PrimordialConfig.get();
			int maxRank = config.enchanting().maxRank();
			ModifierDefinition modifier = config.itemModifiers().get(key.identifier().getPath());
			ModifierDefinition vanilla = config.vanillaEnchants().get(key.identifier().getPath());
			if (modifier == null && vanilla == null) {
				return;
			}
			if (modifier == null) {
				VANILLA_TOP.put(key, old.maxLevel());
			}
			int ranks = modifier == null ? maxRank : modifier.ranks(maxRank);
			int weight = Math.max(1, (modifier == null ? vanilla : modifier).weight());
			List<EquipmentSlotGroup> slots = modifier == null ? new ArrayList<>(old.slots()) : modifier.rollsOn().stream().map(ItemModifiers::slots).distinct().toList();
			if (modifier == null && vanilla.rollsOn().contains("wolf_armor") && slots.stream().noneMatch(group -> group.test(EquipmentSlot.BODY))) {
				// vanilla's Soul Speed only counts on feet
				slots.add(EquipmentSlotGroup.BODY);
			}
			// One-level vanilla enchantments get costs that rise with rank, so enchanting tables offer their low ranks.
			boolean singleLevel = modifier == null && old.maxLevel() == 1;
			Enchantment.Cost minCost = singleLevel ? new Enchantment.Cost(old.minCost().base(), 10) : old.minCost();
			Enchantment.Cost maxCost = singleLevel ? new Enchantment.Cost(old.maxCost().base(), 10) : old.maxCost();
			accessor.primordial$setDefinition(new Enchantment.EnchantmentDefinition(old.supportedItems(), old.primaryItems(), weight, ranks,
					minCost, maxCost, old.anvilCost(), slots));
			if (vanilla != null) {
				VanillaRanks.rankEffects(key, builder, accessor, vanilla, old.maxLevel());
				if (ATTRIBUTES.containsKey(key.identifier().getPath())) {
					// written on the item instead, where the tooltip line can have its own text
					accessor.primordial$effects(EnchantmentEffectComponents.ATTRIBUTES).clear();
				}
			}
			// Fabric only keeps the rebuilt enchantment when a builder method ran.
			builder.exclusiveWith(accessor.primordial$exclusiveSet());
		});
		// wolf armor takes enchantments from the enchanting table, like the armor it is
		DefaultItemComponentEvents.MODIFY.register(context -> context.modify(List.of(Items.WOLF_ARMOR),
				(builder, registries, item) -> builder.set(DataComponents.ENCHANTABLE, new Enchantable(10))));
		DefaultItemComponentEvents.MODIFY.register(context -> PrimordialConfig.get().enchantability().forEach((id, value) ->
				BuiltInRegistries.ITEM.getOptional(Identifier.parse(id)).ifPresent(listed -> context.modify(List.of(listed),
						(builder, registries, item) -> builder.set(DataComponents.ENCHANTABLE, new Enchantable(value.intValue()))))));
		// Primordial enchantments support every modifiable item, and the config decides which types each one takes;
		// vanilla_enchants.json decides it for the copies of vanilla's on the item types it knows.
		EnchantmentEvents.ALLOW_ENCHANTING.register((enchantment, stack, context) -> {
			ResourceKey<Enchantment> key = enchantment.unwrapKey().orElse(null);
			String type = type(stack);
			if (key == null || !key.identifier().getNamespace().equals(Primordial.MOD_ID) || stack.is(Items.BOOK) || stack.is(Items.ENCHANTED_BOOK)) {
				return TriState.DEFAULT;
			}
			var config = PrimordialConfig.get();
			ModifierDefinition modifier = config.itemModifiers().get(key.identifier().getPath());
			if (modifier != null) {
				return modifier.enabled() && modifier.weight() > 0 && modifier.rollsOn().contains(type) ? TriState.DEFAULT : TriState.FALSE;
			}
			ModifierDefinition vanilla = config.vanillaEnchants().get(key.identifier().getPath());
			if (vanilla == null || type == null) {
				return TriState.DEFAULT;
			}
			return vanilla.enabled() && vanilla.weight() > 0 && vanilla.rollsOn().contains(type) ? TriState.TRUE : TriState.FALSE;
		});
	}

	/**
	 * The stack's attribute modifiers from its Primordial enchantments, in the item's own slot only, so the vanilla
	 * tooltip shows them where they apply. {@link GearStats#apply} writes them onto the stack.
	 */
	public static List<ItemAttributeModifiers.Entry> attributes(ItemStack stack) {
		List<ItemAttributeModifiers.Entry> entries = new ArrayList<>();
		EquipmentSlotGroup slots = ownSlots(stack);
		ATTRIBUTES.forEach((id, effect) -> {
			double value = ItemEffects.value(stack, id);
			if (value != 0) {
				var config = PrimordialConfig.get();
				String unit = config.itemModifiers().getOrDefault(id, config.vanillaEnchants().get(id)).unit();
				// one id per slot, or the same bonus on two worn pieces would count once
				entries.add(new ItemAttributeModifiers.Entry(effect.attribute(),
						new AttributeModifier(Primordial.id("enchantment." + id + "." + slots.getSerializedName()), effect.amount().applyAsDouble(value), effect.operation()), slots,
						effect.sheetText() ? ItemAttributeModifiers.Display.override(Component.literal(ModifierRolls.format(value, unit)).withStyle(ChatFormatting.BLUE))
								: ItemAttributeModifiers.Display.attributeModifiers()));
			}
		});
		return entries;
	}

	/** Where gear counts: worn gear where it's worn, shields in either hand, the rest in the main hand. */
	private static EquipmentSlotGroup ownSlots(ItemStack stack) {
		Equippable equippable = stack.get(DataComponents.EQUIPPABLE);
		if (equippable != null) {
			return EquipmentSlotGroup.bySlot(equippable.slot());
		}
		return stack.is(Items.SHIELD) ? EquipmentSlotGroup.HAND : EquipmentSlotGroup.MAINHAND;
	}

	private static EquipmentSlotGroup slots(String type) {
		return switch (type) {
			case "helmet" -> EquipmentSlotGroup.HEAD;
			case "chestplate", "elytra" -> EquipmentSlotGroup.CHEST;
			case "leggings" -> EquipmentSlotGroup.LEGS;
			case "boots" -> EquipmentSlotGroup.FEET;
			case "shield" -> EquipmentSlotGroup.HAND;
			case "wolf_armor" -> EquipmentSlotGroup.BODY;
			default -> EquipmentSlotGroup.MAINHAND;
		};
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

	/** Enchantments that count toward {@code max_enchantments}: all but curses. */
	public static int enchantmentCount(ItemStack stack) {
		return (int) enchantments(stack).keySet().stream().filter(enchantment -> !enchantment.is(EnchantmentTags.CURSE)).count();
	}

	/** The sum of the item's enchantment ranks, curses left out; it sets the item's rarity. */
	public static int rankSum(ItemStack stack) {
		return enchantments(stack).entrySet().stream().filter(entry -> !entry.getKey().is(EnchantmentTags.CURSE)).mapToInt(java.util.Map.Entry::getValue).sum();
	}

	/** Enchantments on gear, or stored in an enchanted book. */
	static java.util.Map<Holder<Enchantment>, Integer> enchantments(ItemStack stack) {
		var stored = stack.get(DataComponents.STORED_ENCHANTMENTS);
		var enchantments = stored != null && !stored.isEmpty() ? stored : stack.getEnchantments();
		java.util.Map<Holder<Enchantment>, Integer> map = new java.util.LinkedHashMap<>();
		enchantments.entrySet().forEach(entry -> map.put(entry.getKey(), entry.getIntValue()));
		return map;
	}

	/** Redraws modifiable gear and enchanted books. */
	public static void refresh(ItemStack stack) {
		if (type(stack) != null || stack.is(Items.ENCHANTED_BOOK)) {
			draw(stack);
		}
	}

	/**
	 * Colors the item's name by its rarity and writes its lore: the piece's insulation, what each Primordial
	 * enchantment does that the attribute lines don't show, and the sealed and Broken lines. Enchanted books only get the color.
	 */
	public static void draw(ItemStack stack) {
		ItemData old = ItemData.get(stack).orElse(ItemData.DEFAULT);
		Rarity rarity = PrimordialConfig.get().rarity().itemRarity(rankSum(stack));
		Component name = stack.getPrototype().get(DataComponents.ITEM_NAME);
		if (rarity != Rarity.COMMON) {
			name = name.copy().withStyle(rarity.color());
		}
		name = old.broken() ? Component.empty().append(BrokenItems.TAG).append(name) : name;
		if (!name.equals(stack.get(DataComponents.ITEM_NAME))) {
			stack.set(DataComponents.ITEM_NAME, name);
		}
		ItemData data = old.withRarity(rarity);
		if (data.equals(ItemData.DEFAULT)) {
			ItemData.remove(stack);
		} else {
			ItemData.set(stack, data);
		}
		if (type(stack) == null) {
			return;
		}
		List<Component> lore = new ArrayList<>();
		double insulation = Math.round(obujekuto.primordial.temperature.BodyTemperature.points(stack) * 10) / 10.0;
		if (insulation != 0) {
			String points = insulation == Math.rint(insulation) ? String.valueOf((long) insulation) : String.valueOf(insulation);
			lore.add(Component.literal((insulation > 0 ? "+" : "") + points + " Insulation")
					.withStyle(style -> style.withColor(insulation > 0 ? ChatFormatting.BLUE : ChatFormatting.RED).withItalic(false)));
		}
		// alphabetical, like #minecraft:tooltip_order lists them, so lore lines match the enchantment lines above
		for (var entry : stack.getEnchantments().entrySet().stream()
				.sorted(java.util.Comparator.comparing(e -> e.getKey().getRegisteredName())).toList()) {
			String id = entry.getKey().unwrapKey().filter(key -> key.identifier().getNamespace().equals(Primordial.MOD_ID))
					.map(key -> key.identifier().getPath()).orElse(null);
			// Insulated and Permeable are part of the Insulation line
			ModifierDefinition modifier = id == null || ATTRIBUTES.containsKey(id) || id.equals("insulated") || id.equals("permeable")
					? null : PrimordialConfig.get().itemModifiers().get(id);
			double value = modifier == null ? 0 : ItemEffects.value(stack, id);
			if (value != 0) {
				lore.add(Component.literal(ModifierRolls.format(value, modifier.unit())).withStyle(style -> style.withColor(ChatFormatting.BLUE).withItalic(false)));
			}
		}
		if (Sealing.isSealed(stack)) {
			lore.add(Sealing.LORE);
		}
		if (old.broken()) {
			lore.add(BrokenItems.LORE);
		}
		ItemLore newLore = lore.isEmpty() ? stack.getPrototype().get(DataComponents.LORE) : new ItemLore(lore);
		if (!java.util.Objects.equals(newLore, stack.get(DataComponents.LORE))) {
			stack.set(DataComponents.LORE, newLore);
		}
	}

	/**
	 * Enchants loot gear or a book for a rarity: its ranks add up to a sum inside the rarity's span (Legendary: up to
	 * half again its threshold).
	 */
	public static void enchant(ItemStack stack, Rarity rarity, HolderLookup.Provider registries, RandomGenerator random) {
		var config = PrimordialConfig.get();
		int[] span = config.rarity().rankSums(rarity);
		int high = rarity == Rarity.LEGENDARY ? span[0] + span[0] / 2 : span[1];
		int target = span[0] + (high > span[0] ? random.nextInt(high - span[0] + 1) : 0);
		enchant(stack, target, config.enchanting().maxRank(), registries, random);
	}

	/**
	 * Random enchantments, at most max_enchantments and none above rank {@code highest}, until their ranks add up to
	 * {@code target}. A weapon's first enchantment may be an element at a high rank, its main damage type.
	 */
	public static void enchant(ItemStack stack, int target, int highest, HolderLookup.Provider registries, RandomGenerator random) {
		var config = PrimordialConfig.get();
		int max = config.enchanting().maxEnchantments();
		if (target > 0 && !stack.is(Items.ENCHANTED_BOOK) && WEAPONS.contains(type(stack)) && random.nextDouble() >= config.combat().physicalMainChance()) {
			List<Holder<Enchantment>> elements = registries.lookupOrThrow(Registries.ENCHANTMENT).listElements()
					.filter(enchantment -> ELEMENT_ENCHANTMENTS.contains(enchantment.key().identifier().toString())
							&& stack.canBeEnchantedWith(enchantment, EnchantingContext.ACCEPTABLE))
					.map(enchantment -> (Holder<Enchantment>) enchantment).toList();
			if (!elements.isEmpty()) {
				Holder<Enchantment> element = elements.get(random.nextInt(elements.size()));
				int top = Math.min(element.value().getMaxLevel(), Math.min(target, highest));
				stack.enchant(element, random.nextInt((top + 1) / 2, top + 1));
			}
		}
		while (rankSum(stack) < target && enchantmentCount(stack) < max) {
			int remaining = target - rankSum(stack);
			int slotsLeft = max - enchantmentCount(stack);
			// ranks lean high enough to reach the target in the slots left, never past it
			if (!addRandom(stack, registries, top -> {
				int cap = Math.min(Math.min(top, highest), remaining);
				int floor = Math.min(cap, Math.max(1, (int) Math.ceil((double) remaining / slotsLeft)));
				return random.nextInt(floor, cap + 1);
			}, random)) {
				break;
			}
		}
		draw(stack);
	}

	/**
	 * Adds one enchantment the item can take, picked by weight among those found in random loot that fit with its
	 * others, at {@code rank} of the enchantment's top rank. False when none fits.
	 */
	public static boolean addRandom(ItemStack stack, HolderLookup.Provider registries, IntUnaryOperator rank, RandomGenerator random) {
		var current = enchantments(stack).keySet();
		boolean book = stack.is(Items.ENCHANTED_BOOK);
		List<Holder<Enchantment>> candidates = registries.lookupOrThrow(Registries.ENCHANTMENT).getOrThrow(EnchantmentTags.ON_RANDOM_LOOT).stream()
				.filter(enchantment -> !enchantment.is(EnchantmentTags.CURSE) && (book || stack.canBeEnchantedWith(enchantment, EnchantingContext.ACCEPTABLE))
						&& EnchantmentHelper.isEnchantmentCompatible(current, enchantment))
				.toList();
		if (candidates.isEmpty()) {
			return false;
		}
		int pick = random.nextInt(candidates.stream().mapToInt(enchantment -> enchantment.value().getWeight()).sum());
		int index = 0;
		while (pick >= candidates.get(index).value().getWeight()) {
			pick -= candidates.get(index).value().getWeight();
			index++;
		}
		Holder<Enchantment> enchantment = candidates.get(index);
		int top = enchantment.value().getMaxLevel();
		// Feather Falling X alone reaches the resistance cap, so its high ranks roll twice and keep the lower
		int rolled = enchantment.is(VanillaRanks.FEATHER_FALLING) ? Math.min(rank.applyAsInt(top), rank.applyAsInt(top)) : rank.applyAsInt(top);
		stack.enchant(enchantment, Math.clamp(rolled, 1, top));
		return true;
	}
}
