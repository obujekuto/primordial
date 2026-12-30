package obujekuto.primordial.mob;

/**
 * The hit one mob is evened out toward as its rarity rises, from damage_targets.json, before difficulty. A melee hit is
 * compared with the mob's attack damage, which counts its weapon; a shot with {@code rangedHit}. A target of 0 keeps
 * the mob's own damage.
 */
public record DamageTarget(double meleeTarget, double rangedTarget, double rangedHit) {
}
