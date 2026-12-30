package obujekuto.primordial;

import java.lang.reflect.Field;
import java.util.ArrayList;
import java.util.List;
import java.util.stream.Stream;
import net.fabricmc.fabric.api.gametest.v1.GameTest;
import net.minecraft.core.BlockPos;
import net.minecraft.core.component.DataComponents;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.monster.zombie.Zombie;
import net.minecraft.world.entity.projectile.FishingHook;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.Vec3;
import obujekuto.primordial.core.config.PrimordialConfig;
import obujekuto.primordial.item.FishingEffects;
import obujekuto.primordial.item.ItemEffects;
import obujekuto.primordial.item.ShieldEffects;
import obujekuto.primordial.mob.Stun;
import obujekuto.primordial.player.Travel;
import obujekuto.primordial.rarity.ModifierDefinition;

/** Shield, elytra, fishing rod, wolf armor and crossbow enchantments, and how many each item can take. */
public class GearEnchantmentGameTest {
	private static ServerPlayer player(GameTestHelper helper, ItemStack held) {
		ServerPlayer player = helper.makeMockServerPlayerInLevel();
		player.setGameMode(GameType.SURVIVAL);
		player.setItemInHand(InteractionHand.MAIN_HAND, held);
		player.snapTo(helper.absoluteVec(new Vec3(3.5, 1, 1.5)), 0, 0);
		player.setYHeadRot(0);
		return player;
	}

	/** A mob that stands still 3 blocks in front of the player. */
	private static Zombie zombie(GameTestHelper helper, ServerPlayer player) {
		Zombie zombie = helper.spawnWithNoFreeWill(EntityTypes.ZOMBIE, new BlockPos(3, 1, 4));
		zombie.setNoGravity(true);
		zombie.setPos(player.position().add(0, 0, 3));
		return zombie;
	}

	private static void block(ServerPlayer player, ItemStack shield) {
		ShieldEffects.apply(shield);
		player.setItemInHand(InteractionHand.OFF_HAND, shield);
		player.startUsingItem(InteractionHand.OFF_HAND);
	}

	@GameTest
	public void nothingHasToughness(GameTestHelper helper) {
		for (var item : new net.minecraft.world.item.Item[] {Items.DIAMOND_CHESTPLATE, Items.NETHERITE_CHESTPLATE, Items.DIAMOND_HORSE_ARMOR, Items.NETHERITE_HORSE_ARMOR}) {
			ItemStack stack = new ItemStack(item);
			obujekuto.primordial.item.GearStats.apply(stack);
			var modifiers = stack.get(DataComponents.ATTRIBUTE_MODIFIERS).modifiers();
			helper.assertTrue(modifiers.stream().noneMatch(entry -> entry.attribute().equals(net.minecraft.world.entity.ai.attributes.Attributes.ARMOR_TOUGHNESS))
					&& modifiers.stream().anyMatch(entry -> entry.attribute().equals(net.minecraft.world.entity.ai.attributes.Attributes.ARMOR)), item + " " + modifiers);
		}
		helper.succeed();
	}

	@GameTest
	public void everyItemTakesPlentyOfEnchantments(GameTestHelper helper) {
		var config = PrimordialConfig.get();
		for (String type : ModifierDefinition.ITEM_TYPES) {
			long count = Stream.concat(config.itemModifiers().values().stream(), config.vanillaEnchants().values().stream())
					.filter(modifier -> modifier.enabled() && modifier.weight() > 0 && modifier.rollsOn().contains(type)).count();
			// pickaxe and shovel lost some that played badly, the shield lost Resilient and the fishing rod Marking
			int least = type.equals("pickaxe") || type.equals("shovel") || type.equals("shield") || type.equals("fishing_rod") ? 16 : 17;
			helper.assertTrue(count >= least, type + " takes " + count);
		}
		helper.succeed();
	}

	@GameTest
	public void shieldsBlockSoonerWiderAndOnTheMove(GameTestHelper helper) {
		ItemStack plain = new ItemStack(Items.SHIELD);
		ItemStack shield = TestItems.enchanted(helper, Items.SHIELD, 10, "ready", "wide", "marching");
		ShieldEffects.apply(shield);
		var before = plain.get(DataComponents.BLOCKS_ATTACKS);
		var after = shield.get(DataComponents.BLOCKS_ATTACKS);
		helper.assertTrue(after.blockDelaySeconds() < 1e-6, "no delay at rank X");
		helper.assertValueEqual(after.damageReductions().getFirst().horizontalBlockingAngle(),
				before.damageReductions().getFirst().horizontalBlockingAngle() + 60, "angle at rank X");
		helper.assertTrue(Math.abs(shield.get(DataComponents.USE_EFFECTS).speedMultiplier() - plain.get(DataComponents.USE_EFFECTS).speedMultiplier() * 1.6) < 1e-5, "speed");
		ShieldEffects.apply(plain);
		helper.assertTrue(plain.getComponentsPatch().isEmpty(), "plain shields stay vanilla");
		helper.succeed();
	}

	@GameTest
	public void blockingRepelsStunsAndAvenges(GameTestHelper helper) {
		ServerPlayer player = player(helper, new ItemStack(Items.IRON_SWORD));
		Zombie zombie = zombie(helper, player);
		ItemStack shield = TestItems.enchanted(helper, Items.SHIELD, TestItems.certain("stunning"), "stunning");
		shield.enchant(TestItems.enchantment(helper, "ready"), 10);
		shield.enchant(TestItems.enchantment(helper, "repelling"), 10);
		shield.enchant(TestItems.enchantment(helper, "avenging"), 10);
		block(player, shield);
		// players can't be hurt until their client reports in
		player.connection.handleAcceptPlayerLoad(new net.minecraft.network.protocol.game.ServerboundPlayerLoadedPacket());
		player.hurtServer(helper.getLevel(), player.damageSources().mobAttack(zombie), 4);
		helper.assertValueEqual(player.getHealth(), player.getMaxHealth(), "blocked");
		helper.assertTrue(zombie.getDeltaMovement().z > 0.3, "pushed back: " + zombie.getDeltaMovement());
		helper.assertTrue(Stun.stunned(zombie), "stunned");
		var hit = player.damageSources().playerAttack(player);
		helper.assertValueEqual(ItemEffects.avengingDamage(10, hit), 15f, "first hit after a block at rank X");
		helper.assertValueEqual(ItemEffects.avengingDamage(10, hit), 10f, "second hit");
		helper.succeed();
	}

	@GameTest
	public void resilientStopsAtTheCap(GameTestHelper helper) {
		ServerPlayer player = player(helper, ItemStack.EMPTY);
		for (EquipmentSlot slot : java.util.List.of(EquipmentSlot.HEAD, EquipmentSlot.CHEST, EquipmentSlot.LEGS, EquipmentSlot.FEET)) {
			player.setItemSlot(slot, TestItems.enchanted(helper, Items.IRON_BOOTS, 10, "resilient"));
		}
		player.addEffect(new MobEffectInstance(MobEffects.POISON, 100));
		helper.assertValueEqual(player.getEffect(MobEffects.POISON).getDuration(), 20, "Poison at most 80% shorter");
		helper.succeed();
	}

	@GameTest(maxTicks = 100)
	public void buoyantElytraFlyAgainSooner(GameTestHelper helper) {
		// mock players in a level always count as creative
		var player = net.fabricmc.fabric.api.entity.FakePlayer.get(helper.getLevel(), new com.mojang.authlib.GameProfile(java.util.UUID.randomUUID(), "buoyant"));
		player.setGameMode(GameType.SURVIVAL);
		player.setItemSlot(EquipmentSlot.CHEST, TestItems.enchanted(helper, Items.ELYTRA, 10, "buoyant"));
		Travel.tick(player);
		player.getAbilities().flying = true;
		net.fabricmc.fabric.api.event.player.AttackEntityCallback.EVENT.invoker().interact(player, helper.getLevel(), InteractionHand.MAIN_HAND, player, null);
		helper.assertFalse(player.getAbilities().mayfly, "grounded by attacking");
		helper.runAfterDelay(25, () -> {
			Travel.tick(player);
			helper.assertFalse(player.getAbilities().mayfly, "still grounded");
		});
		helper.runAfterDelay(32, () -> {
			Travel.tick(player);
			helper.assertTrue(player.getAbilities().mayfly, "flies again after half of 3 s");
			helper.succeed();
		});
	}

	@GameTest(maxTicks = 40)
	public void hooksCarryTheRodsEffects(GameTestHelper helper) {
		ItemStack rod = TestItems.enchanted(helper, Items.FISHING_ROD, 10, "crippling", "weakening", "marking", "velocity");
		rod.enchant(TestItems.enchantment(helper, "stunning"), TestItems.certain("stunning"));
		rod.enchant(TestItems.enchantment(helper, "disarming"), TestItems.certain("disarming"));
		ServerPlayer player = player(helper, rod);
		Zombie zombie = zombie(helper, player);
		zombie.setItemSlot(EquipmentSlot.MAINHAND, new ItemStack(Items.IRON_SWORD));
		zombie.setGuaranteedDrop(EquipmentSlot.MAINHAND);
		FishingHook hook = new FishingHook(player, helper.getLevel(), 0, 0);
		player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(Items.FISHING_ROD));
		double plain = new FishingHook(player, helper.getLevel(), 0, 0).getDeltaMovement().length();
		player.setItemInHand(InteractionHand.MAIN_HAND, rod);
		helper.assertTrue(hook.getDeltaMovement().length() > plain * 1.1, "Velocity: " + plain + " → " + hook.getDeltaMovement().length());
		helper.getLevel().addFreshEntity(hook);
		helper.runAfterDelay(15, () -> {
			helper.assertTrue(hook.getHookedIn() == zombie, "hooked");
			helper.assertTrue(zombie.hasEffect(MobEffects.SLOWNESS) && zombie.hasEffect(MobEffects.WEAKNESS) && zombie.hasEffect(MobEffects.GLOWING), "effects");
			helper.assertTrue(Stun.stunned(zombie), "stunned");
			hook.retrieve(rod);
			helper.assertTrue(zombie.getMainHandItem().isEmpty(), "disarmed");
			helper.assertItemEntityPresent(Items.IRON_SWORD);
			helper.succeed();
		});
	}

	@GameTest(maxTicks = 60)
	public void grapplingPullsTheAngler(GameTestHelper helper) {
		ItemStack rod = TestItems.enchanted(helper, Items.FISHING_ROD, 10, "grappling");
		ServerPlayer player = player(helper, rod);
		BlockPos wall = BlockPos.containing(player.position().add(0, 0, 5));
		for (BlockPos pos : BlockPos.betweenClosed(wall.offset(-1, -1, 0), wall.offset(1, 5, 0))) {
			helper.getLevel().setBlockAndUpdate(pos, Blocks.STONE.defaultBlockState());
		}
		rod.use(helper.getLevel(), player, InteractionHand.MAIN_HAND);
		FishingHook hook = player.fishing;
		helper.runAfterDelay(30, () -> {
			double height = hook.getY();
			helper.runAfterDelay(10, () -> {
				helper.assertValueEqual(hook.getY(), height, "the hook holds on to the wall");
				player.setDeltaMovement(Vec3.ZERO);
				rod.use(helper.getLevel(), player, InteractionHand.MAIN_HAND);
				helper.assertTrue(player.getCooldowns().isOnCooldown(rod), "on cooldown");
				helper.assertValueEqual(rod.getDamageValue(), 5, "durability used");
				helper.assertTrue(player.getDeltaMovement().z > 0.3 && player.getDeltaMovement().y >= 0.3, "pulled: " + player.getDeltaMovement());
				helper.succeed();
			});
		});
	}

	private static Field field(String name) {
		try {
			Field field = FishingHook.class.getDeclaredField(name);
			field.setAccessible(true);
			return field;
		} catch (NoSuchFieldException e) {
			throw new IllegalStateException(e);
		}
	}

	/** Reels in a bite with the rod and returns what came up. */
	private static List<ItemStack> reelIn(GameTestHelper helper, ServerPlayer player, ItemStack rod) {
		helper.killAllEntitiesOfClass(net.minecraft.world.entity.item.ItemEntity.class);
		FishingHook hook = new FishingHook(player, helper.getLevel(), 0, 0);
		try {
			field("nibble").setInt(hook, 10);
		} catch (IllegalAccessException e) {
			throw new IllegalStateException(e);
		}
		hook.retrieve(rod);
		List<ItemStack> caught = new ArrayList<>();
		helper.getEntities(EntityTypes.ITEM).forEach(item -> caught.add(item.getItem()));
		return caught;
	}

	@GameTest
	public void discerningRodsCatchNoJunk(GameTestHelper helper) {
		ItemStack rod = TestItems.enchanted(helper, Items.FISHING_ROD, 10, "discerning");
		ServerPlayer player = player(helper, rod);
		for (int i = 0; i < 100; i++) {
			for (ItemStack caught : reelIn(helper, player, rod)) {
				helper.assertFalse(FishingEffects.category(caught).equals("junk"), "junk: " + caught);
			}
		}
		helper.succeed();
	}

	@GameTest
	public void smeltingRodsCookTheCatch(GameTestHelper helper) {
		ItemStack rod = TestItems.enchanted(helper, Items.FISHING_ROD, TestItems.certain("smelting"), "smelting");
		ServerPlayer player = player(helper, rod);
		int cooked = 0;
		for (int i = 0; i < 50; i++) {
			for (ItemStack caught : reelIn(helper, player, rod)) {
				helper.assertFalse(caught.is(Items.COD) || caught.is(Items.SALMON), "raw " + caught);
				cooked += caught.is(Items.COOKED_COD) || caught.is(Items.COOKED_SALMON) ? 1 : 0;
			}
		}
		helper.assertTrue(cooked > 10, cooked + " cooked");
		helper.succeed();
	}

	@GameTest
	public void enrichingRodsGiveMoreXp(GameTestHelper helper) {
		ItemStack rod = TestItems.enchanted(helper, Items.FISHING_ROD, 10, "enriching");
		ServerPlayer player = player(helper, rod);
		for (int i = 0; i < 30; i++) {
			reelIn(helper, player, rod);
		}
		int xp = helper.getEntities(EntityTypes.EXPERIENCE_ORB).stream().mapToInt(orb -> orb.getValue()).max().orElse(0);
		helper.assertTrue(xp > 6, "more than the 6 a catch gives at most: " + xp);
		helper.succeed();
	}

	@GameTest(maxTicks = 1200)
	public void barbedHooksHoldTheBite(GameTestHelper helper) {
		ItemStack rod = TestItems.enchanted(helper, Items.FISHING_ROD, 10, "barbed");
		ServerPlayer player = player(helper, rod);
		for (BlockPos pos : BlockPos.betweenClosed(new BlockPos(0, 0, 0), new BlockPos(7, 3, 7))) {
			boolean edge = pos.getX() % 7 == 0 || pos.getZ() % 7 == 0 || pos.getY() == 0;
			helper.setBlock(pos, edge ? Blocks.STONE : Blocks.WATER);
		}
		player.snapTo(helper.absoluteVec(new Vec3(4, 5, 4)), 0, 90);
		helper.getLevel().addFreshEntity(new FishingHook(player, helper.getLevel(), 0, 400));
		int[] longest = new int[1];
		helper.succeedWhen(() -> {
			for (FishingHook hook : helper.getEntities(EntityTypes.FISHING_BOBBER)) {
				try {
					longest[0] = Math.max(longest[0], field("nibble").getInt(hook));
				} catch (IllegalAccessException e) {
					throw new IllegalStateException(e);
				}
			}
			// 20 to 40 ticks without it, three times that at rank X
			helper.assertTrue(longest[0] >= 59, "bite of " + longest[0] + " ticks");
		});
	}

	@GameTest
	public void wolfArmorAddsToTheBite(GameTestHelper helper) {
		var wolf = helper.spawn(EntityTypes.WOLF, new BlockPos(1, 1, 1));
		obujekuto.primordial.mob.MobRarity.assign(wolf, obujekuto.primordial.core.data.MobData.COMMON); // a rolled Venomous wolf would halve the poison
		wolf.setItemSlot(EquipmentSlot.BODY, TestItems.enchanted(helper, Items.WOLF_ARMOR, 10, "crippling", "weakening", "executing", "resilient"));
		LivingEntity cow = helper.spawn(EntityTypes.COW, new BlockPos(3, 1, 3));
		var bite = wolf.damageSources().mobAttack(wolf);
		cow.hurtServer(helper.getLevel(), bite, 1);
		helper.assertTrue(cow.hasEffect(MobEffects.SLOWNESS) && cow.hasEffect(MobEffects.WEAKNESS), "Crippling and Weakening");
		helper.assertValueEqual(ItemEffects.executeDamage(10, cow, bite), 10f, "healthy cow");
		cow.setHealth(1);
		helper.assertValueEqual(ItemEffects.executeDamage(10, cow, bite), 13f, "wounded cow at rank X");
		wolf.addEffect(new MobEffectInstance(MobEffects.POISON, 100));
		helper.assertValueEqual(wolf.getEffect(MobEffects.POISON).getDuration(), 75, "Resilient");
		helper.succeed();
	}

	@GameTest(maxTicks = 40)
	public void crossbowBoltsStunBurnAndPunch(GameTestHelper helper) {
		ItemStack crossbow = TestItems.enchanted(helper, Items.CROSSBOW, TestItems.certain("stunning"), "stunning");
		crossbow.enchant(TestItems.enchantment(helper, "flame"), 1);
		crossbow.enchant(TestItems.enchantment(helper, "punch"), 10);
		ServerPlayer player = player(helper, crossbow);
		var target = helper.spawnWithNoFreeWill(EntityTypes.COW, new BlockPos(3, 1, 4));
		target.setNoGravity(true);
		target.setPos(player.position().add(0, 0.5, 3));
		// a hit that kills does not stun
		target.getAttribute(net.minecraft.world.entity.ai.attributes.Attributes.MAX_HEALTH).setBaseValue(100);
		target.setHealth(100);
		crossbow.set(DataComponents.CHARGED_PROJECTILES, net.minecraft.world.item.component.ChargedProjectiles.ofNonEmpty(List.of(new ItemStack(Items.ARROW))));
		crossbow.use(helper.getLevel(), player, InteractionHand.MAIN_HAND);
		Vec3 start = target.position();
		boolean[] seen = new boolean[3];
		helper.succeedWhen(() -> {
			seen[0] |= Stun.stunned(target);
			seen[1] |= target.isOnFire();
			seen[2] |= target.position().z - start.z > 0.3;
			helper.assertTrue(seen[0] && seen[1] && seen[2], "stunned " + seen[0] + ", on fire " + seen[1] + ", pushed " + seen[2] + ": " + target.position().subtract(start)
					+ ", health " + target.getHealth());
		});
	}

	@GameTest(maxTicks = 40)
	public void multishotsExtraBoltsHitTheSameTarget(GameTestHelper helper) {
		ItemStack crossbow = TestItems.enchanted(helper, Items.CROSSBOW, 10, "multishot");
		ServerPlayer player = player(helper, crossbow);
		var target = helper.spawnWithNoFreeWill(EntityTypes.COW, new BlockPos(3, 1, 4));
		target.setNoGravity(true);
		target.setPos(player.position().add(0, 0.7, 3));
		target.getAttribute(net.minecraft.world.entity.ai.attributes.Attributes.MAX_HEALTH).setBaseValue(100);
		target.setHealth(100);
		crossbow.set(DataComponents.CHARGED_PROJECTILES, net.minecraft.world.item.component.ChargedProjectiles.ofNonEmpty(java.util.Collections.nCopies(3, new ItemStack(Items.ARROW))));
		crossbow.use(helper.getLevel(), player, InteractionHand.MAIN_HAND);
		// 7 to 11 for the first bolt, 4 to 6 for each extra one
		helper.succeedWhen(() -> helper.assertTrue(target.getHealth() <= 85, "three bolts did " + (100 - target.getHealth())));
	}
}
