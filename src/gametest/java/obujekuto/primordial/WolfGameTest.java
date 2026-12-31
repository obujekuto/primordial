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
import obujekuto.primordial.item.Defense;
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
				VanillaRanks.DEPTH_STRIDER, VanillaRanks.SOUL_SPEED, VanillaRanks.RESPIRATION)) {
			helper.assertTrue(armor.canBeEnchantedWith(enchantments.getOrThrow(copy), EnchantingContext.ACCEPTABLE), Component.literal(copy.identifier().toString()));
		}
		for (var curse : List.of(Enchantments.BINDING_CURSE, Enchantments.VANISHING_CURSE)) {
			helper.assertFalse(armor.canBeEnchantedWith(enchantments.getOrThrow(curse), EnchantingContext.ACCEPTABLE), Component.literal(curse.identifier().toString()));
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
		helper.assertValueEqual(Defense.absorb(wolf, 1, blast), 1f, Component.literal("no protection unenchanted"));
		ItemStack armor = TestItems.enchanted(helper, Items.WOLF_ARMOR, 5, "blast_protection", "thorns");
		wolf.setItemSlot(EquipmentSlot.BODY, armor);
		helper.assertTrue(Math.abs(Defense.absorb(wolf, 1, blast) - 0.5) < 0.01, Component.literal("Blast Protection counts in the body slot"));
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
		helper.assertTrue(lost >= 8 && target.hasEffect(MobEffects.POISON), Component.literal("4 bite, 4 Sharpness, and poison to come: " + lost));
		helper.succeed();
	}

	/** The health a dog in this armor loses to a hit from a common zombie. */
	private static float lost(GameTestHelper helper, Wolf wolf, float damage) {
		var zombie = helper.spawn(EntityTypes.ZOMBIE, new BlockPos(3, 2, 3));
		MobRarity.assign(zombie, MobData.COMMON);
		wolf.hurtServer(helper.getLevel(), helper.getLevel().damageSources().mobAttack(zombie), damage);
		return wolf.getMaxHealth() - wolf.getHealth();
	}

	@GameTest
	public void wolfArmorWorksLikePlayerArmor(GameTestHelper helper) {
		ServerPlayer owner = helper.makeMockServerPlayerInLevel();
		ItemStack plain = new ItemStack(Items.WOLF_ARMOR);
		ItemStack broken = new ItemStack(Items.WOLF_ARMOR);
		broken.setDamageValue(broken.getMaxDamage());
		Wolf wolf = dog(helper, owner, plain);
		Wolf reinforced = dog(helper, owner, TestItems.enchanted(helper, Items.WOLF_ARMOR, 10, "reinforced"));
		Wolf guarded = dog(helper, owner, TestItems.enchanted(helper, Items.WOLF_ARMOR, 10, "melee_protection"));
		Wolf soft = dog(helper, owner, TestItems.enchanted(helper, Items.WOLF_ARMOR, 10, "feather_falling"));
		Wolf bare = dog(helper, owner, broken);
		// worn armor counts from the next tick
		helper.runAfterDelay(2, () -> {
			float damage = lost(helper, wolf, 10);
			helper.assertTrue(Math.abs(damage - 4.76) < 0.01, Component.literal("11 armor cuts 10 damage by 52%: " + damage));
			helper.assertValueEqual(plain.getDamageValue(), 2, Component.literal("a quarter of the damage wears the armor"));
			helper.assertTrue(lost(helper, reinforced, 10) < damage, Component.literal("Reinforced"));
			helper.assertTrue(lost(helper, guarded, 10) < damage, Component.literal("Melee Protection"));
			helper.assertValueEqual(lost(helper, bare, 10), 10f, Component.literal("broken armor"));
			soft.hurtServer(helper.getLevel(), helper.getLevel().damageSources().fall(), 10);
			helper.assertTrue(soft.getMaxHealth() - soft.getHealth() < 10, Component.literal("Feather Falling"));
			helper.succeed();
		});
	}

	@GameTest
	public void playerArmorEnchantmentsWorkOnTheWolf(GameTestHelper helper) {
		Wolf wolf = dog(helper, helper.makeMockServerPlayerInLevel(), TestItems.enchanted(helper, Items.WOLF_ARMOR, 10, "rallying", "brisk", "stepping", "depth_strider", "respiration", "soul_speed"));
		wolf.setOrderedToSit(true);
		double speed = wolf.getAttributeValue(Attributes.MOVEMENT_SPEED);
		double step = wolf.getAttributeValue(Attributes.STEP_HEIGHT);
		BlockPos.betweenClosed(new BlockPos(0, 1, 0), new BlockPos(2, 1, 2)).forEach(pos -> helper.setBlock(pos, net.minecraft.world.level.block.Blocks.SOUL_SAND));
		helper.runAfterDelay(20, () -> {
			helper.assertTrue(wolf.getAttributeValue(Attributes.MOVEMENT_SPEED) > speed, Component.literal("Brisk and Soul Speed"));
			helper.assertValueEqual(wolf.getAttributeValue(Attributes.MOVEMENT_EFFICIENCY), 1.0, Component.literal("Soul Speed on soul sand"));
			helper.assertTrue(wolf.getAttributeValue(Attributes.STEP_HEIGHT) > step + 0.4, Component.literal("Striding"));
			helper.assertTrue(wolf.getAttributeValue(Attributes.WATER_MOVEMENT_EFFICIENCY) > 0.9, Component.literal("Depth Strider"));
			helper.assertTrue(wolf.getAttributeValue(Attributes.OXYGEN_BONUS) > 0, Component.literal("Respiration"));
			wolf.hurtServer(helper.getLevel(), helper.getLevel().damageSources().generic(), 35);
			helper.assertTrue(wolf.hasEffect(MobEffects.REGENERATION), Component.literal("Rallying"));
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

	@GameTest
	public void farDogsGetNoMending(GameTestHelper helper) {
		ServerPlayer owner = helper.makeMockServerPlayerInLevel();
		ItemStack armor = TestItems.enchanted(helper, Items.WOLF_ARMOR, 10, "mending");
		armor.setDamageValue(30);
		Wolf wolf = dog(helper, owner, armor);
		owner.snapTo(wolf.position().add(20, 0, 0));
		owner.takeXpDelay = 0;
		new ExperienceOrb(helper.getLevel(), owner.getX(), owner.getY(), owner.getZ(), 20).playerTouch(owner);
		helper.assertValueEqual(armor.getDamageValue(), 30, Component.literal("20 blocks away"));
		helper.assertValueEqual(owner.totalExperience, 20, Component.literal("the owner keeps it all"));
		helper.succeed();
	}

	@GameTest(maxTicks = 1200)
	public void dogsCatchUpFromUnloadedChunks(GameTestHelper helper) {
		ServerPlayer owner = helper.makeMockServerPlayerInLevel();
		Wolf wolf = dog(helper, owner, ItemStack.EMPTY);
		BlockPos far = helper.absolutePos(BlockPos.ZERO).offset(3000, 100, 0);
		// long enough away for chunks without a ticket to stop ticking, then somewhere to stand
		owner.teleportTo(far.getX() + 0.5, far.getY(), far.getZ() + 0.5);
		// a real player's chunk ticks, a mock player's doesn't; until it does, a new block doesn't clear what vanilla's pathfinding remembers of its place
		helper.getLevel().setChunkForced(far.getX() >> 4, far.getZ() >> 4, true);
		helper.startSequence().thenIdle(120).thenWaitUntil(() -> helper.assertTrue(helper.getLevel().isPositionEntityTicking(far), Component.literal("the owner's chunk ticks")))
				.thenExecute(() -> BlockPos.betweenClosed(far.offset(-4, -1, -4), far.offset(4, -1, 4))
						.forEach(pos -> helper.getLevel().setBlockAndUpdate(pos, net.minecraft.world.level.block.Blocks.STONE.defaultBlockState())));
		helper.onEachTick(() -> {
			owner.setDeltaMovement(Vec3.ZERO);
			owner.snapTo(far.getX() + 0.5, far.getY(), far.getZ() + 0.5);
		});
		helper.succeedWhen(() -> helper.assertTrue(helper.getTick() > 120 && wolf.distanceTo(owner) < 12, Component.literal("still " + wolf.distanceTo(owner) + " blocks away")));
	}
}
