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
import obujekuto.primordial.item.ItemModifiers;
import obujekuto.primordial.rarity.ModifierRoll;

public class ItemEffectGameTest {
	private static ItemStack modified(net.minecraft.world.item.Item item, String modifier, double value) {
		ItemStack stack = new ItemStack(item);
		ItemModifiers.apply(stack, 40, List.of(new ModifierRoll(modifier, value)));
		return stack;
	}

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
		ServerPlayer player = playerHolding(helper, modified(Items.IRON_SWORD, "vampiric", 0.5));
		player.setHealth(2);
		Pig pig = pig(helper);
		pig.hurtServer(helper.getLevel(), player.damageSources().playerAttack(player), 4);
		helper.assertValueEqual(player.getHealth(), 2 + 4 * 0.5f, Component.literal("health after a 4 damage hit"));
		helper.succeed();
	}

	@GameTest
	public void brokenWeaponsHaveNoEffects(GameTestHelper helper) {
		ItemStack sword = modified(Items.IRON_SWORD, "vampiric", 0.5);
		sword.setDamageValue(sword.getMaxDamage());
		ServerPlayer player = playerHolding(helper, sword);
		player.setHealth(2);
		pig(helper).hurtServer(helper.getLevel(), player.damageSources().playerAttack(player), 4);
		helper.assertValueEqual(player.getHealth(), 2f, Component.literal("no healing from a Broken sword"));
		helper.succeed();
	}

	@GameTest
	public void venomousPoisonsTheTarget(GameTestHelper helper) {
		ServerPlayer player = playerHolding(helper, modified(Items.IRON_SWORD, "venomous", 3));
		Pig pig = pig(helper);
		pig.hurtServer(helper.getLevel(), player.damageSources().playerAttack(player), 1);
		helper.assertValueEqual(pig.getEffect(MobEffects.POISON).getDuration(), 60, Component.literal("3 seconds of Poison"));
		helper.succeed();
	}

	@GameTest
	public void freezingHitsHaveACooldown(GameTestHelper helper) {
		ServerPlayer player = playerHolding(helper, modified(Items.IRON_SWORD, "freezing", 1));
		Pig pig = pig(helper);
		pig.hurtServer(helper.getLevel(), player.damageSources().playerAttack(player), 1);
		helper.assertTrue(pig.hasEffect(MobEffects.FREEZING), Component.literal("Freezing applied"));
		pig.removeEffect(MobEffects.FREEZING);
		helper.assertTrue(pig.hurtServer(helper.getLevel(), player.damageSources().playerAttack(player), 3), Component.literal("second hit lands"));
		helper.assertFalse(pig.hasEffect(MobEffects.FREEZING), Component.literal("Freezing again within the cooldown"));
		helper.succeed();
	}

	@GameTest
	public void savageAddsToTheCritMultiplier(GameTestHelper helper) {
		ServerPlayer player = playerHolding(helper, modified(Items.IRON_SWORD, "savage", 0.3));
		helper.assertValueEqual(ItemEffects.critMultiplier(1.5f, player), 1.8f, Component.literal("crit multiplier"));
		helper.succeed();
	}

	@GameTest
	public void smeltingTools(GameTestHelper helper) {
		ServerPlayer player = playerHolding(helper, ItemStack.EMPTY);
		ItemStack pickaxe = modified(Items.IRON_PICKAXE, "smelting", 1);
		List<ItemStack> drops = ItemEffects.blockDrops(List.of(new ItemStack(Items.RAW_IRON, 2)), helper.getLevel(), player, pickaxe);
		helper.assertTrue(drops.size() == 1 && drops.get(0).is(Items.IRON_INGOT) && drops.get(0).getCount() == 2, Component.literal("smelted: " + drops));
		helper.succeed();
	}

	@GameTest
	public void paddedElytraSoftenCrashes(GameTestHelper helper) {
		ServerPlayer player = playerHolding(helper, ItemStack.EMPTY);
		player.setItemSlot(EquipmentSlot.CHEST, modified(Items.ELYTRA, "padded", 0.5));
		helper.assertValueEqual(ItemEffects.crashDamage(10, player, player.damageSources().flyIntoWall()), 5f, Component.literal("crash damage"));
		helper.assertValueEqual(ItemEffects.crashDamage(10, player, player.damageSources().generic()), 10f, Component.literal("other damage"));
		helper.succeed();
	}

	@GameTest(maxTicks = 60)
	public void magneticPullsItemsWithinItsRadius(GameTestHelper helper) {
		ServerPlayer player = playerHolding(helper, modified(Items.IRON_PICKAXE, "magnetic", 6));
		player.setPos(helper.absoluteVec(new net.minecraft.world.phys.Vec3(1.5, 2, 1.5)));
		ItemEntity item = new ItemEntity(helper.getLevel(), player.getX() + 4, player.getY(), player.getZ(), new ItemStack(Items.COBBLESTONE));
		helper.getLevel().addFreshEntity(item);
		double start = item.distanceTo(player);
		helper.runAfterDelay(20, () -> {
			helper.assertTrue(item.isRemoved() || item.distanceTo(player) < start - 1, Component.literal("item pulled, distance " + item.distanceTo(player)));
			helper.succeed();
		});
	}
}
