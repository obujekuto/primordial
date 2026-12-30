package obujekuto.primordial.loot;

import java.util.Comparator;
import java.util.Map;
import java.util.concurrent.ThreadLocalRandom;
import net.fabricmc.fabric.api.entity.event.v1.ServerLivingEntityEvents;
import net.fabricmc.fabric.api.loot.v3.LootTableEvents;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.boss.enderdragon.EnderDragon;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.storage.loot.parameters.LootContextParams;
import net.minecraft.world.phys.Vec3;
import obujekuto.primordial.brewing.LuckyDrops;
import obujekuto.primordial.core.config.PrimordialConfig;
import obujekuto.primordial.core.data.MobData;
import obujekuto.primordial.core.data.PrimordialData;
import obujekuto.primordial.rarity.Rarity;

/**
 * Enchanted books from Rare and stronger mobs a player killed, on the ground like any drop (Legendary mobs always drop
 * one, with an enchantment at rank X); enchanted gear and books in naturally generated chests, rarer in more
 * dangerous structures, and sealed gear in the dangerous ones. Mobs drop gear only the vanilla way, from what they wear.
 */
public final class LootDrops {
	private LootDrops() {
	}

	/**
	 * How dangerous the structure a chest loot table belongs to is, from chest_danger.json: the longest listed id the
	 * table's id starts with, so chests/bastion covers every bastion chest but chests/bastion_treasure's own entry wins.
	 */
	public static double chestDanger(Identifier table) {
		return PrimordialConfig.get().chestDanger().entrySet().stream().filter(entry -> table.toString().startsWith(entry.getKey()))
				.max(Comparator.comparingInt(entry -> entry.getKey().length())).map(Map.Entry::getValue)
				.orElse(PrimordialConfig.get().loot().chestDangerOther());
	}

	public static void register() {
		ServerLivingEntityEvents.AFTER_DEATH.register((entity, source) -> {
			if (!(entity instanceof Mob mob) || !(entity.level() instanceof ServerLevel level) || !PrimordialConfig.get().systems().loot()) {
				return;
			}
			MobData data = mob.getAttached(PrimordialData.MOB);
			if (data == null || data.rarity().compareTo(Rarity.RARE) < 0 || !(mob.getLastHurtByPlayer() instanceof ServerPlayer player)) {
				return;
			}
			LootConfig config = PrimordialConfig.get().loot();
			double chance = switch (data.rarity()) {
				case RARE -> config.bookChanceRare();
				case EPIC -> config.bookChanceEpic();
				default -> 1;
			} * config.dropMult() * KillRules.fatigueMultiplier(mob);
			ThreadLocalRandom random = ThreadLocalRandom.current();
			// a Legendary mob's book is certain, whatever the killer's Luck
			int rolls = Math.max(((LuckyDrops) mob).primordial$dropRolls(), data.rarity() == Rarity.LEGENDARY ? 1 : 0);
			for (int roll = 0; roll < rolls; roll++) {
				if (data.rarity() != Rarity.LEGENDARY && random.nextDouble() >= chance) {
					continue;
				}
				// a book a tier below the mob's or at it, half and half
				Rarity rarity = random.nextBoolean() ? data.rarity() : Rarity.values()[data.rarity().ordinal() - 1];
				ItemEntity book = mob.spawnAtLocation(level, data.rarity() == Rarity.LEGENDARY ? ModifiedGear.legendaryBook(rarity, level.registryAccess(), random)
						: ModifiedGear.book(rarity, level.registryAccess(), random));
				if (book != null && mob instanceof EnderDragon) {
					// on the exit portal, where its elytra lands: the dragon may die over the void
					BlockPos top = level.getHeightmapPos(Heightmap.Types.MOTION_BLOCKING, BlockPos.ZERO);
					book.snapTo(top.getX() + 0.5, top.getY(), top.getZ() + 0.5);
					book.setDeltaMovement(Vec3.ZERO);
				}
				obujekuto.primordial.advancement.Advancements.grant(player, "treasure/book");
			}
		});
		LootTableEvents.MODIFY_DROPS.register((table, context, drops) -> {
			Identifier id = table.unwrapKey().map(ResourceKey::identifier).orElse(null);
			if (id == null || !id.getPath().startsWith("chests/") || !context.hasParameter(LootContextParams.ORIGIN) || !PrimordialConfig.get().systems().loot()) {
				return;
			}
			LootConfig config = PrimordialConfig.get().loot();
			double danger = chestDanger(id);
			ThreadLocalRandom random = ThreadLocalRandom.current();
			var registries = context.getLevel().registryAccess();
			if (danger >= config.chestSealedMinDanger() && random.nextDouble() < config.chestSealedChance()) {
				drops.add(ModifiedGear.sealed(danger >= 0.9 && random.nextBoolean(), registries, random));
			}
			if (random.nextDouble() >= config.chestItemChance()) {
				return;
			}
			// Uncommon in safe structures, Rare more often the more dangerous it is, and Epic now and then in the worst
			Rarity rarity = danger >= 0.9 && random.nextDouble() < 0.25 ? Rarity.EPIC : random.nextDouble() < danger ? Rarity.RARE : Rarity.UNCOMMON;
			drops.add(random.nextBoolean() ? ModifiedGear.gear(rarity, registries, random) : ModifiedGear.book(rarity, registries, random));
		});
	}
}
