package obujekuto.primordial.loot;

import java.util.List;
import java.util.concurrent.ThreadLocalRandom;
import net.fabricmc.fabric.api.entity.event.v1.ServerLivingEntityEvents;
import net.fabricmc.fabric.api.loot.v3.LootTableEvents;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.storage.loot.parameters.LootContextParams;
import net.minecraft.world.phys.Vec3;
import obujekuto.primordial.core.config.PrimordialConfig;
import obujekuto.primordial.core.data.MobData;
import obujekuto.primordial.core.data.PrimordialData;
import obujekuto.primordial.mob.Danger;
import obujekuto.primordial.rarity.Rarity;

/**
 * Enchanted books from Rare and stronger player kills, a roll for each player who earned it (Legendary mobs always
 * drop one, with an enchantment at rank X); enchanted gear and books in naturally generated chests, rarer where it's
 * more dangerous. Mobs drop gear only the vanilla way, from what they wear.
 */
public final class LootDrops {
	private LootDrops() {
	}

	private static void dropFor(ServerPlayer earner, Mob mob, ServerLevel level, ItemStack stack) {
		ItemEntity item = mob.spawnAtLocation(level, stack);
		if (item != null) {
			item.setTarget(earner.getUUID());
		}
	}

	public static void register() {
		ServerLivingEntityEvents.AFTER_DEATH.register((entity, source) -> {
			if (!(entity instanceof Mob mob) || !(entity.level() instanceof ServerLevel level) || !PrimordialConfig.get().systems().loot()) {
				return;
			}
			MobData data = mob.getAttached(PrimordialData.MOB);
			if (data == null || data.rarity().compareTo(Rarity.RARE) < 0) {
				return;
			}
			List<ServerPlayer> earners = KillRules.dropEarners(mob, source);
			LootConfig config = PrimordialConfig.get().loot();
			double chance = switch (data.rarity()) {
				case RARE -> config.bookChanceRare();
				case EPIC -> config.bookChanceEpic();
				default -> 1;
			} * config.dropMult() * KillRules.fatigueMultiplier(mob);
			// a book a tier below the mob's or at it, half and half
			Rarity low = Rarity.values()[data.rarity().ordinal() - 1];
			ThreadLocalRandom random = ThreadLocalRandom.current();
			// each earner rolls on their own, and only they can pick up what they got
			for (ServerPlayer earner : earners) {
				if (data.rarity() != Rarity.LEGENDARY && random.nextDouble() >= chance) {
					continue;
				}
				Rarity rarity = random.nextBoolean() ? data.rarity() : low;
				dropFor(earner, mob, level, data.rarity() == Rarity.LEGENDARY ? ModifiedGear.legendaryBook(rarity, level.registryAccess(), random)
						: ModifiedGear.book(rarity, level.registryAccess(), random));
				obujekuto.primordial.advancement.Advancements.grant(earner, "treasure/book");
			}
		});
		LootTableEvents.MODIFY_DROPS.register((table, context, drops) -> {
			Vec3 origin = context.getOptional(LootContextParams.ORIGIN);
			boolean chest = table.unwrapKey().map(key -> key.identifier().getPath().startsWith("chests/")).orElse(false);
			if (!chest || origin == null || !PrimordialConfig.get().systems().loot()
					|| context.getRandom().nextDouble() >= PrimordialConfig.get().loot().chestItemChance()) {
				return;
			}
			// Uncommon in settled land, Rare more often the wilder it is, and Epic now and then in the wildest
			double danger = Danger.at(context.getLevel(), BlockPos.containing(origin));
			ThreadLocalRandom random = ThreadLocalRandom.current();
			Rarity rarity = danger >= 0.9 && random.nextDouble() < 0.25 ? Rarity.EPIC : random.nextDouble() < danger ? Rarity.RARE : Rarity.UNCOMMON;
			var registries = context.getLevel().registryAccess();
			drops.add(random.nextBoolean() ? ModifiedGear.gear(rarity, registries, random) : ModifiedGear.book(rarity, registries, random));
		});
	}
}
