package obujekuto.primordial.rarity;

import java.util.List;

/**
 * One mob modifier: its display name, what it does, its value and unit, roll weight, the mobs it can roll on and the
 * lowest danger (0 to 1) it rolls at. A mob has it or doesn't, always at this value. Loaded from mob_modifiers.json;
 * values are already validated.
 */
public record MobModifier(String id, String name, String description, double value, String unit, int weight, boolean enabled, List<String> mobs, double fromDanger) {
}
