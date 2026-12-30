package obujekuto.primordial.brewing;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import net.minecraft.core.Holder;
import net.minecraft.world.effect.MobEffect;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.item.alchemy.PotionContents;
import obujekuto.primordial.core.config.PrimordialConfig;

/** One potion in a bottle; a mix holds several. Rank is 1 to 3, duration step 0 to 3. */
public record Dose(PotionKind kind, int rank, int step) {
	private static final int TURTLE_RESISTANCE = 2;

	int ticks() {
		return kind.instant() ? 1 : PrimordialConfig.get().brewing().seconds(kind.config().length(), step) * 20;
	}

	List<MobEffectInstance> effects() {
		if (kind == PotionKind.TURTLE_MASTER) {
			return List.of(new MobEffectInstance(MobEffects.SLOWNESS, ticks(), 3 - rank), new MobEffectInstance(MobEffects.RESISTANCE, ticks(), TURTLE_RESISTANCE));
		}
		return List.of(new MobEffectInstance(kind.effects.getFirst(), ticks(), rank - 1));
	}

	/** What is in a bottle: vanilla's potions by name, ours by their effects. Empty for water and anything that can't be brewed. */
	public static List<Dose> of(PotionContents contents) {
		if (contents.isPotionWithoutCustomEffects()) {
			String id = contents.potion().get().unwrapKey().orElseThrow().identifier().getPath();
			return PotionKind.byId(id.replaceFirst("^(long|strong)_", ""))
					.map(kind -> List.of(new Dose(kind, id.startsWith("strong_") ? 2 : 1, id.startsWith("long_") ? 1 : 0))).orElse(List.of());
		}
		List<MobEffectInstance> left = new ArrayList<>(contents.customEffects());
		List<Dose> doses = new ArrayList<>();
		Optional<MobEffectInstance> resistance = find(left, MobEffects.RESISTANCE);
		Optional<MobEffectInstance> slowness = find(left, MobEffects.SLOWNESS);
		if (resistance.isPresent() && slowness.isPresent()) {
			left.remove(resistance.get());
			left.remove(slowness.get());
			doses.add(new Dose(PotionKind.TURTLE_MASTER, Math.clamp(3 - slowness.get().getAmplifier(), 1, 3), step(PotionKind.TURTLE_MASTER, slowness.get())));
		}
		for (MobEffectInstance effect : left) {
			Optional<PotionKind> kind = java.util.Arrays.stream(PotionKind.values())
					.filter(k -> k != PotionKind.TURTLE_MASTER && effect.is(k.effects.getFirst())).findFirst();
			if (kind.isEmpty()) {
				return List.of();
			}
			doses.add(new Dose(kind.get(), kind.get().ranked ? Math.clamp(effect.getAmplifier() + 1, 1, 3) : 1, step(kind.get(), effect)));
		}
		return doses;
	}

	private static Optional<MobEffectInstance> find(List<MobEffectInstance> effects, Holder<MobEffect> type) {
		return effects.stream().filter(effect -> effect.is(type)).findFirst();
	}

	/** The duration step closest to how long the effect lasts. */
	private static int step(PotionKind kind, MobEffectInstance effect) {
		int closest = 0;
		for (int step = 1; step <= 3 && !kind.instant(); step++) {
			if (Math.abs(new Dose(kind, 1, step).ticks() - effect.getDuration()) < Math.abs(new Dose(kind, 1, closest).ticks() - effect.getDuration())) {
				closest = step;
			}
		}
		return closest;
	}
}
