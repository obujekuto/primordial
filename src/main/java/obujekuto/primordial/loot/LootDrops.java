package obujekuto.primordial.loot;

import java.util.concurrent.ThreadLocalRandom;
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

/** Modified items and shards from player kills, and modified items in naturally generated chests. */
public final class LootDrops {
	private LootDrops() {
	}

	public static void register() {
		ServerLivingEntityEvents.AFTER_DEATH.register((entity, source) -> {
			if (!(entity instanceof Mob mob) || !(entity.level() instanceof ServerLevel level) || !PrimordialConfig.get().systems().loot()) {
				return;
			}
			ServerPlayer earner = KillRules.dropEarner(mob, source);
			MobData data = mob.getAttached(PrimordialData.MOB);
			if (earner == null || data == null) {
				return;
			}
			var config = PrimordialConfig.get();
			int maxLevel = config.player().maxLevel();
			double multiplier = config.loot().dropMult() * KillRules.fatigueMultiplier(mob);
			ThreadLocalRandom random = ThreadLocalRandom.current();
			if (random.nextDouble() < config.loot().itemDropChance(data.level(), maxLevel) * multiplier) {
				mob.spawnAtLocation(level, ModifiedGear.create(data.dropLevel(), level.registryAccess(), random));
			}
			config.loot().shardDrop(data.level(), maxLevel).ifPresent(drop -> {
				if (random.nextDouble() < drop.getValue() * multiplier) {
					mob.spawnAtLocation(level, ShardItems.shard(drop.getKey(), 1));
				}
			});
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
