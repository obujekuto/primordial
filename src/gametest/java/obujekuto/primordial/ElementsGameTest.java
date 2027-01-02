package obujekuto.primordial;

import java.util.List;
import net.fabricmc.fabric.api.gametest.v1.GameTest;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Holder;
import net.minecraft.core.registries.Registries;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.network.chat.Component;
import net.minecraft.network.protocol.game.ServerboundPlayerLoadedPacket;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.projectile.arrow.Arrow;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.enchantment.Enchantment;
import net.minecraft.world.item.enchantment.EnchantmentHelper;
import net.minecraft.world.level.GameType;
import obujekuto.primordial.item.Defense;
import obujekuto.primordial.item.Elements;
import obujekuto.primordial.item.ItemEffects;

public class ElementsGameTest {
	private static Holder<Enchantment> enchantment(GameTestHelper helper, Identifier id) {
		return helper.getLevel().registryAccess().lookupOrThrow(Registries.ENCHANTMENT).getOrThrow(ResourceKey.create(Registries.ENCHANTMENT, id));
	}

	private static net.minecraft.server.level.ServerPlayer attacker(GameTestHelper helper, String element, int rank) {
		var player = helper.makeMockServerPlayerInLevel();
		ItemStack sword = new ItemStack(Items.IRON_SWORD);
		sword.enchant(enchantment(helper, Primordial.id(element)), rank);
		player.setItemInHand(InteractionHand.MAIN_HAND, sword);
		return player;
	}

	/** A Common mob without armor and with room to be hurt. */
	private static <T extends net.minecraft.world.entity.Mob> T target(GameTestHelper helper, net.minecraft.world.entity.EntityType<T> type, int x, int z) {
		T mob = helper.spawnWithNoFreeWill(type, new BlockPos(x, 2, z));
		obujekuto.primordial.mob.MobRarity.assign(mob, obujekuto.primordial.core.data.MobData.COMMON);
		mob.getAttribute(Attributes.MAX_HEALTH).setBaseValue(100);
		mob.setHealth(100);
		return mob;
	}

	private static void close(double actual, double expected, String what) {
		if (Math.abs(actual - expected) > 0.02) {
			throw new net.minecraft.gametest.framework.GameTestAssertException(Component.literal(what + ": " + actual + ", expected " + expected), 0);
		}
	}

	private static double share(String enchantment) {
		var config = obujekuto.primordial.core.config.PrimordialConfig.get();
		return config.itemModifiers().getOrDefault(enchantment, config.vanillaEnchants().get(enchantment)).max();
	}

	@GameTest(maxTicks = 300)
	public void elementsDealTheirShareOverTime(GameTestHelper helper) {
		var level = helper.getLevel();
		int x = 1;
		for (String element : List.of("fire_aspect", "venomous", "withering", "frostbitten")) {
			var player = attacker(helper, element, 10);
			var cow = target(helper, EntityTypes.COW, x, 1);
			x += 2;
			cow.hurtServer(level, player.damageSources().playerAttack(player), 10);
			close(cow.getHealth(), 90, element + " adds nothing to the hit");
			helper.runAfterDelay(30, () -> helper.assertTrue(cow.getHealth() < 90, Component.literal(element + " started")));
			helper.runAfterDelay(260, () -> close(cow.getHealth(), 90 - 10 * share(element), element + " in total"));
		}
		helper.runAfterDelay(261, helper::succeed);
	}

	@GameTest(maxTicks = 300)
	public void elementsFollowTheDamageAfterArmorAndEveryHitCounts(GameTestHelper helper) {
		var level = helper.getLevel();
		var player = attacker(helper, "withering", 10);
		var pig = target(helper, EntityTypes.PIG, 1, 1);
		pig.getAttribute(Attributes.ARMOR).setBaseValue(15);
		pig.hurtServer(level, player.damageSources().playerAttack(player), 10);
		double first = 100 - pig.getHealth();
		helper.assertTrue(first < 9, Component.literal("armor cuts the hit"));
		helper.runAfterDelay(25, () -> {
			double before = pig.getHealth();
			pig.hurtServer(level, player.damageSources().playerAttack(player), 10);
			close(before - pig.getHealth(), first, "a wither tick takes nothing off the next hit");
		});
		helper.runAfterDelay(290, () -> {
			close(pig.getHealth(), 100 - 2 * first * (1 + share("withering")), "both hits' wither");
			helper.succeed();
		});
	}

	@GameTest(maxTicks = 160)
	public void poisonNeverKillsAndWeakensHealing(GameTestHelper helper) {
		var level = helper.getLevel();
		var player = attacker(helper, "venomous", 10);
		var pig = target(helper, EntityTypes.PIG, 1, 1);
		pig.setHealth(12);
		pig.hurtServer(level, player.damageSources().playerAttack(player), 10);
		helper.runAfterDelay(100, () -> {
			close(pig.getHealth(), 1, "poison stops at 1 health");
			pig.heal(10);
			close(pig.getHealth(), 6, "half the healing");
			pig.removeEffect(MobEffects.POISON);
		});
		helper.runAfterDelay(105, () -> {
			double before = pig.getHealth();
			pig.heal(10);
			close(pig.getHealth(), before + 10, "milk ends it");
			helper.succeed();
		});
	}

	@GameTest(maxTicks = 100)
	public void fireSpreadsOnceToMonstersOnly(GameTestHelper helper) {
		var level = helper.getLevel();
		var player = attacker(helper, "fire_aspect", 10);
		var first = target(helper, EntityTypes.CREEPER, 3, 3);
		var touching = target(helper, EntityTypes.CREEPER, 3, 3);
		var cow = target(helper, EntityTypes.COW, 3, 3);
		var away = target(helper, EntityTypes.CREEPER, 6, 6);
		// the hit would throw it against the one further away in some worlds
		first.getAttribute(Attributes.KNOCKBACK_RESISTANCE).setBaseValue(1);
		first.hurtServer(level, player.damageSources().playerAttack(player), 10);
		helper.runAfterDelay(40, () -> {
			helper.assertTrue(first.isOnFire() && touching.isOnFire(), Component.literal("the touching creeper burns"));
			helper.assertTrue(touching.getHealth() < 100, Component.literal("and is hurt"));
			helper.assertFalse(cow.isOnFire() || away.isOnFire(), Component.literal("animals and mobs further away don't"));
			first.clearFire();
		});
		helper.runAfterDelay(42, () -> {
			double before = first.getHealth();
			helper.runAfterDelay(40, () -> {
				close(first.getHealth(), before, "water puts it out");
				helper.succeed();
			});
		});
	}

	@GameTest(maxTicks = 40)
	public void frostSlowsByRank(GameTestHelper helper) {
		var level = helper.getLevel();
		var weak = target(helper, EntityTypes.COW, 1, 1);
		var strong = target(helper, EntityTypes.COW, 4, 4);
		double speed = weak.getAttributeValue(Attributes.MOVEMENT_SPEED);
		var one = attacker(helper, "frostbitten", 5);
		var two = attacker(helper, "frostbitten", 10);
		weak.hurtServer(level, one.damageSources().playerAttack(one), 5);
		strong.hurtServer(level, two.damageSources().playerAttack(two), 5);
		helper.runAfterDelay(10, () -> {
			helper.assertTrue(Math.abs(weak.getAttributeValue(Attributes.MOVEMENT_SPEED) / speed - 0.9) < 1e-3, Component.literal("10% slower at V"));
			helper.assertTrue(Math.abs(strong.getAttributeValue(Attributes.MOVEMENT_SPEED) / speed - 0.8) < 1e-3, Component.literal("20% slower at X"));
			helper.succeed();
		});
	}

	@GameTest
	public void meleeProtectionCutsOnlyMelee(GameTestHelper helper) {
		// pigs get no modifiers, so no resistances of their own
		var pig = helper.spawnWithNoFreeWill(EntityTypes.PIG, new BlockPos(1, 2, 1));
		pig.setHealth(10);
		ItemStack chestplate = new ItemStack(Items.DIAMOND_CHESTPLATE);
		chestplate.enchant(enchantment(helper, Primordial.id("melee_protection")), 4);
		pig.setItemSlot(EquipmentSlot.CHEST, chestplate);
		var level = helper.getLevel();
		var wither = new net.minecraft.world.damagesource.DamageSource(level.registryAccess().lookupOrThrow(Registries.DAMAGE_TYPE)
				.getOrThrow(ResourceKey.create(Registries.DAMAGE_TYPE, Primordial.id("wither"))));
		pig.hurtServer(level, wither, 4);
		helper.assertValueEqual(pig.getHealth(), 6f, Component.literal("a wither hit ignores armor and Melee Protection"));
		var zombie = helper.spawnWithNoFreeWill(EntityTypes.ZOMBIE, new BlockPos(3, 2, 3));
		var player = helper.makeMockServerPlayerInLevel();
		var sources = level.damageSources();
		for (var melee : List.of(sources.mobAttack(zombie), sources.playerAttack(player), sources.sting(zombie))) {
			close(helper, Defense.absorb(pig, 10, melee), 10 * 10 / 18.0, "8 defense at IV against " + melee.getMsgId());
		}
		var arrow = new Arrow(level, zombie, new ItemStack(Items.ARROW), null);
		for (var other : List.of(sources.arrow(arrow, zombie), sources.explosion(zombie, zombie), sources.fall(), sources.cactus(), sources.lava(),
				sources.magic(), sources.thorns(zombie), sources.drown())) {
			helper.assertValueEqual(Defense.absorb(pig, 10, other), 10f, Component.literal("nothing against " + other.getMsgId()));
		}
		helper.succeed();
	}

	private static void close(GameTestHelper helper, double value, double expected, String what) {
		helper.assertTrue(Math.abs(value - expected) < 0.01, Component.literal(what + ": " + value + ", expected " + expected));
	}

	@GameTest
	public void armorBlocksTheSameShareOfEveryHit(GameTestHelper helper) {
		var level = helper.getLevel();
		var pig = helper.spawnWithNoFreeWill(EntityTypes.PIG, new BlockPos(1, 2, 1));
		pig.getAttribute(Attributes.MAX_HEALTH).setBaseValue(20);
		var hit = level.damageSources().mobAttack(helper.spawnWithNoFreeWill(EntityTypes.ZOMBIE, new BlockPos(3, 2, 3)));
		pig.getAttribute(Attributes.ARMOR).setBaseValue(15);
		close(helper, Defense.absorb(pig, 5, hit), 2, "iron takes 60% off a small hit");
		close(helper, Defense.absorb(pig, 64.5f, level.damageSources().explosion(null, null)), 25.8, "and off a creeper's on Hard");
		pig.getAttribute(Attributes.ARMOR).setBaseValue(20);
		close(helper, Defense.absorb(pig, 64.5f, hit), 21.5, "netherite takes two thirds off");
		var player = helper.makeMockServerPlayerInLevel();
		ItemStack mace = new ItemStack(Items.MACE);
		mace.enchant(enchantment(helper, Primordial.id("breach")), 10);
		player.setItemInHand(net.minecraft.world.InteractionHand.MAIN_HAND, mace);
		close(helper, Defense.absorb(pig, 9, level.damageSources().playerAttack(player)), 5, "Breach X ignores 60% of the armor");
		helper.succeed();
	}

	@GameTest
	public void protectionsAddToArmor(GameTestHelper helper) {
		var level = helper.getLevel();
		var pig = helper.spawnWithNoFreeWill(EntityTypes.PIG, new BlockPos(1, 2, 1));
		var protection = enchantment(helper, Primordial.id("melee_protection"));
		var zombie = helper.spawnWithNoFreeWill(EntityTypes.ZOMBIE, new BlockPos(3, 2, 3));
		var hit = level.damageSources().mobAttack(zombie);
		var arrow = level.damageSources().arrow(new Arrow(level, zombie, new ItemStack(Items.ARROW), null), zombie);
		for (var slot : List.of(EquipmentSlot.HEAD, EquipmentSlot.CHEST, EquipmentSlot.LEGS, EquipmentSlot.FEET)) {
			ItemStack piece = new ItemStack(Items.IRON_BOOTS);
			piece.enchant(slot == EquipmentSlot.HEAD || slot == EquipmentSlot.CHEST ? protection : enchantment(helper, Primordial.id("projectile_protection")), 10);
			pig.setItemSlot(slot, piece);
		}
		helper.assertTrue(Math.abs(Defense.absorb(pig, 5, hit) - 1) < 1e-4, Component.literal("two Melee Protection X pieces: 40 defense, 80%"));
		helper.assertTrue(Math.abs(Defense.absorb(pig, 5, arrow) - 1) < 1e-4, Component.literal("two Projectile Protection X pieces: 80%"));
		helper.assertValueEqual(EnchantmentHelper.getDamageProtection(level, pig, arrow), 0f, Component.literal("nothing left of vanilla's own protection"));
		for (var source : List.of(hit, arrow)) {
			helper.assertTrue(Math.abs(ItemEffects.protectedKnockback(1, pig, source) - 0.2) < 1e-6, Component.literal("80% less knockback from " + source.getMsgId()));
		}
		helper.assertValueEqual(ItemEffects.protectedKnockback(1, pig, level.damageSources().thorns(zombie)), 1.0, Component.literal("other knockback whole"));
		var solo = helper.spawnWithNoFreeWill(EntityTypes.PIG, new BlockPos(1, 2, 3));
		ItemStack helmet = new ItemStack(Items.IRON_HELMET);
		helmet.enchant(protection, 5);
		solo.setItemSlot(EquipmentSlot.HEAD, helmet);
		helper.assertTrue(Math.abs(Defense.absorb(solo, 5, hit) - 2.5) < 1e-4, Component.literal("one piece at V: 10 defense, 50%"));
		ItemStack boots = new ItemStack(Items.IRON_BOOTS);
		boots.enchant(enchantment(helper, Primordial.id("feather_falling")), 10);
		pig.setItemSlot(EquipmentSlot.FEET, boots);
		helper.assertValueEqual(EnchantmentHelper.getDamageProtection(level, pig, level.damageSources().fall()), 15f,
				Component.literal("Feather Falling X boots: 60%"));
		helper.succeed();
	}

	@GameTest
	public void protectionsResistTheirElement(GameTestHelper helper) {
		var player = helper.makeMockServerPlayerInLevel();
		ItemStack chestplate = new ItemStack(Items.IRON_CHESTPLATE);
		chestplate.enchant(enchantment(helper, Primordial.id("poison_protection")), 10);
		player.setItemSlot(EquipmentSlot.CHEST, chestplate);
		helper.assertValueEqual(Elements.resistance(player, Elements.Element.POISON), 0.4, Component.literal("Poison Protection X"));
		for (EquipmentSlot slot : List.of(EquipmentSlot.LEGS, EquipmentSlot.FEET)) {
			ItemStack piece = new ItemStack(Items.IRON_BOOTS);
			piece.enchant(enchantment(helper, Primordial.id("fire_protection")), 10);
			player.setItemSlot(slot, piece);
		}
		helper.assertValueEqual(Elements.resistance(player, Elements.Element.FIRE), 0.8, Component.literal("two Fire Protection X pieces hit the cap"));
		var zombie = helper.spawnWithNoFreeWill(EntityTypes.ZOMBIE, new BlockPos(1, 2, 1));
		helper.assertValueEqual(Elements.resistance(zombie, Elements.Element.POISON), 1.0, Component.literal("undead ignore poison"));
		helper.succeed();
	}

	@GameTest(maxTicks = 100)
	public void fireProtectionCutsFireOnPlayers(GameTestHelper helper) {
		var player = helper.makeMockServerPlayerInLevel();
		// mock players are creative, and no player can be hurt before their client has loaded the world
		player.setGameMode(GameType.SURVIVAL);
		player.connection.handleAcceptPlayerLoad(new ServerboundPlayerLoadedPacket());
		for (var slot : List.of(EquipmentSlot.HEAD, EquipmentSlot.FEET)) {
			ItemStack piece = new ItemStack(Items.IRON_BOOTS);
			piece.enchant(enchantment(helper, Primordial.id("fire_protection")), 10);
			player.setItemSlot(slot, piece);
		}
		helper.runAfterDelay(61, () -> {
			player.setHealth(20);
			player.hurtServer(helper.getLevel(), helper.getLevel().damageSources().onFire(), 10);
			helper.assertTrue(Math.abs(player.getHealth() - 18) < 1e-3, Component.literal("10 fire damage becomes 2, health " + player.getHealth()));
			helper.succeed();
		});
	}

	@GameTest
	public void mobsAreImmuneToTheirKindsElement(GameTestHelper helper) {
		for (var kind : java.util.Map.ofEntries(
				java.util.Map.entry(EntityTypes.HUSK, Elements.Element.FIRE), java.util.Map.entry(EntityTypes.PARCHED, Elements.Element.FIRE),
				java.util.Map.entry(EntityTypes.BLAZE, Elements.Element.FIRE), java.util.Map.entry(EntityTypes.MAGMA_CUBE, Elements.Element.FIRE),
				java.util.Map.entry(EntityTypes.GHAST, Elements.Element.FIRE), java.util.Map.entry(EntityTypes.BOGGED, Elements.Element.POISON),
				java.util.Map.entry(EntityTypes.CAVE_SPIDER, Elements.Element.POISON), java.util.Map.entry(EntityTypes.STRAY, Elements.Element.FROST),
				java.util.Map.entry(EntityTypes.FROSTBITE, Elements.Element.FROST), java.util.Map.entry(EntityTypes.WITHER_SKELETON, Elements.Element.WITHER),
				java.util.Map.entry(EntityTypes.WITHER, Elements.Element.WITHER)).entrySet()) {
			var mob = (net.minecraft.world.entity.LivingEntity) kind.getKey().create(helper.getLevel(), net.minecraft.world.entity.EntitySpawnReason.COMMAND);
			helper.assertValueEqual(Elements.resistance(mob, kind.getValue()), 1.0, Component.literal(kind.getKey() + " against " + kind.getValue()));
		}
		var player = helper.makeMockServerPlayerInLevel();
		var husk = helper.spawnWithNoFreeWill(EntityTypes.HUSK, new BlockPos(1, 2, 1));
		obujekuto.primordial.mob.MobRarity.assign(husk, obujekuto.primordial.core.data.MobData.COMMON);
		// it may have spawned with a rarity and its extra health
		husk.setHealth(husk.getMaxHealth());
		husk.getAttribute(Attributes.ARMOR).setBaseValue(0);
		ItemStack sword = new ItemStack(Items.IRON_SWORD);
		sword.enchant(enchantment(helper, Primordial.id("fire_aspect")), 10);
		player.setItemInHand(InteractionHand.MAIN_HAND, sword);
		husk.hurtServer(helper.getLevel(), player.damageSources().playerAttack(player), 4);
		helper.assertValueEqual(husk.getHealth(), 16f, Component.literal("Fire Aspect adds nothing against a Husk"));
		helper.succeed();
	}

	@GameTest(maxTicks = 200)
	public void countersCutTheirDamageAndKeepEffectsOff(GameTestHelper helper) {
		var level = helper.getLevel();
		var player = helper.makeMockServerPlayerInLevel();
		ItemStack sword = new ItemStack(Items.IRON_SWORD);
		sword.enchant(enchantment(helper, Primordial.id("venomous")), 10);
		player.setItemInHand(InteractionHand.MAIN_HAND, sword);
		var hardened = proof(helper, "hardened");
		hardened.hurtServer(level, player.damageSources().playerAttack(player), 4);
		helper.assertValueEqual(hardened.getHealth(), (float) (hardened.getMaxHealth() - 4 * (1 - value("hardened"))), Component.literal("less than 4 physical"));
		helper.assertTrue(hardened.hasEffect(MobEffects.POISON), Component.literal("Hardened can be poisoned"));
		for (String modifier : List.of("hardened", "arrowproof")) {
			var pig = proof(helper, modifier);
			pig.hurtServer(level, level.damageSources().arrow(new net.minecraft.world.entity.projectile.arrow.Arrow(level, 0, 0, 0, new ItemStack(Items.ARROW), null), player), 4);
			helper.assertValueEqual(pig.getHealth(), (float) (pig.getMaxHealth() - 4 * (modifier.equals("hardened") ? 1 : 1 - value("arrowproof"))), Component.literal(modifier + " against an arrow"));
		}
		var arrowproof = proof(helper, "arrowproof");
		arrowproof.hurtServer(level, player.damageSources().playerAttack(player), 4);
		helper.assertValueEqual(arrowproof.getHealth(), arrowproof.getMaxHealth() - 4, Component.literal("Arrowproof against melee"));

		var poisonproof = proof(helper, "poisonproof");
		poisonproof.hurtServer(level, player.damageSources().playerAttack(player), 4);
		helper.assertFalse(poisonproof.hasEffect(MobEffects.POISON), Component.literal("poisoned"));
		var witherproof = proof(helper, "witherproof");
		witherproof.addEffect(new MobEffectInstance(MobEffects.WITHER, 100));
		helper.assertFalse(witherproof.hasEffect(MobEffects.WITHER), Component.literal("withered"));
		var frostproof = proof(helper, "frostproof");
		frostproof.addEffect(new MobEffectInstance(MobEffects.FREEZING, 100));
		helper.assertFalse(frostproof.hasEffect(MobEffects.FREEZING), Component.literal("freezing"));
		helper.assertFalse(frostproof.hurtServer(level, level.damageSources().freeze(), 1), Component.literal("hurt by powder snow"));
		var fireproof = proof(helper, "fireproof");
		fireproof.igniteForSeconds(5);
		helper.assertFalse(fireproof.isOnFire(), Component.literal("burning"));
		helper.runAfterDelay(140, () -> {
			close(poisonproof.getHealth(), poisonproof.getMaxHealth() - 4 * (1 + share("venomous") * (1 - value("poisonproof"))), "a little of the poison");
			helper.succeed();
		});
	}

	private static double value(String modifier) {
		return obujekuto.primordial.core.config.PrimordialConfig.get().mobModifiers().get(modifier).value();
	}

	private static net.minecraft.world.entity.animal.pig.Pig proof(GameTestHelper helper, String modifier) {
		var pig = helper.spawnWithNoFreeWill(EntityTypes.PIG, new BlockPos(1, 2, 1));
		obujekuto.primordial.mob.MobRarity.assign(pig, new obujekuto.primordial.core.data.MobData(obujekuto.primordial.rarity.Rarity.UNCOMMON,
				List.of(modifier)));
		pig.setHealth(pig.getMaxHealth());
		return pig;
	}

	@GameTest
	public void frostSlowsAttacks(GameTestHelper helper) {
		var player = helper.makeMockServerPlayerInLevel();
		double before = player.getAttributeValue(Attributes.ATTACK_SPEED);
		player.addEffect(new MobEffectInstance(MobEffects.FREEZING, 100));
		helper.assertTrue(player.getAttributeValue(Attributes.ATTACK_SPEED) < before, Component.literal("attack speed while freezing"));
		helper.succeed();
	}
}
