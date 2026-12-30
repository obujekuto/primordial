package obujekuto.primordial.brewing;

import net.fabricmc.fabric.api.loot.v3.LootTableEvents;
import net.minecraft.util.RandomSource;
import obujekuto.primordial.core.config.PrimordialConfig;
import obujekuto.primordial.mixin.brewing.LootContextAccessor;

/** What each level of Luck does beyond vanilla's fishing: loot rolled twice now and then. Bad Luck is negative. */
public final class LuckRolls {
	private static boolean rollingAgain;

	private LuckRolls() {
	}

	/** Chests and vaults. Registered last, so the second roll gets everything the first did. */
	public static void register() {
		LootTableEvents.MODIFY_DROPS.register((table, context, drops) -> {
			if (rollingAgain || !table.unwrapKey().map(key -> key.identifier().getPath().startsWith("chests/")).orElse(false)
					|| !twice(context.getLuck(), context.getRandom())) {
				return;
			}
			rollingAgain = true;
			try {
				drops.addAll(table.value().getRandomItems(((LootContextAccessor) context).primordial$params()));
			} finally {
				rollingAgain = false;
			}
		});
	}

	public static boolean twice(double luck, RandomSource random) {
		return luck > 0 && random.nextDouble() < luck * PrimordialConfig.get().brewing().luckLootTwice();
	}

	/** How many times a killed mob's drops are rolled: once, or by Luck twice, or by Bad Luck never. */
	public static int mobRolls(double luck, RandomSource random) {
		return luck == 0 || random.nextDouble() >= Math.abs(luck) * PrimordialConfig.get().brewing().luckLootTwice() ? 1 : luck > 0 ? 2 : 0;
	}
}
