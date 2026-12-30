package obujekuto.primordial.brewing;

import java.util.Arrays;
import java.util.List;
import java.util.Locale;
import java.util.Optional;
import net.minecraft.core.Holder;
import net.minecraft.world.effect.MobEffect;
import net.minecraft.world.effect.MobEffects;
import obujekuto.primordial.core.config.PrimordialConfig;

/** Every potion that can be brewed. Recipes, lengths, strengths and cooldowns come from potions.json, by {@link #id}. */
public enum PotionKind {
	SWIFTNESS("Swiftness", true, true, "+{}% speed", MobEffects.SPEED),
	STRENGTH("Strength", true, true, "+{}% melee damage", MobEffects.STRENGTH),
	LEAPING("Leaping", true, true, "", MobEffects.JUMP_BOOST),
	REGENERATION("Regeneration", true, true, "{} health per second", MobEffects.REGENERATION),
	HEALING("Healing", true, true, "+{} health", MobEffects.INSTANT_HEALTH),
	/** Both effects count as one: Resistance stays the same and the slowness falls with the rank. */
	TURTLE_MASTER("Turtle Master", true, true, "", MobEffects.SLOWNESS, MobEffects.RESISTANCE),
	HARMING("Harming", true, true, "{} damage", MobEffects.INSTANT_DAMAGE),
	POISON("Poison", true, true, "{} damage per second", MobEffects.POISON),
	SLOWNESS("Slowness", true, true, "-{}% speed", MobEffects.SLOWNESS),
	WEAKNESS("Weakness", true, true, "-{}% melee damage", MobEffects.WEAKNESS),
	LUCK("Luck", true, true, "", MobEffects.LUCK),
	BAD_LUCK("Bad Luck", true, false, "", MobEffects.UNLUCK),
	HASTE("Haste", true, false, "+{}% mining speed", MobEffects.HASTE),
	ABSORPTION("Absorption", true, false, "+{} extra health", MobEffects.ABSORPTION),
	SATURATION("Saturation", true, false, "{} hunger per minute", MobEffects.SATURATION),
	DOLPHINS_GRACE("Dolphin's Grace", false, false, "", MobEffects.DOLPHINS_GRACE),
	NIGHT_VISION("Night Vision", false, true, "", MobEffects.NIGHT_VISION),
	INVISIBILITY("Invisibility", false, true, "", MobEffects.INVISIBILITY),
	WATER_BREATHING("Water Breathing", false, true, "", MobEffects.WATER_BREATHING),
	FIRE_RESISTANCE("Fire Resistance", false, true, "", MobEffects.FIRE_RESISTANCE),
	SLOW_FALLING("Slow Falling", false, true, "", MobEffects.SLOW_FALLING),
	WIND_CHARGED("Wind Charging", false, true, "", MobEffects.WIND_CHARGED),
	WEAVING("Weaving", false, true, "", MobEffects.WEAVING),
	OOZING("Oozing", false, true, "", MobEffects.OOZING),
	INFESTED("Infestation", false, true, "", MobEffects.INFESTED),
	FREEZING("Freezing", false, true, "", MobEffects.FREEZING);

	public final String id = name().toLowerCase(Locale.ROOT);
	/** As in "Potion of ...". */
	public final String title;
	public final boolean ranked;
	/** Vanilla clients have a translated item name for it. */
	final boolean vanillaName;
	/** What the tooltip says its strength does; empty if the rank says it all. */
	final String text;
	public final List<Holder<MobEffect>> effects;

	@SafeVarargs
	PotionKind(String title, boolean ranked, boolean vanillaName, String text, Holder<MobEffect>... effects) {
		this.title = title;
		this.ranked = ranked;
		this.vanillaName = vanillaName;
		this.text = text;
		this.effects = List.of(effects);
	}

	public PotionValues config() {
		return PrimordialConfig.get().potions().get(id);
	}

	public boolean instant() {
		return config().length() == PotionValues.Length.INSTANT;
	}

	static Optional<PotionKind> byId(String id) {
		return Arrays.stream(values()).filter(kind -> kind.id.equals(id)).findFirst();
	}
}
