package obujekuto.primordial.loot;

import java.util.List;
import java.util.concurrent.ThreadLocalRandom;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.ItemStack;
import net.fabricmc.fabric.api.entity.event.v1.ServerLivingEntityEvents;
import net.fabricmc.fabric.api.loot.v3.LootTableEvents;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.level.storage.loot.parameters.LootContextParams;
import net.minecraft.world.phys.Vec3;
import obujekuto.primordial.core.config.PrimordialConfig;
import obujekuto.primordial.core.data.MobData;
import obujekuto.primordial.core.data.PrimordialData;
import obujekuto.primordial.level.MobLevels;

/** Modified items and shards from player kills, a roll for each player who earned it, and modified items in naturally generated chests. */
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
			List<ServerPlayer> earners = KillRules.dropEarners(mob, source);
			MobData data = mob.getAttached(PrimordialData.MOB);
			if (earners.isEmpty() || data == null) {
				return;
			}
			var config = PrimordialConfig.get();
			int maxLevel = config.player().maxLevel();
			double multiplier = config.loot().dropMult() * KillRules.fatigueMultiplier(mob);
			ThreadLocalRandom random = ThreadLocalRandom.current();
			// each earner rolls on their own, and only they can pick up what they got
			for (ServerPlayer earner : earners) {
				if (random.nextDouble() < config.loot().itemDropChance(data.level(), maxLevel) * multiplier) {
					dropFor(earner, mob, level, ModifiedGear.create(data.dropLevel(), level.registryAccess(), random));
				}
				config.loot().shardDrop(data.level(), maxLevel).ifPresent(drop -> {
					if (random.nextDouble() < drop.getValue() * multiplier) {
						dropFor(earner, mob, level, ShardItems.shard(drop.getKey(), 1));
					}
				});
			}
		});
		LootTableEvents.MODIFY_DROPS.register((table, context, drops) -> {
			Vec3 origin = context.getOptional(LootContextParams.ORIGIN);
			boolean chest = table.unwrapKey().map(key -> key.identifier().getPath().startsWith("chests/")).orElse(false);
			if (!chest || origin == null || !PrimordialConfig.get().systems().loot()
					|| context.getRandom().nextDouble() >= PrimordialConfig.get().loot().chestItemChance()) {
				return;
			}
			int level = MobLevels.levelAt(context.getLevel(), BlockPos.containing(origin), context.getRandom());
			drops.add(ModifiedGear.create(level, context.getLevel().registryAccess(), ThreadLocalRandom.current()));
		});
	}
}
