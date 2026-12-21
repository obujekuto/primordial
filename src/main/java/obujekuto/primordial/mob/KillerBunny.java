package obujekuto.primordial.mob;

import net.minecraft.core.component.DataComponents;
import net.minecraft.network.chat.Component;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.ServerLevelAccessor;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.animal.rabbit.Rabbit;
import obujekuto.primordial.core.config.PrimordialConfig;
import obujekuto.primordial.world.WorldConfig;

/**
 * The Killer Bunny: a rabbit of vanilla's evil variant. A rabbit spawning naturally becomes one at killer_bunny_chance
 * where danger is at least killer_bunny_min_danger. It rolls rarity and modifiers from the killer_bunny column.
 */
public final class KillerBunny {
	/** Its column on the Mob modifiers sheet. */
	public static final String MODIFIER_POOL = "killer_bunny";
	/** Vanilla's name for it, which the rabbit gets when it turns. */
	public static final Component NAME = Component.translatable("entity.minecraft.killer_bunny");

	private KillerBunny() {
	}

	public static boolean is(Entity entity) {
		return entity instanceof Rabbit rabbit && rabbit.getVariant() == Rabbit.Variant.EVIL;
	}

	/**
	 * Called for each rabbit spawning naturally or with a new chunk, before it rolls. A new chunk has never been
	 * lived in, so its danger is full outside the spawn area.
	 */
	public static void maybeTurn(Rabbit rabbit, ServerLevelAccessor level) {
		WorldConfig config = PrimordialConfig.get().world();
		BlockPos pos = rabbit.blockPosition();
		double danger = level instanceof ServerLevel serverLevel ? Danger.at(serverLevel, pos) : Danger.inSpawnArea(level.getLevel(), pos) ? 0 : 1;
		if (rabbit.getRandom().nextDouble() < config.killerBunnyChance() && danger >= config.killerBunnyMinDanger()) {
			rabbit.setComponent(DataComponents.RABBIT_VARIANT, Rabbit.Variant.EVIL);
		}
	}
}
