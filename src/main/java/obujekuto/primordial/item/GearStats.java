package obujekuto.primordial.item;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import net.fabricmc.fabric.api.loot.v3.LootTableEvents;
import net.minecraft.core.BlockPos;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.Identifier;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.component.ItemAttributeModifiers;
import net.minecraft.world.level.storage.loot.parameters.LootContextParams;
import net.minecraft.world.phys.Vec3;
import obujekuto.primordial.Primordial;
import obujekuto.primordial.core.config.PrimordialConfig;
import obujekuto.primordial.core.data.ItemData;
import obujekuto.primordial.core.data.PrimordialData;
import obujekuto.primordial.level.LevelsConfig;
import obujekuto.primordial.level.MobLevels;

/**
 * Armor values from armor.json and item levels on weapons and armor. Values are written onto each stack, not into the
 * item's defaults, so vanilla clients see them in tooltips: a client only learns what differs from its own defaults.
 * Gear that isn't loot gets its first holder's level minus {@code crafted_level_offset}. A weapon's attack damage grows by {@code weapon_damage_per_level} per item level; armor gains {@code toughness_per_level}
 * armor toughness per item level, which keeps its armor working against the big hits of high-level mobs. Gear more than {@code gear_level_allowance} levels above
 * its holder deals 1 damage and gives no armor.
 */
public final class GearStats {
	public record Stats(double armor, double toughness, int durability) {
	}

	private static final Set<String> WEAPONS = Set.of("sword", "axe", "spear", "mace", "trident", "bow", "crossbow");
	private static final Set<String> ARMOR = Set.of("helmet", "chestplate", "leggings", "boots");

	private GearStats() {
	}

	/**
	 * Loot (chests, mob drops) comes out at the level of the mob or place it came from, its stats already written. Gear
	 * from chests and mob drops is marked looted.
	 */
	public static void register() {
		LootTableEvents.MODIFY_DROPS.register((table, context, drops) -> {
			Vec3 origin = context.getOptional(LootContextParams.ORIGIN);
			boolean fromMob = context.getOptional(LootContextParams.THIS_ENTITY) instanceof Mob;
			boolean looted = fromMob || table.unwrapKey().map(key -> key.identifier().getPath().startsWith("chests/")).orElse(false);
			int level = context.getOptional(LootContextParams.THIS_ENTITY) instanceof Mob mob && mob.getAttached(PrimordialData.MOB) != null
					? mob.getAttached(PrimordialData.MOB).dropLevel()
					: origin != null ? MobLevels.levelAt(context.getLevel(), BlockPos.containing(origin), context.getRandom()) : 1;
			for (ItemStack stack : drops) {
				stamp(stack, level);
				if (looted && ItemModifiers.type(stack) != null) {
					ItemData.set(stack, ItemData.get(stack).orElse(ItemData.DEFAULT).withLooted());
				}
				apply(stack, null);
			}
		});
	}

	/** Weapons and armor carry an item level; tools, shields, elytra and rods don't. */
	public static boolean leveled(ItemStack stack) {
		String type = ItemModifiers.type(stack);
		return type != null && (WEAPONS.contains(type) || ARMOR.contains(type));
	}

	/** The stack's item level, 1 when it has none yet. */
	public static int level(ItemStack stack) {
		return Math.max(1, ItemData.get(stack).orElse(ItemData.DEFAULT).itemLevel());
	}

	public static boolean usable(ItemStack stack, Player player) {
		return !leveled(stack) || level(stack) <= player.experienceLevel + PrimordialConfig.get().levels().gearLevelAllowance();
	}

	/** Gives leveled gear without an item level this one, and redraws its lore. */
	public static void stamp(ItemStack stack, int level) {
		ItemData data = ItemData.get(stack).orElse(ItemData.DEFAULT);
		if (leveled(stack) && data.itemLevel() == 0) {
			ItemData.set(stack, data.withItemLevel(Math.max(1, level)));
			ItemModifiers.draw(stack);
		}
	}

	/** Enchantment damage on a melee hit, scaled like the weapon's base damage: none when it's too high to use. */
	public static float enchantBonus(float bonus, ItemStack weapon, Player holder) {
		if (!leveled(weapon) || bonus == 0) {
			return bonus;
		}
		if (!usable(weapon, holder)) {
			return 0;
		}
		return (float) (bonus * LevelsConfig.growth(PrimordialConfig.get().levels().weaponDamagePerLevel(), level(weapon)));
	}

	/** A projectile's damage by its launcher's item level: 1 when the launcher is too high for its shooter. */
	public static float projectileDamage(float amount, ItemStack weapon, Player shooter) {
		if (!leveled(weapon)) {
			return amount;
		}
		if (!usable(weapon, shooter)) {
			return 1;
		}
		return (float) (amount * LevelsConfig.growth(PrimordialConfig.get().levels().weaponDamagePerLevel(), level(weapon)));
	}

	/**
	 * Writes the stack's attributes: its configured armor, toughness and durability, attack damage scaled by item
	 * level, and its Primordial enchantments' bonuses. With a {@code holder}, gear too high for them gets no armor and
	 * fist damage. Attribute modifiers that others put on the stack stay.
	 */
	public static void apply(ItemStack stack, Player holder) {
		if (stack.isEmpty()) {
			return;
		}
		LevelsConfig levels = PrimordialConfig.get().levels();
		Stats stats = PrimordialConfig.get().armor().get(BuiltInRegistries.ITEM.getKey(stack.getItem()).toString());
		boolean usable = holder == null || usable(stack, holder);
		double damageFactor = leveled(stack) ? LevelsConfig.growth(levels.weaponDamagePerLevel(), level(stack)) : 1;
		ItemAttributeModifiers vanilla = stack.getItem().components().getOrDefault(DataComponents.ATTRIBUTE_MODIFIERS, ItemAttributeModifiers.EMPTY);
		ItemAttributeModifiers current = stack.getOrDefault(DataComponents.ATTRIBUTE_MODIFIERS, ItemAttributeModifiers.EMPTY);
		List<ItemAttributeModifiers.Entry> enchanted = ItemModifiers.attributes(stack);
		boolean hadEnchanted = current.modifiers().stream().anyMatch(entry -> entry.modifier().id().getNamespace().equals(Primordial.MOD_ID));
		if (stats == null && !leveled(stack) && enchanted.isEmpty() && !hadEnchanted) {
			return;
		}
		double vanillaToughness = vanilla.modifiers().stream().filter(entry -> entry.attribute().equals(Attributes.ARMOR_TOUGHNESS))
				.mapToDouble(entry -> entry.modifier().amount()).sum();
		List<ItemAttributeModifiers.Entry> entries = new ArrayList<>();
		for (ItemAttributeModifiers.Entry entry : vanilla.modifiers()) {
			AttributeModifier modifier = entry.modifier();
			if (entry.attribute().equals(Attributes.ARMOR)) {
				double armor = usable ? stats != null ? stats.armor() : modifier.amount() : 0;
				entries.add(new ItemAttributeModifiers.Entry(Attributes.ARMOR,
						new AttributeModifier(modifier.id(), armor, AttributeModifier.Operation.ADD_VALUE), entry.slot(), entry.display()));
				double toughness = !usable ? 0 : (stats != null ? stats.toughness() : vanillaToughness)
						+ (leveled(stack) ? levels.toughnessPerLevel() * (level(stack) - 1) : 0);
				toughness = Math.round(toughness * 100) / 100.0;
				if (toughness > 0) {
					entries.add(new ItemAttributeModifiers.Entry(Attributes.ARMOR_TOUGHNESS,
							new AttributeModifier(modifier.id(), toughness, AttributeModifier.Operation.ADD_VALUE), entry.slot(), entry.display()));
				}
			} else if (entry.attribute().equals(Attributes.ATTACK_DAMAGE) && modifier.operation() == AttributeModifier.Operation.ADD_VALUE) {
				// the player's own 1 damage counts toward the scaled total; too high a weapon hits like a fist
				double damage = usable ? (modifier.amount() + 1) * damageFactor - 1 : 0;
				entries.add(new ItemAttributeModifiers.Entry(Attributes.ATTACK_DAMAGE,
						new AttributeModifier(modifier.id(), damage, AttributeModifier.Operation.ADD_VALUE), entry.slot(), entry.display()));
			} else if (!entry.attribute().equals(Attributes.ARMOR_TOUGHNESS)) {
				entries.add(entry);
			}
		}
		entries.addAll(enchanted);
		Set<Identifier> vanillaIds = new HashSet<>();
		vanilla.modifiers().forEach(entry -> vanillaIds.add(entry.modifier().id()));
		current.modifiers().stream().filter(entry -> !vanillaIds.contains(entry.modifier().id())
				&& !entry.modifier().id().getNamespace().equals(Primordial.MOD_ID)).forEach(entries::add);
		ItemAttributeModifiers modifiers = new ItemAttributeModifiers(entries);
		if (!modifiers.equals(stack.get(DataComponents.ATTRIBUTE_MODIFIERS))) {
			stack.set(DataComponents.ATTRIBUTE_MODIFIERS, modifiers);
		}
		if (stats != null && stack.getMaxDamage() != stats.durability()) {
			stack.set(DataComponents.MAX_DAMAGE, stats.durability());
		}
	}
}
