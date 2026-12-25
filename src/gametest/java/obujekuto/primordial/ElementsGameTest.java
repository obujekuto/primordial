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
import obujekuto.primordial.item.Elements;
import obujekuto.primordial.item.ItemEffects;

public class ElementsGameTest {
	private static Holder<Enchantment> enchantment(GameTestHelper helper, Identifier id) {
		return helper.getLevel().registryAccess().lookupOrThrow(Registries.ENCHANTMENT).getOrThrow(ResourceKey.create(Registries.ENCHANTMENT, id));
	}

	@GameTest
	public void elementsFollowTheHitAndPoisonNeverKills(GameTestHelper helper) {
		var player = helper.makeMockServerPlayerInLevel();
		var pig = helper.spawnWithNoFreeWill(EntityTypes.PIG, new BlockPos(1, 2, 1));
		ItemStack sword = new ItemStack(Items.IRON_SWORD);
		sword.enchant(enchantment(helper, Primordial.id("withering")), 10);
		player.setItemInHand(InteractionHand.MAIN_HAND, sword);
		pig.hurtServer(helper.getLevel(), player.damageSources().playerAttack(player), 4);
		helper.assertValueEqual(pig.getHealth(), 4f, Component.literal("a 4 damage hit and wither X's 2 more"));

		var poisoned = helper.spawnWithNoFreeWill(EntityTypes.PIG, new BlockPos(1, 2, 3));
		poisoned.setHealth(5.5f);
		ItemStack dagger = new ItemStack(Items.IRON_SWORD);
		dagger.enchant(enchantment(helper, Primordial.id("venomous")), 10);
		player.setItemInHand(InteractionHand.MAIN_HAND, dagger);
		poisoned.hurtServer(helper.getLevel(), player.damageSources().playerAttack(player), 4);
		helper.assertValueEqual(poisoned.getHealth(), 1f, Component.literal("poison stops the pig at 1 health"));
		helper.succeed();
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
			helper.assertValueEqual(ItemEffects.meleeProtection(10, pig, melee), 8.4f, Component.literal("16% at IV against " + melee.getMsgId()));
		}
		var arrow = new Arrow(level, zombie, new ItemStack(Items.ARROW), null);
		for (var other : List.of(sources.arrow(arrow, zombie), sources.explosion(zombie, zombie), sources.fall(), sources.cactus(), sources.lava(),
				sources.magic(), sources.thorns(zombie), sources.drown())) {
			helper.assertValueEqual(ItemEffects.meleeProtection(10, pig, other), 10f, Component.literal("nothing against " + other.getMsgId()));
		}
		helper.succeed();
	}

	@GameTest
	public void twoPiecesReachTheCap(GameTestHelper helper) {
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
		helper.assertTrue(Math.abs(ItemEffects.meleeProtection(10, pig, hit) - 2) < 1e-4, Component.literal("two Melee Protection X pieces: 80%"));
		helper.assertTrue(Math.abs(EnchantmentHelper.getDamageProtection(level, pig, arrow) - 20) < 1e-4,
				Component.literal("two Projectile Protection X pieces are exactly vanilla's cap of 20 points, 80%"));
		for (var source : List.of(hit, arrow)) {
			helper.assertTrue(Math.abs(ItemEffects.protectedKnockback(1, pig, source) - 0.2) < 1e-6, Component.literal("80% less knockback from " + source.getMsgId()));
		}
		helper.assertValueEqual(ItemEffects.protectedKnockback(1, pig, level.damageSources().thorns(zombie)), 1.0, Component.literal("other knockback whole"));
		var solo = helper.spawnWithNoFreeWill(EntityTypes.PIG, new BlockPos(1, 2, 3));
		ItemStack helmet = new ItemStack(Items.IRON_HELMET);
		helmet.enchant(protection, 5);
		solo.setItemSlot(EquipmentSlot.HEAD, helmet);
		helper.assertTrue(Math.abs(ItemEffects.meleeProtection(10, solo, hit) - 8) < 1e-4, Component.literal("one piece at V: 20%"));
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
		husk.getAttribute(Attributes.ARMOR).setBaseValue(0);
		ItemStack sword = new ItemStack(Items.IRON_SWORD);
		sword.enchant(enchantment(helper, Primordial.id("fire_aspect")), 10);
		player.setItemInHand(InteractionHand.MAIN_HAND, sword);
		husk.hurtServer(helper.getLevel(), player.damageSources().playerAttack(player), 4);
		helper.assertValueEqual(husk.getHealth(), 16f, Component.literal("Fire Aspect adds nothing against a Husk"));
		helper.succeed();
	}

	@GameTest
	public void countersCutTheirDamageAndKeepEffectsOff(GameTestHelper helper) {
		var level = helper.getLevel();
		var player = helper.makeMockServerPlayerInLevel();
		ItemStack sword = new ItemStack(Items.IRON_SWORD);
		sword.enchant(enchantment(helper, Primordial.id("venomous")), 10);
		player.setItemInHand(InteractionHand.MAIN_HAND, sword);
		var hardened = proof(helper, "hardened");
		hardened.hurtServer(level, player.damageSources().playerAttack(player), 4);
		helper.assertValueEqual(hardened.getHealth(), (float) (8 - 4 * (1 - value("hardened"))), Component.literal("less than 4 physical, all of 2 poison"));
		helper.assertTrue(hardened.hasEffect(MobEffects.POISON), Component.literal("Hardened can be poisoned"));

		var poisonproof = proof(helper, "poisonproof");
		poisonproof.hurtServer(level, player.damageSources().playerAttack(player), 4);
		helper.assertTrue(Math.abs(poisonproof.getHealth() - (6 - 2 * (1 - value("poisonproof")))) < 1e-3, Component.literal("4 physical and less than 2 poison, health " + poisonproof.getHealth()));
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
		helper.succeed();
	}

	private static double value(String modifier) {
		return obujekuto.primordial.core.config.PrimordialConfig.get().mobModifiers().get(modifier).value();
	}

	private static net.minecraft.world.entity.animal.pig.Pig proof(GameTestHelper helper, String modifier) {
		var pig = helper.spawnWithNoFreeWill(EntityTypes.PIG, new BlockPos(1, 2, 1));
		obujekuto.primordial.mob.MobRarity.assign(pig, new obujekuto.primordial.core.data.MobData(obujekuto.primordial.rarity.Rarity.UNCOMMON,
				List.of(modifier)));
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
