package obujekuto.primordial.mob;

import obujekuto.primordial.core.config.Range;

/** Elements, resistances and the caps and timings of combat modifiers, shared by items and mobs. */
public record CombatConfig(
		@Range(min = 0, max = 10) double mobElementMult,
		@Range(min = 0, max = 1) double secondaryElementShare,
		@Range(min = 1, max = 60) double fireSeconds,
		@Range(min = 1, max = 60) double poisonSeconds,
		@Range(min = 1, max = 60) double witherSeconds,
		@Range(min = 1, max = 60) double frostSeconds,
		@Range(min = 0, max = 20) int fireSpread,
		@Range(min = 0, max = 1) double poisonHealing,
		@Range(min = 0, max = 1) double frostSpeed,
		@Range(min = 0, max = 1) double physicalMainChance,
		@Range(min = 0, max = 1) double resistanceCap,
		@Range(min = 0.1, max = 1000) double armorHalf,
		@Range(min = 0, max = 1) double thornedMaxFraction,
		@Range(min = 0, max = 1000) double vampiricMaxPerSecond,
		@Range(min = 0, max = 600) double markSeconds,
		@Range(min = 0, max = 1) double frostAttackSpeed,
		@Range(min = 0, max = 60) double stunSeconds,
		@Range(min = 0, max = 60) double playerStunSeconds,
		@Range(min = 0, max = 600) double stunImmunitySeconds,
		@Range(min = 0, max = 600) double mobStunImmunitySeconds,
		@Range(min = 0, max = 4) int wardingAmplifier,
		@Range(min = 0, max = 30) double illusoryHitCooldownSeconds,
		@Range(min = 0, max = 600) double etherealSeconds,
		@Range(min = 0, max = 600) double etherealCooldownSeconds) {
}
