package obujekuto.primordial.mob;

import java.util.Collections;
import java.util.Map;
import java.util.Set;
import java.util.WeakHashMap;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.ConversionParams;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.level.Level;

/**
 * Naturally spawned overworld zombies and skeletons that roll an element become the vanilla variant that looks it:
 * frost skeletons Strays, poison skeletons Bogged, fire skeletons Parched; frost zombies Frostbites, fire zombies
 * Husks. Spawner and structure mobs keep their model.
 */
public final class ElementModels {
	private static final Map<EntityType<?>, Map<String, EntityType<? extends Mob>>> MODELS = Map.of(
			EntityTypes.SKELETON, Map.of("frostbitten", EntityTypes.STRAY, "venomous", EntityTypes.BOGGED, "fiery", EntityTypes.PARCHED),
			EntityTypes.ZOMBIE, Map.of("frostbitten", EntityTypes.FROSTBITE, "fiery", EntityTypes.HUSK));
	private static final Set<Mob> NATURAL = Collections.newSetFromMap(new WeakHashMap<>());

	private ElementModels() {
	}

	/** Called by the natural spawner for each mob it creates. */
	public static void markNatural(Mob mob) {
		NATURAL.add(mob);
	}

	/** After the mob's roll: swaps its model on the next tick, keeping its level and modifiers. */
	public static void match(Mob mob, ServerLevel level) {
		if (!NATURAL.remove(mob) || level.dimension() != Level.OVERWORLD) {
			return;
		}
		String element = MobModifiers.mainElement(mob);
		EntityType<? extends Mob> model = element == null ? null : MODELS.getOrDefault(mob.getType(), Map.of()).get(element);
		if (model != null) {
			level.getServer().execute(() -> {
				if (mob.isAlive()) {
					mob.convertTo(model, ConversionParams.single(mob, true, true), converted -> {
					});
				}
			});
		}
	}
}
