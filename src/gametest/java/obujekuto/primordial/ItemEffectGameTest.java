package obujekuto.primordial;

import java.util.List;
import net.fabricmc.fabric.api.gametest.v1.GameTest;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.entity.animal.pig.Pig;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.level.GameType;
import obujekuto.primordial.item.ItemEffects;

public class ItemEffectGameTest {
	private static ServerPlayer playerHolding(GameTestHelper helper, ItemStack weapon) {
		ServerPlayer player = helper.makeMockServerPlayerInLevel();
		player.setGameMode(GameType.SURVIVAL);
		player.setItemInHand(InteractionHand.MAIN_HAND, weapon);
		return player;
	}

	private static Pig pig(GameTestHelper helper) {
		return helper.spawn(EntityTypes.PIG, new BlockPos(1, 2, 1));
	}

	@GameTest
	public void vampiricHealsAShareOfDamageDealt(GameTestHelper helper) {
		ItemStack sword = TestItems.enchanted(helper, Items.IRON_SWORD, 10, "vampiric");
		ServerPlayer player = playerHolding(helper, sword);
		player.setHealth(2);
		Pig pig = pig(helper);
		pig.hurtServer(helper.getLevel(), player.damageSources().playerAttack(player), 4);
		helper.assertValueEqual(player.getHealth(), 2 + 4 * 0.15f, Component.literal("health after a 4 damage hit at rank X"));
		helper.succeed();
	}

	@GameTest
	public void vampiricHealsOnlyRealDamageUpToACap(GameTestHelper helper) {
		ServerPlayer player = playerHolding(helper, TestItems.enchanted(helper, Items.IRON_SWORD, 10, "vampiric"));
		player.setHealth(2);
		Pig pig = pig(helper);
		float pigHealth = pig.getHealth();
		pig.hurtServer(helper.getLevel(), player.damageSources().playerAttack(player), 1000);
		helper.assertTrue(Math.abs(player.getHealth() - (2 + pigHealth * 0.15f)) < 1e-4, Component.literal("overkill heals nothing: " + player.getHealth()));
		player.setHealth(2);
		for (int i = 0; i < 20; i++) {
			pig(helper).hurtServer(helper.getLevel(), player.damageSources().playerAttack(player), 1000);
		}
		double cap = obujekuto.primordial.core.config.PrimordialConfig.get().levels().vampiricMaxPerSecond();
		helper.assertTrue(player.getHealth() <= 2 + cap + 1e-4, Component.literal("at most " + cap + " a second: " + player.getHealth()));
		helper.succeed();
	}

	@GameTest
	public void brokenWeaponsHaveNoEffects(GameTestHelper helper) {
		ItemStack sword = TestItems.enchanted(helper, Items.IRON_SWORD, 10, "vampiric");
		sword.setDamageValue(sword.getMaxDamage());
		ServerPlayer player = playerHolding(helper, sword);
		player.setHealth(2);
		pig(helper).hurtServer(helper.getLevel(), player.damageSources().playerAttack(player), 4);
		helper.assertValueEqual(player.getHealth(), 2f, Component.literal("no healing from a Broken sword"));
		helper.succeed();
	}

	@GameTest
	public void venomousPoisonsTheTarget(GameTestHelper helper) {
		ServerPlayer player = playerHolding(helper, TestItems.enchanted(helper, Items.IRON_SWORD, 1, "venomous"));
		Pig pig = pig(helper);
		pig.hurtServer(helper.getLevel(), player.damageSources().playerAttack(player), 1);
		helper.assertValueEqual(pig.getEffect(MobEffects.POISON).getDuration(), 48, Component.literal("2.4 seconds of Poison at rank I"));
		helper.succeed();
	}

	@GameTest
	public void freezingHitsHaveACooldown(GameTestHelper helper) {
		ServerPlayer player = playerHolding(helper, TestItems.enchanted(helper, Items.IRON_SWORD, 10, "frostbitten"));
		Pig pig = pig(helper);
		pig.hurtServer(helper.getLevel(), player.damageSources().playerAttack(player), 1);
		helper.assertTrue(pig.hasEffect(MobEffects.FREEZING), Component.literal("Freezing applied"));
		pig.removeEffect(MobEffects.FREEZING);
		helper.assertTrue(pig.hurtServer(helper.getLevel(), player.damageSources().playerAttack(player), 3), Component.literal("second hit lands"));
		helper.assertFalse(pig.hasEffect(MobEffects.FREEZING), Component.literal("Freezing again within the cooldown"));
		helper.succeed();
	}

	@GameTest
	public void mendingTakesXpOnlyFromProgressInTheLevel(GameTestHelper helper) {
		ItemStack pickaxe = new ItemStack(Items.IRON_PICKAXE);
		pickaxe.enchant(helper.getLevel().registryAccess().lookupOrThrow(net.minecraft.core.registries.Registries.ENCHANTMENT)
				.getOrThrow(net.minecraft.world.item.enchantment.Enchantments.MENDING), 5);
		pickaxe.setDamageValue(100);
		ServerPlayer player = playerHolding(helper, pickaxe);
		player.experienceLevel = 5;
		player.experienceProgress = 0;
		var orb = new net.minecraft.world.entity.ExperienceOrb(helper.getLevel(), 0, 0, 0, 10);
		orb.playerTouch(player);
		helper.assertTrue(player.getMainHandItem().getDamageValue() < 100, Component.literal("pickaxe repaired"));
		helper.assertValueEqual(player.experienceLevel, 5, Component.literal("level kept"));
		helper.assertTrue(player.experienceProgress < 1e-4, Component.literal("repair used the XP: progress " + player.experienceProgress));
		helper.succeed();
	}

	@GameTest
	public void savageAddsToTheCritMultiplier(GameTestHelper helper) {
		ServerPlayer player = playerHolding(helper, TestItems.enchanted(helper, Items.IRON_SWORD, 10, "savage"));
		helper.assertValueEqual(ItemEffects.critMultiplier(1.5f, player), 2f, Component.literal("crit multiplier at rank X"));
		helper.succeed();
	}

	@GameTest
	public void smeltingTools(GameTestHelper helper) {
		ServerPlayer player = playerHolding(helper, ItemStack.EMPTY);
		ItemStack pickaxe = TestItems.enchanted(helper, Items.IRON_PICKAXE, TestItems.certain("smelting"), "smelting");
		List<ItemStack> drops = ItemEffects.blockDrops(List.of(new ItemStack(Items.RAW_IRON, 2)), helper.getLevel(), player, pickaxe);
		helper.assertTrue(drops.size() == 1 && drops.get(0).is(Items.IRON_NUGGET) && drops.get(0).getCount() == 2, Component.literal("smelted: " + drops));
		helper.succeed();
	}


	@GameTest(maxTicks = 60)
	public void magneticPullsItemsWithinItsRadius(GameTestHelper helper) {
		ServerPlayer player = playerHolding(helper, TestItems.enchanted(helper, Items.IRON_PICKAXE, 10, "magnetic"));
		player.setPos(helper.absoluteVec(new net.minecraft.world.phys.Vec3(1.5, 2, 1.5)));
		ItemEntity item = new ItemEntity(helper.getLevel(), player.getX() + 4, player.getY(), player.getZ(), new ItemStack(Items.COBBLESTONE));
		helper.getLevel().addFreshEntity(item);
		double start = item.distanceTo(player);
		helper.runAfterDelay(20, () -> {
			helper.assertTrue(item.isRemoved() || item.distanceTo(player) < start - 1, Component.literal("item pulled, distance " + item.distanceTo(player)));
			helper.succeed();
		});
	}

	@GameTest
	public void executingHitsHarderBelowAThirdOfHealth(GameTestHelper helper) {
		ServerPlayer player = playerHolding(helper, TestItems.enchanted(helper, Items.IRON_SWORD, 10, "executing"));
		Pig pig = pig(helper);
		helper.assertValueEqual(ItemEffects.executeDamage(10, pig, player.damageSources().playerAttack(player)), 10f, Component.literal("healthy pig"));
		pig.setHealth(pig.getMaxHealth() * 0.2f);
		helper.assertValueEqual(ItemEffects.executeDamage(10, pig, player.damageSources().playerAttack(player)), 14f, Component.literal("wounded pig at rank X"));
		helper.succeed();
	}

	@GameTest
	public void resilientShortensHarmfulEffects(GameTestHelper helper) {
		ServerPlayer player = playerHolding(helper, ItemStack.EMPTY);
		player.setItemSlot(EquipmentSlot.CHEST, TestItems.enchanted(helper, Items.IRON_CHESTPLATE, 10, "resilient"));
		player.addEffect(new net.minecraft.world.effect.MobEffectInstance(MobEffects.POISON, 100));
		player.addEffect(new net.minecraft.world.effect.MobEffectInstance(MobEffects.SPEED, 100));
		helper.assertValueEqual(player.getEffect(MobEffects.POISON).getDuration(), 60, Component.literal("Poison 40% shorter at rank X"));
		helper.assertValueEqual(player.getEffect(MobEffects.SPEED).getDuration(), 100, Component.literal("Speed untouched"));
		helper.succeed();
	}

	@GameTest(maxTicks = 40)
	public void nightsightHelmetsGiveNightVision(GameTestHelper helper) {
		ServerPlayer player = playerHolding(helper, ItemStack.EMPTY);
		player.setItemSlot(EquipmentSlot.HEAD, TestItems.enchanted(helper, Items.IRON_HELMET, 1, "nightsight"));
		helper.succeedWhen(() -> helper.assertTrue(player.hasEffect(MobEffects.NIGHT_VISION), Component.literal("Night Vision")));
	}
}
