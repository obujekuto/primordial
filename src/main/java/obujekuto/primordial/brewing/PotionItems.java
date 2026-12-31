package obujekuto.primordial.brewing;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import net.fabricmc.fabric.api.loot.v3.LootTableEvents;
import net.minecraft.ChatFormatting;
import net.minecraft.core.Holder;
import net.minecraft.core.component.DataComponents;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.util.RandomSource;
import net.minecraft.util.StringUtil;
import net.minecraft.world.effect.MobEffect;
import net.minecraft.world.effect.MobEffectCategory;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.alchemy.PotionContents;
import net.minecraft.world.item.component.ItemLore;
import net.minecraft.world.item.component.TooltipDisplay;
import net.minecraft.world.item.component.UseCooldown;
import obujekuto.primordial.Primordial;
import obujekuto.primordial.core.config.PrimordialConfig;
import obujekuto.primordial.core.data.ItemData;
import obujekuto.primordial.rarity.ModifierRolls;
import obujekuto.primordial.rarity.Rarity;

/**
 * Potion and tipped arrow stacks. Vanilla's potions become ours with the same name wherever they come from, so they
 * stack with brewed ones. A vanilla client's own potion tooltip shows vanilla strengths, so it is hidden and written as lore.
 */
public final class PotionItems {
	/** On armor stands that a splash of Invisibility hid. */
	public static final String HIDDEN_TAG = "primordial.hidden";
	private static final String STRANGE = "strange_potion";
	private static final int STRANGE_COLOR = 0x5A5A6E;
	private static final String SILENCE = "potion_of_silence";
	private static final int SILENCE_COLOR = 0xE8DCC0;
	/** Effects only Strange Potions have, with the seconds they last. */
	private static final Map<Holder<MobEffect>, Integer> STRANGE_ONLY = Map.of(MobEffects.LEVITATION, 10, MobEffects.GLOWING, 60,
			MobEffects.BLINDNESS, 15, MobEffects.NAUSEA, 15, MobEffects.HEALTH_BOOST, 240, MobEffects.RESISTANCE, 60);

	private PotionItems() {
	}

	public static void register() {
		LootTableEvents.MODIFY_DROPS.register((table, context, drops) -> drops.forEach(PotionItems::refresh));
	}

	public static boolean isPotion(ItemStack stack) {
		return stack.is(Items.POTION) || stack.is(Items.SPLASH_POTION) || stack.is(Items.LINGERING_POTION);
	}

	static PotionContents contents(ItemStack stack) {
		return stack.getOrDefault(DataComponents.POTION_CONTENTS, PotionContents.EMPTY);
	}

	/** What can be brewed further; a Strange Potion's effect is unknown, so it has none. */
	public static List<Dose> doses(ItemStack stack) {
		return isStrange(stack) ? List.of() : Dose.of(contents(stack));
	}

	public static boolean isStrange(ItemStack stack) {
		return ItemData.get(stack).flatMap(ItemData::marker).filter(STRANGE::equals).isPresent();
	}

	public static boolean isSilence(ItemStack stack) {
		return ItemData.get(stack).flatMap(ItemData::marker).filter(SILENCE::equals).isPresent();
	}

	public static ItemStack of(Item item, List<Dose> doses) {
		ItemStack stack = new ItemStack(item);
		write(stack, doses);
		return stack;
	}

	/** Gives a stack from vanilla its stack size, and its potion our strengths and durations. Custom potions stay as they are. */
	public static void refresh(ItemStack stack) {
		if (!isPotion(stack) && !stack.is(Items.TIPPED_ARROW)) {
			return;
		}
		if (isPotion(stack) && stack.getMaxStackSize() != PrimordialConfig.get().brewing().potionStack()) {
			stack.set(DataComponents.MAX_STACK_SIZE, PrimordialConfig.get().brewing().potionStack());
		}
		if (!stack.getOrDefault(DataComponents.TOOLTIP_DISPLAY, TooltipDisplay.DEFAULT).shows(DataComponents.POTION_CONTENTS)) {
			return;
		}
		PotionContents contents = contents(stack);
		List<Dose> doses = Dose.of(contents);
		if (!doses.isEmpty() && (contents.isPotionWithoutCustomEffects() || contents.customEffects().equals(effects(doses)))) {
			write(stack, doses);
		}
	}

	private static List<MobEffectInstance> effects(List<Dose> doses) {
		return doses.stream().flatMap(dose -> dose.effects().stream()).toList();
	}

	private static void write(ItemStack stack, List<Dose> doses) {
		PotionKind first = doses.getFirst().kind();
		boolean vanillaName = doses.size() == 1 && first.vanillaName;
		stack.set(DataComponents.POTION_CONTENTS, new PotionContents(Optional.empty(), Optional.empty(), effects(doses),
				vanillaName ? Optional.of(first.id) : Optional.empty()));
		if (!vanillaName) {
			List<String> titles = doses.stream().map(dose -> dose.kind().title).toList();
			String all = titles.size() == 1 ? titles.getFirst()
					: String.join(", ", titles.subList(0, titles.size() - 1)) + " and " + titles.getLast();
			String container = stack.is(Items.TIPPED_ARROW) ? "Arrow of " : stack.is(Items.SPLASH_POTION) ? "Splash Potion of "
					: stack.is(Items.LINGERING_POTION) ? "Lingering Potion of " : "Potion of ";
			name(stack, container + all);
		}
		float scale = stack.getOrDefault(DataComponents.POTION_DURATION_SCALE, 1f);
		List<Component> lore = new ArrayList<>();
		for (Dose dose : doses) {
			lore.addAll(lore(dose, scale));
		}
		stack.set(DataComponents.LORE, new ItemLore(lore));
		hideContents(stack);
		if (isPotion(stack)) {
			stack.set(DataComponents.MAX_STACK_SIZE, PrimordialConfig.get().brewing().potionStack());
			PotionKind slowest = doses.stream().map(Dose::kind).max(Comparator.comparingDouble(kind -> kind.config().cooldownSeconds())).orElseThrow();
			if (slowest.config().cooldownSeconds() > 0) {
				stack.set(DataComponents.USE_COOLDOWN, new UseCooldown((float) slowest.config().cooldownSeconds(), Optional.of(Primordial.id("potion/" + slowest.id))));
			}
		}
	}

	private static List<Component> lore(Dose dose, float scale) {
		PotionKind kind = dose.kind();
		ChatFormatting color = kind.effects.getFirst().value().getCategory() == MobEffectCategory.HARMFUL && kind != PotionKind.TURTLE_MASTER
				? ChatFormatting.RED : ChatFormatting.BLUE;
		MutableComponent line = kind == PotionKind.TURTLE_MASTER ? Component.literal(kind.title) : kind.effects.getFirst().value().getDisplayName().copy();
		if (dose.rank() > 1) {
			line.append(" " + "I".repeat(dose.rank()));
		}
		if (!kind.instant()) {
			line.append(" (" + StringUtil.formatTickDuration((int) (dose.ticks() * scale), 20) + ")");
		}
		List<Component> lines = new ArrayList<>();
		lines.add(plain(line, color));
		if (kind == PotionKind.TURTLE_MASTER) {
			lines.add(plain(Component.literal("-60% damage taken"), ChatFormatting.DARK_GREEN));
			lines.add(plain(Component.literal(ModifierRolls.format(PotionKind.SLOWNESS.config().strength(3 - dose.rank()), PotionKind.SLOWNESS.text)), ChatFormatting.DARK_GREEN));
		} else if (!kind.text.isEmpty()) {
			lines.add(plain(Component.literal(ModifierRolls.format(kind.config().strength(dose.rank() - 1), kind.text)), ChatFormatting.DARK_GREEN));
		}
		return lines;
	}

	private static Component plain(MutableComponent text, ChatFormatting color) {
		return text.withStyle(style -> style.withColor(color).withItalic(false));
	}

	private static void name(ItemStack stack, String name) {
		stack.set(DataComponents.CUSTOM_NAME, Component.literal(name).withStyle(style -> style.withItalic(false)));
	}

	private static void hideContents(ItemStack stack) {
		stack.set(DataComponents.TOOLTIP_DISPLAY, stack.getOrDefault(DataComponents.TOOLTIP_DISPLAY, TooltipDisplay.DEFAULT).withHidden(DataComponents.POTION_CONTENTS, true));
	}

	/** A bottle whose effect and rank show only once it is drunk or thrown. */
	static ItemStack strange(Item item, RandomSource random) {
		int pick = random.nextInt(PotionKind.values().length + STRANGE_ONLY.size());
		if (pick < PotionKind.values().length) {
			PotionKind kind = PotionKind.values()[pick];
			return strange(item, new Dose(kind, kind.ranked ? 1 + random.nextInt(3) : 1, 0).effects());
		}
		var effect = List.copyOf(STRANGE_ONLY.entrySet()).get(pick - PotionKind.values().length);
		return strange(item, List.of(new MobEffectInstance(effect.getKey(), effect.getValue() * 20)));
	}

	static ItemStack strange(Item item, List<MobEffectInstance> effects) {
		return marked(item, STRANGE, STRANGE_COLOR, effects,
				item == Items.SPLASH_POTION ? "Strange Splash Potion" : item == Items.LINGERING_POTION ? "Strange Lingering Potion" : "Strange Potion");
	}

	/** Has no effect of its own, as vanilla has none for it: the splash silences mobs ({@code ThrownPotionMixin}). */
	public static ItemStack silence(Item item) {
		ItemStack stack = marked(item, SILENCE, SILENCE_COLOR, List.of(), item == Items.SPLASH_POTION ? "Splash Potion of Silence" : "Potion of Silence");
		if (item == Items.SPLASH_POTION) {
			stack.set(DataComponents.LORE, new ItemLore(List.of(plain(Component.literal("Silences mobs"), ChatFormatting.BLUE))));
		}
		return stack;
	}

	private static ItemStack marked(Item item, String marker, int color, List<MobEffectInstance> effects, String name) {
		ItemStack stack = new ItemStack(item);
		stack.set(DataComponents.POTION_CONTENTS, new PotionContents(Optional.empty(), Optional.of(color), effects, Optional.empty()));
		stack.set(DataComponents.MAX_STACK_SIZE, PrimordialConfig.get().brewing().potionStack());
		ItemData.set(stack, new ItemData(Rarity.COMMON, false, Optional.of(marker)));
		name(stack, name);
		hideContents(stack);
		return stack;
	}
}
