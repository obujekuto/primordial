package obujekuto.primordial;

import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.ExperienceOrb;
import net.minecraft.world.entity.animal.wolf.Wolf;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.portal.TeleportTransition;
import net.minecraft.world.phys.Vec3;
import obujekuto.primordial.core.data.MobData;
import obujekuto.primordial.item.ItemEffects;
import obujekuto.primordial.mob.MobRarity;
import net.fabricmc.fabric.api.gametest.v1.GameTest;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.enchantment.EnchantmentHelper;
import net.minecraft.world.item.enchantment.Enchantments;
import java.util.List;
import net.fabricmc.fabric.api.item.v1.EnchantingContext;
import obujekuto.primordial.item.Elements;
import obujekuto.primordial.item.ItemModifiers;
import obujekuto.primordial.item.VanillaRanks;

public class WolfGameTest {
	@GameTest
	public void wolfArmorTakesWolfEnchantments(GameTestHelper helper) {
		ItemStack armor = new ItemStack(Items.WOLF_ARMOR);
		helper.assertValueEqual(ItemModifiers.type(armor), "wolf_armor", Component.literal("type"));
		helper.assertTrue(armor.canBeEnchantedWith(TestItems.enchantment(helper, "vital"), EnchantingContext.ACCEPTABLE), Component.literal("Vital"));
		helper.assertFalse(armor.canBeEnchantedWith(TestItems.enchantment(helper, "keen"), EnchantingContext.ACCEPTABLE), Component.literal("no Keen"));
		var enchantments = helper.getLevel().registryAccess().lookupOrThrow(Registries.ENCHANTMENT);
		// the vanilla enchantments that do something on a wolf
		for (var copy : List.of(VanillaRanks.BLAST_PROTECTION, VanillaRanks.THORNS, VanillaRanks.UNBREAKING, VanillaRanks.MENDING, VanillaRanks.MELEE_PROTECTION,
				VanillaRanks.PROJECTILE_PROTECTION, VanillaRanks.FEATHER_FALLING, VanillaRanks.SHARPNESS,
				Enchantments.BINDING_CURSE, Enchantments.VANISHING_CURSE)) {
			helper.assertTrue(armor.canBeEnchantedWith(enchantments.getOrThrow(copy), EnchantingContext.ACCEPTABLE), Component.literal(copy.identifier().toString()));
		}
		helper.assertTrue(armor.isEnchantable(), Component.literal("enchanting table"));
		helper.succeed();
	}

	@GameTest(maxTicks = 40)
	public void wolfArmorEnchantmentsWorkOnTheWolf(GameTestHelper helper) {
		var wolf = helper.spawn(EntityTypes.WOLF, new BlockPos(1, 2, 1));
		double health = wolf.getMaxHealth();
		double armorPoints = wolf.getAttributeValue(Attributes.ARMOR);
		ItemStack armor = TestItems.enchanted(helper, Items.WOLF_ARMOR, 10, "vital", "reinforced", "poison_protection");
		wolf.setItemSlot(EquipmentSlot.BODY, armor);
		helper.runAfterDelay(2, () -> {
			helper.assertTrue(wolf.getMaxHealth() > health, Component.literal("Vital: " + health + " → " + wolf.getMaxHealth()));
			helper.assertTrue(wolf.getAttributeValue(Attributes.ARMOR) > armorPoints + 3, Component.literal("Reinforced on top of the armor"));
			helper.assertTrue(Elements.resistance(wolf, Elements.Element.POISON) > 0, Component.literal("Poison Protection"));
			helper.succeed();
		});
	}

	@GameTest
	public void vanillaCopiesWorkOnWolfArmor(GameTestHelper helper) {
		var wolf = helper.spawn(EntityTypes.WOLF, new BlockPos(1, 2, 1));
		var blast = wolf.damageSources().explosion(null, null);
		helper.assertValueEqual(EnchantmentHelper.getDamageProtection(helper.getLevel(), wolf, blast), 0f, Component.literal("no protection unenchanted"));
		ItemStack armor = TestItems.enchanted(helper, Items.WOLF_ARMOR, 5, "blast_protection", "thorns");
		wolf.setItemSlot(EquipmentSlot.BODY, armor);
		helper.assertTrue(EnchantmentHelper.getDamageProtection(helper.getLevel(), wolf, blast) > 0, Component.literal("Blast Protection counts in the body slot"));
		helper.assertValueEqual(armor.getEnchantments().size(), 2, Component.literal("Blast Protection and Thorns stay on"));
		helper.succeed();
	}

	/** A tamed, common wolf in the armor. */
	private static Wolf dog(GameTestHelper helper, ServerPlayer owner, ItemStack armor) {
		Wolf wolf = helper.spawn(EntityTypes.WOLF, new BlockPos(1, 2, 1));
		MobRarity.assign(wolf, MobData.COMMON);
		wolf.tame(owner);
		wolf.setItemSlot(EquipmentSlot.BODY, armor);
		return wolf;
	}

	@GameTest
	public void bitesCarryTheArmorsEnchantments(GameTestHelper helper) {
		ServerPlayer owner = helper.makeMockServerPlayerInLevel();
		Wolf wolf = dog(helper, owner, TestItems.enchanted(helper, Items.WOLF_ARMOR, 10, "marking", "sharpness", "venomous"));
		var target = helper.spawn(EntityTypes.IRON_GOLEM, new BlockPos(3, 2, 3));
		MobRarity.assign(target, MobData.COMMON);
		wolf.doHurtTarget(helper.getLevel(), target);
		helper.assertTrue(target.hasEffect(MobEffects.GLOWING), Component.literal("the bite marks"));
		helper.assertTrue(Math.abs(ItemEffects.markedDamage(10, target) - 13) < 1e-4, Component.literal("everyone hits a marked target 30% harder"));
		float lost = target.getMaxHealth() - target.getHealth();
		helper.assertTrue(lost > 8, Component.literal("4 bite, 4 Sharpness and poison: " + lost));
		helper.succeed();
	}

	@GameTest
	public void wolfArmorSoftensHitsAndBreaks(GameTestHelper helper) {
		ServerPlayer owner = helper.makeMockServerPlayerInLevel();
		ItemStack plain = new ItemStack(Items.WOLF_ARMOR);
		ItemStack protective = TestItems.enchanted(helper, Items.WOLF_ARMOR, 10, "melee_protection");
		var zombie = helper.spawn(EntityTypes.ZOMBIE, new BlockPos(3, 2, 3));
		MobRarity.assign(zombie, MobData.COMMON);
		var hit = helper.getLevel().damageSources().mobAttack(zombie);
		Wolf wolf = dog(helper, owner, plain);
		Wolf guarded = dog(helper, owner, protective);
		// worn armor counts from the next tick
		helper.runAfterDelay(2, () -> {
			wolf.hurtServer(helper.getLevel(), hit, 20);
			guarded.hurtServer(helper.getLevel(), hit, 20);
			helper.assertTrue(plain.getDamageValue() < 20 && plain.getDamageValue() > 0, Component.literal("armor points save durability: " + plain.getDamageValue()));
			helper.assertTrue(protective.getDamageValue() < plain.getDamageValue(), Component.literal("Melee Protection saves more: " + protective.getDamageValue()));
			helper.assertValueEqual(wolf.getHealth(), wolf.getMaxHealth(), Component.literal("health behind armor"));
			plain.setDamageValue(plain.getMaxDamage());
			// harder than the last hit, so its cooldown lets the difference through
			wolf.hurtServer(helper.getLevel(), hit, 40);
			helper.assertTrue(wolf.getHealth() < wolf.getMaxHealth(), Component.literal("Broken armor takes no hits"));
			helper.succeed();
		});
	}

	@GameTest
	public void ownersAndPlantsSpareDogs(GameTestHelper helper) {
		ServerPlayer owner = helper.makeMockServerPlayerInLevel();
		ServerPlayer other = helper.makeMockServerPlayerInLevel();
		Wolf wolf = dog(helper, owner, ItemStack.EMPTY);
		wolf.setOrderedToSit(true);
		var sources = helper.getLevel().damageSources();
		helper.assertFalse(wolf.hurtServer(helper.getLevel(), sources.playerAttack(owner), 5), Component.literal("owner"));
		helper.assertFalse(wolf.hurtServer(helper.getLevel(), sources.cactus(), 1), Component.literal("cactus"));
		helper.assertTrue(wolf.isOrderedToSit(), Component.literal("keeps sitting"));
		helper.assertTrue(wolf.hurtServer(helper.getLevel(), sources.playerAttack(other), 5), Component.literal("someone else"));
		helper.succeed();
	}

	@GameTest(maxTicks = 400)
	public void dogsHealOutOfAFight(GameTestHelper helper) {
		Wolf wolf = dog(helper, helper.makeMockServerPlayerInLevel(), ItemStack.EMPTY);
		wolf.setOrderedToSit(true);
		wolf.hurtServer(helper.getLevel(), helper.getLevel().damageSources().generic(), 10);
		float hurt = wolf.getHealth();
		helper.runAfterDelay(150, () -> helper.assertValueEqual(wolf.getHealth(), hurt, Component.literal("not yet")));
		helper.runAfterDelay(300, () -> {
			helper.assertTrue(wolf.getHealth() > hurt, Component.literal("healing"));
			helper.succeed();
		});
	}

	@GameTest(maxTicks = 100)
	public void dogsFollowThroughPortals(GameTestHelper helper) {
		ServerPlayer owner = helper.makeMockServerPlayerInLevel();
		Wolf wolf = dog(helper, owner, new ItemStack(Items.WOLF_ARMOR));
		Wolf sitting = dog(helper, owner, ItemStack.EMPTY);
		sitting.setOrderedToSit(true);
		var nether = helper.getLevel().getServer().getLevel(Level.NETHER);
		owner.teleport(new TeleportTransition(nether, new Vec3(0.5, 200, 0.5), Vec3.ZERO, 0, 0, TeleportTransition.DO_NOTHING));
		helper.onEachTick(() -> owner.setOnGround(true));
		helper.succeedWhen(() -> {
			var arrived = nether.getEntity(wolf.getUUID());
			helper.assertTrue(arrived instanceof Wolf dog && dog.isOwnedBy(owner) && dog.getBodyArmorItem().is(Items.WOLF_ARMOR), Component.literal("the dog came along"));
			helper.assertFalse(sitting.isRemoved(), Component.literal("the sitting one stayed"));
			arrived.discard();
		});
	}

	@GameTest
	public void spareXpMendsTheDogsArmor(GameTestHelper helper) {
		ServerPlayer owner = helper.makeMockServerPlayerInLevel();
		owner.snapTo(helper.absoluteVec(new Vec3(2, 2, 2)));
		ItemStack armor = TestItems.enchanted(helper, Items.WOLF_ARMOR, 10, "mending");
		armor.setDamageValue(30);
		dog(helper, owner, armor);
		var orb = new ExperienceOrb(helper.getLevel(), owner.getX(), owner.getY(), owner.getZ(), 20);
		owner.takeXpDelay = 0;
		orb.playerTouch(owner);
		helper.assertValueEqual(armor.getDamageValue(), 0, Component.literal("30 durability from 10 XP"));
		helper.assertValueEqual(owner.totalExperience, 10, Component.literal("the rest goes to the owner"));
		helper.succeed();
	}

	@GameTest(maxTicks = 300)
	public void dogsCatchUpFromUnloadedChunks(GameTestHelper helper) {
		ServerPlayer owner = helper.makeMockServerPlayerInLevel();
		Wolf wolf = dog(helper, owner, ItemStack.EMPTY);
		BlockPos far = helper.absolutePos(BlockPos.ZERO).offset(3000, 100, 0);
		// long enough away for chunks without a ticket to stop ticking, then somewhere to stand
		owner.teleportTo(far.getX() + 0.5, far.getY(), far.getZ() + 0.5);
		helper.runAfterDelay(120, () -> BlockPos.betweenClosed(far.offset(-4, -1, -4), far.offset(4, -1, 4))
				.forEach(pos -> helper.getLevel().setBlockAndUpdate(pos, net.minecraft.world.level.block.Blocks.STONE.defaultBlockState())));
		helper.onEachTick(() -> {
			owner.setDeltaMovement(Vec3.ZERO);
			owner.snapTo(far.getX() + 0.5, far.getY(), far.getZ() + 0.5);
		});
		helper.succeedWhen(() -> helper.assertTrue(helper.getTick() > 120 && wolf.distanceTo(owner) < 12, Component.literal("still " + wolf.distanceTo(owner) + " blocks away")));
	}
}
