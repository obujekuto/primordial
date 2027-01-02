package obujekuto.primordial;

import java.util.List;
import net.fabricmc.fabric.api.gametest.v1.GameTest;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.network.chat.Component;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.animal.golem.IronGolem;
import net.minecraft.world.entity.animal.pig.Pig;
import net.minecraft.world.entity.monster.Creeper;
import net.minecraft.world.entity.monster.spider.Spider;
import net.minecraft.world.entity.monster.zombie.Zombie;
import obujekuto.primordial.core.data.MobData;
import obujekuto.primordial.core.data.PrimordialData;
import obujekuto.primordial.mob.MobRarity;
import obujekuto.primordial.mob.MobModifiers;
import obujekuto.primordial.rarity.Rarity;

public class MobModifierGameTest {
	@GameTest
	public void longNamesAreCut(GameTestHelper helper) {
		var zombie = helper.spawnWithNoFreeWill(EntityTypes.ZOMBIE, new BlockPos(1, 2, 1));
		var modifiers = List.of("fiery", "brutal", "hasted", "armored", "leaping", "marking");
		helper.assertValueEqual(MobModifiers.nameplate(zombie, new MobData(Rarity.EPIC, modifiers.subList(0, 4))).getString(), "Fiery Brutal Hasted Armored Zombie", Component.literal("four modifiers"));
		helper.assertValueEqual(MobModifiers.nameplate(zombie, new MobData(Rarity.LEGENDARY, modifiers)).getString(), "Fiery Brutal Hasted +3 Zombie", Component.literal("six modifiers"));
		helper.succeed();
	}

	private static Zombie zombie(GameTestHelper helper, Rarity rarity, String... modifiers) {
		Zombie zombie = helper.spawn(EntityTypes.ZOMBIE, new BlockPos(1, 2, 1));
		MobRarity.assign(zombie, new MobData(rarity, List.of(modifiers)));
		zombie.setHealth(zombie.getMaxHealth());
		return zombie;
	}

	/** The modifier's configured value, so tuning it doesn't break the tests. */
	private static double value(String modifier) {
		return obujekuto.primordial.core.config.PrimordialConfig.get().mobModifiers().get(modifier).value();
	}

	private static IronGolem golem(GameTestHelper helper) {
		IronGolem golem = helper.spawn(EntityTypes.IRON_GOLEM, new BlockPos(3, 2, 3));
		MobRarity.assign(golem, new MobData(Rarity.COMMON, List.of()));
		golem.setHealth(golem.getMaxHealth());
		return golem;
	}

	@GameTest
	public void nameplateListsModifiersInWhite(GameTestHelper helper) {
		Zombie zombie = zombie(helper, Rarity.RARE, "hasted", "vampiric");
		helper.assertValueEqual(zombie.getCustomName().getString(), "Hasted Vampiric Zombie", Component.literal("nameplate"));
		MobRarity.assign(zombie, new MobData(Rarity.UNCOMMON, List.of("fiery")));
		helper.assertValueEqual(zombie.getCustomName().getString(), "Fiery Zombie", Component.literal("Uncommon has a nameplate too"));
		MobRarity.assign(zombie, MobData.COMMON);
		helper.assertFalse(zombie.hasCustomName(), Component.literal("Common has no nameplate"));
		helper.succeed();
	}

	/** Some Wither Skeletons spawn with a bow, and those roll ranged modifiers instead of melee ones. */
	@GameTest
	public void witherSkeletonsSpawnWithBows(GameTestHelper helper) {
		var level = helper.getLevel();
		BlockPos pos = helper.absolutePos(new BlockPos(1, 2, 1));
		int spawns = 2000;
		int bows = 0;
		for (int i = 0; i < spawns; i++) {
			var skeleton = EntityTypes.WITHER_SKELETON.create(level, net.minecraft.world.entity.EntitySpawnReason.NATURAL);
			skeleton.snapTo(net.minecraft.world.phys.Vec3.atCenterOf(pos));
			skeleton.finalizeSpawn(level, level.getCurrentDifficultyAt(pos), net.minecraft.world.entity.EntitySpawnReason.NATURAL, null);
			boolean bow = skeleton.getMainHandItem().is(net.minecraft.world.item.Items.BOW);
			bows += bow ? 1 : 0;
			helper.assertTrue(bow || skeleton.getMainHandItem().is(net.minecraft.world.item.Items.STONE_SWORD), Component.literal("a bow or the stone sword"));
			List<String> modifiers = MobModifiers.roll(skeleton, 1, Rarity.LEGENDARY).modifiers();
			helper.assertValueEqual(modifiers.getFirst(), "withering", Component.literal("main element"));
			for (String wrong : bow ? List.of("brutal", "ramming", "sunproof") : List.of("sharpshooter", "rapid", "volley")) {
				helper.assertFalse(modifiers.contains(wrong), Component.literal(wrong + (bow ? " on an archer" : " on a swordsman")));
			}
		}
		double expected = spawns * obujekuto.primordial.core.config.PrimordialConfig.get().world().witherSkeletonBowChance();
		helper.assertTrue(Math.abs(bows - expected) < 6 * Math.sqrt(expected) + 1, Component.literal(bows + " bows, expected about " + expected));
		helper.succeed();
	}

	/** Some Skeletons spawn with an iron sword, and roll a zombie's modifiers. */
	@GameTest
	public void skeletonsSpawnWithSwords(GameTestHelper helper) {
		var level = helper.getLevel();
		BlockPos pos = helper.absolutePos(new BlockPos(1, 2, 1));
		int spawns = 6000;
		int swords = 0;
		for (int i = 0; i < spawns; i++) {
			var skeleton = EntityTypes.SKELETON.create(level, net.minecraft.world.entity.EntitySpawnReason.NATURAL);
			skeleton.snapTo(net.minecraft.world.phys.Vec3.atCenterOf(pos));
			skeleton.finalizeSpawn(level, level.getCurrentDifficultyAt(pos), net.minecraft.world.entity.EntitySpawnReason.NATURAL, null);
			if (skeleton.getMainHandItem().is(net.minecraft.world.item.Items.BOW)) {
				continue;
			}
			helper.assertTrue(skeleton.getMainHandItem().is(net.minecraft.world.item.Items.IRON_SWORD), Component.literal("a bow or an iron sword"));
			swords++;
			List<String> modifiers = MobModifiers.roll(skeleton, 1, Rarity.LEGENDARY).modifiers();
			for (String wrong : List.of("sharpshooter", "rapid", "volley")) {
				helper.assertFalse(modifiers.contains(wrong), Component.literal(wrong + " on a swordsman"));
			}
		}
		double expected = spawns * obujekuto.primordial.core.config.PrimordialConfig.get().world().skeletonSwordChance();
		helper.assertTrue(Math.abs(swords - expected) < 6 * Math.sqrt(expected) + 1, Component.literal(swords + " swords, expected about " + expected));
		helper.succeed();
	}

	/** A sword Skeleton walks up and hits; it doesn't keep its distance as archers do. */
	@GameTest(maxTicks = 200)
	public void swordSkeletonsFightUpClose(GameTestHelper helper) {
		for (int x = 0; x < 8; x++) {
			for (int z = 0; z < 8; z++) {
				helper.setBlock(new BlockPos(x, 1, z), net.minecraft.world.level.block.Blocks.STONE);
			}
		}
		var skeleton = helper.spawn(EntityTypes.SKELETON, new BlockPos(1, 2, 1));
		skeleton.setItemSlot(net.minecraft.world.entity.EquipmentSlot.MAINHAND, new net.minecraft.world.item.ItemStack(net.minecraft.world.item.Items.IRON_SWORD));
		skeleton.setItemSlot(net.minecraft.world.entity.EquipmentSlot.HEAD, new net.minecraft.world.item.ItemStack(net.minecraft.world.item.Items.IRON_HELMET));
		Pig pig = helper.spawnWithNoFreeWill(EntityTypes.PIG, new BlockPos(6, 2, 1));
		pig.getAttribute(Attributes.MAX_HEALTH).setBaseValue(200);
		pig.setHealth(200);
		skeleton.setTarget(pig);
		helper.succeedWhen(() -> {
			helper.assertTrue(pig.getHealth() < 200, Component.literal("hit"));
			helper.assertTrue(pig.getLastDamageSource().getDirectEntity() == skeleton, Component.literal("with the sword"));
		});
	}

	/** Hailing throws ice balls from a distance and leaves bystanders alone; a Frostbite never rolls it. */
	@GameTest(maxTicks = 200)
	public void hailingThrowsIceBalls(GameTestHelper helper) {
		var level = helper.getLevel();
		for (int x = 0; x < 8; x++) {
			helper.setBlock(new BlockPos(x, 1, 1), net.minecraft.world.level.block.Blocks.STONE);
		}
		var frostbite = EntityTypes.FROSTBITE.create(level, net.minecraft.world.entity.EntitySpawnReason.NATURAL);
		Zombie plain = EntityTypes.ZOMBIE.create(level, net.minecraft.world.entity.EntitySpawnReason.NATURAL);
		boolean rolled = false;
		for (int i = 0; i < 2000; i++) {
			helper.assertFalse(MobModifiers.roll(frostbite, 1, Rarity.LEGENDARY).modifiers().contains("hailing"), Component.literal("Hailing on a Frostbite"));
			rolled |= MobModifiers.roll(plain, 1, Rarity.LEGENDARY).modifiers().contains("hailing");
		}
		helper.assertTrue(rolled, Component.literal("zombies roll Hailing"));

		Zombie zombie = zombie(helper, Rarity.EPIC, "hailing", "launching");
		zombie.addEffect(new net.minecraft.world.effect.MobEffectInstance(MobEffects.FIRE_RESISTANCE, 1000));
		zombie.getAttribute(Attributes.MOVEMENT_SPEED).setBaseValue(0);
		Pig pig = helper.spawnWithNoFreeWill(EntityTypes.PIG, new BlockPos(6, 2, 1));
		pig.getAttribute(Attributes.MAX_HEALTH).setBaseValue(200);
		pig.setHealth(200);
		zombie.setTarget(pig);
		double y = pig.getY();
		helper.succeedWhen(() -> {
			helper.assertTrue(pig.getHealth() < 200, Component.literal("hit"));
			float hit = 200 - pig.getHealth();
			helper.assertTrue(pig.getLastDamageSource().getDirectEntity() instanceof net.minecraft.world.entity.projectile.throwableitemprojectile.IceBall,
					Component.literal("by an ice ball"));
			helper.assertTrue(hit <= 4.5f, Component.literal("an ice ball's own damage, not an Epic's: " + hit));
			helper.assertTrue(pig.getY() < y + 0.5, Component.literal("on-hit modifiers don't follow ice balls"));
		});
	}

	@GameTest
	public void iceMakesFourIceBalls(GameTestHelper helper) {
		var level = helper.getLevel();
		var input = net.minecraft.world.item.crafting.CraftingInput.of(1, 1, List.of(net.minecraft.world.item.Items.ICE.getDefaultInstance()));
		var result = level.recipeAccess().getRecipeFor(net.minecraft.world.item.crafting.RecipeType.CRAFTING, input, level).orElseThrow().value().assemble(input);
		helper.assertTrue(result.is(net.minecraft.world.item.Items.ICE_BALL) && result.getCount() == 4, Component.literal("4 ice balls, got " + result));
		helper.succeed();
	}

	@GameTest(maxTicks = 200)
	public void witherSkeletonArrowsBurnAndWither(GameTestHelper helper) {
		for (int x = 0; x < 8; x++) {
			for (int z = 0; z < 8; z++) {
				helper.setBlock(new BlockPos(x, 1, z), net.minecraft.world.level.block.Blocks.STONE);
			}
		}
		var archer = helper.spawn(EntityTypes.WITHER_SKELETON, new BlockPos(1, 2, 1));
		archer.setItemSlot(net.minecraft.world.entity.EquipmentSlot.MAINHAND, new net.minecraft.world.item.ItemStack(net.minecraft.world.item.Items.BOW));
		MobRarity.assign(archer, new MobData(Rarity.COMMON, List.of("withering")));
		Pig pig = helper.spawnWithNoFreeWill(EntityTypes.PIG, new BlockPos(6, 2, 1));
		pig.getAttribute(Attributes.MAX_HEALTH).setBaseValue(200);
		pig.setHealth(200);
		archer.setTarget(pig);
		helper.succeedWhen(() -> {
			helper.assertTrue(pig.isOnFire(), Component.literal("the arrow sets its target on fire"));
			helper.assertTrue(pig.hasEffect(MobEffects.WITHER), Component.literal("the arrow withers its target"));
		});
	}

	@GameTest(maxTicks = 100)
	public void rareMobsLeaveGearOnTheGround(GameTestHelper helper) {
		for (int x = 0; x < 8; x++) {
			for (int z = 0; z < 8; z++) {
				helper.setBlock(new BlockPos(x, 1, z), net.minecraft.world.level.block.Blocks.STONE);
			}
		}
		Zombie uncommon = zombie(helper, Rarity.UNCOMMON);
		Zombie rare = helper.spawn(EntityTypes.ZOMBIE, new BlockPos(6, 2, 1));
		var piglin = helper.spawn(EntityTypes.PIGLIN, new BlockPos(1, 2, 6));
		var ingotPiglin = helper.spawn(EntityTypes.PIGLIN, new BlockPos(6, 2, 6));
		for (var mob : List.of(rare, piglin, ingotPiglin)) {
			MobRarity.assign(mob, new MobData(Rarity.RARE, List.of()));
		}
		var gear = new java.util.HashMap<net.minecraft.world.entity.Mob, net.minecraft.world.entity.item.ItemEntity>();
		for (var mob : List.of(uncommon, rare, piglin, ingotPiglin)) {
			mob.setItemSlot(net.minecraft.world.entity.EquipmentSlot.MAINHAND, net.minecraft.world.item.ItemStack.EMPTY);
			mob.setCanPickUpLoot(true);
			mob.addEffect(new net.minecraft.world.effect.MobEffectInstance(MobEffects.FIRE_RESISTANCE, 1000));
			mob.getAttribute(Attributes.MOVEMENT_SPEED).setBaseValue(0);
			var item = mob == ingotPiglin ? net.minecraft.world.item.Items.GOLD_INGOT
					: mob == piglin ? net.minecraft.world.item.Items.GOLDEN_SWORD : net.minecraft.world.item.Items.DIAMOND_SWORD;
			gear.put(mob, mob.spawnAtLocation(helper.getLevel(), item.getDefaultInstance()));
		}
		helper.runAfterDelay(60, () -> {
			helper.assertTrue(gear.get(uncommon).isRemoved() && !uncommon.getMainHandItem().isEmpty(), Component.literal("Uncommon picks up the sword"));
			helper.assertTrue(gear.get(rare).isAlive() && rare.getMainHandItem().isEmpty(), Component.literal("Rare leaves the sword"));
			helper.assertTrue(gear.get(piglin).isAlive() && !piglin.getBrain().hasMemoryValue(
					net.minecraft.world.entity.ai.memory.MemoryModuleType.NEAREST_VISIBLE_WANTED_ITEM), Component.literal("a Rare piglin ignores a golden sword"));
			helper.assertTrue(gear.get(ingotPiglin).isRemoved(), Component.literal("a Rare piglin still takes gold ingots"));
			helper.succeed();
		});
	}

	@GameTest
	public void attributesApplyAndReplace(GameTestHelper helper) {
		Zombie zombie = zombie(helper, Rarity.UNCOMMON, "armored", "hulking", "shielded");
		double baseArmor = zombie.getAttribute(Attributes.ARMOR).getBaseValue();
		helper.assertValueEqual(zombie.getAttributeValue(Attributes.ARMOR), baseArmor + value("armored"), Component.literal("armor"));
		helper.assertValueEqual(zombie.getMaxHealth(), (float) (20 * (obujekuto.primordial.core.config.PrimordialConfig.get().danger().healthMultUncommon() + value("hulking"))), Component.literal("hulking health"));
		helper.assertValueEqual(zombie.getAttributeValue(Attributes.SCALE), 1 + value("hulking") / 2, Component.literal("hulking scale"));
		helper.assertValueEqual(zombie.getAbsorptionAmount(), (float) (value("shielded") * zombie.getMaxHealth()), Component.literal("shield"));

		MobRarity.assign(zombie, new MobData(Rarity.COMMON, List.of()));
		helper.assertValueEqual(zombie.getAttributeValue(Attributes.ARMOR), baseArmor, Component.literal("armor removed"));
		helper.assertValueEqual(zombie.getMaxHealth(), 20f, Component.literal("health back"));
		helper.assertValueEqual(zombie.getAbsorptionAmount(), 0f, Component.literal("shield removed"));
		helper.succeed();
	}

	@GameTest
	public void onHitEffectsAndBrutal(GameTestHelper helper) {
		Zombie zombie = zombie(helper, Rarity.UNCOMMON, "brutal", "venomous",
				"vampiric");
		zombie.setHealth(5);
		IronGolem golem = golem(helper);
		float before = golem.getHealth();
		golem.hurtServer(helper.getLevel(), helper.getLevel().damageSources().mobAttack(zombie), 2);
		// brutal and Uncommon raise the hit, an Uncommon zombie is pulled 15% of the way from 3 to 5, venomous adds nothing at once
		double hit = 2 * (1 + value("brutal")) * obujekuto.primordial.core.config.PrimordialConfig.get().danger().damageMultUncommon() * Math.pow(5 / 3.0, 0.15);
		close(helper, before - golem.getHealth(), hit, "brutal");
		helper.assertTrue(golem.hasEffect(MobEffects.POISON), Component.literal("poisoned"));
		helper.assertValueEqual(golem.getEffect(MobEffects.POISON).getDuration(), 122, Component.literal("poison ticks"));
		close(helper, zombie.getHealth(), 5 + hit * value("vampiric"), "vampiric heal");
		helper.succeed();
	}

	/** A soul raises the hit by its full value, even where rarity pulls the mob's damage toward a target. */
	@GameTest
	public void devouringRaisesTheHit(GameTestHelper helper) {
		Zombie zombie = zombie(helper, Rarity.LEGENDARY, "devouring");
		IronGolem golem = golem(helper);
		var source = helper.getLevel().damageSources().mobAttack(zombie);
		var damage = zombie.getAttribute(net.minecraft.world.entity.ai.attributes.Attributes.ATTACK_DAMAGE);
		float before = golem.getHealth();
		golem.hurtServer(helper.getLevel(), source, (float) damage.getValue());
		double plain = before - golem.getHealth();
		helper.spawnWithNoFreeWill(EntityTypes.PIG, new BlockPos(2, 2, 2)).kill(helper.getLevel());
		// a second golem, as the first is in its hurt cooldown
		golem.discard();
		golem = golem(helper);
		before = golem.getHealth();
		golem.hurtServer(helper.getLevel(), source, (float) damage.getValue());
		close(helper, before - golem.getHealth(), plain * (1 + value("devouring")), "one soul");
		helper.succeed();
	}

	private static void close(GameTestHelper helper, double actual, double expected, String message) {
		helper.assertTrue(Math.abs(actual - expected) < 1e-3, Component.literal(message + ": " + actual + ", expected " + expected));
	}

	@GameTest
	public void innateMobsAlwaysCarryTheirElement(GameTestHelper helper) {
		var bogged = helper.spawnWithNoFreeWill(EntityTypes.BOGGED, new BlockPos(1, 2, 1));
		for (int i = 0; i < 20; i++) {
			MobRarity.assign(bogged, MobModifiers.roll(bogged, 1, 1, false));
			helper.assertValueEqual(MobModifiers.mainElement(bogged), "venomous", Component.literal("bogged main element"));
		}
		var zombie = helper.spawnWithNoFreeWill(EntityTypes.ZOMBIE, new BlockPos(3, 2, 1));
		int physical = 0;
		for (int i = 0; i < 400; i++) {
			MobRarity.assign(zombie, MobModifiers.roll(zombie, 1, Rarity.UNCOMMON));
			physical += MobModifiers.mainElement(zombie) == null ? 1 : 0;
		}
		helper.assertTrue(physical > 200 && physical < 280, Component.literal(physical + " of 400 Uncommon zombies hit physically, about 60% expected"));
		for (int i = 0; i < 100; i++) {
			MobRarity.assign(zombie, MobModifiers.roll(zombie, 1, 1, false));
			var data = zombie.getAttached(obujekuto.primordial.core.data.PrimordialData.MOB);
			helper.assertTrue(data.rarity().compareTo(Rarity.forCount(data.modifiers().size())) <= 0, Component.literal("an element never raises rarity"));
		}
		for (int i = 0; i < 100; i++) {
			MobData common = MobModifiers.roll(zombie, 1, Rarity.COMMON);
			helper.assertTrue(common.modifiers().isEmpty(), Component.literal("no element on a Common zombie: " + common.modifiers()));
		}
		helper.assertFalse(MobModifiers.nameplate(bogged, bogged.getAttached(obujekuto.primordial.core.data.PrimordialData.MOB)).getString().contains("Venomous"),
				Component.literal("innate element left out of the name"));
		helper.succeed();
	}

	@GameTest
	public void thornedReflectsMelee(GameTestHelper helper) {
		Zombie zombie = zombie(helper, Rarity.UNCOMMON, "thorned");
		Zombie attacker = zombie(helper, Rarity.COMMON);
		attacker.setPos(helper.absoluteVec(new net.minecraft.world.phys.Vec3(3, 2, 3)));
		zombie.hurtServer(helper.getLevel(), helper.getLevel().damageSources().mobAttack(attacker), 4);
		helper.assertTrue(attacker.getHealth() < 20, Component.literal("attacker took damage back"));
		helper.succeed();
	}

	@GameTest
	public void thornedReflectionIsCappedAndUnscaled(GameTestHelper helper) {
		Zombie thorned = helper.spawn(EntityTypes.ZOMBIE, new BlockPos(1, 2, 1));
		MobRarity.assign(thorned, new MobData(Rarity.RARE, List.of("thorned", "brutal")));
		Zombie attacker = zombie(helper, Rarity.COMMON);
		attacker.setPos(helper.absoluteVec(new net.minecraft.world.phys.Vec3(3, 2, 3)));
		float max = attacker.getMaxHealth();
		thorned.hurtServer(helper.getLevel(), helper.getLevel().damageSources().mobAttack(attacker), 4);
		double cap = obujekuto.primordial.core.config.PrimordialConfig.get().combat().thornedMaxFraction();
		helper.assertTrue(max - attacker.getHealth() <= max * cap + 1e-3, Component.literal("took " + (max - attacker.getHealth()) + " of " + max));
		helper.succeed();
	}

	@GameTest
	public void fieryMobsHalveFire(GameTestHelper helper) {
		Zombie zombie = zombie(helper, Rarity.UNCOMMON, "fiery");
		zombie.hurtServer(helper.getLevel(), helper.getLevel().damageSources().inFire(), 4);
		// half of 4, then the zombie's own armor takes a little more off
		helper.assertTrue(zombie.getHealth() >= zombie.getMaxHealth() - 2 && zombie.getHealth() < zombie.getMaxHealth() - 1.6, Component.literal("half fire damage: " + zombie.getHealth()));
		Pig pig = helper.spawn(EntityTypes.PIG, new BlockPos(3, 2, 3));
		pig.hurtServer(helper.getLevel(), helper.getLevel().damageSources().mobAttack(zombie), 1);
		helper.assertTrue(pig.getRemainingFireTicks() > 0, Component.literal("pig ignited"));
		helper.succeed();
	}

	@GameTest(maxTicks = 60)
	public void regeneratingHealsEachSecond(GameTestHelper helper) {
		Spider spider = helper.spawn(EntityTypes.SPIDER, new BlockPos(1, 2, 1));
		MobRarity.assign(spider, new MobData(Rarity.UNCOMMON, List.of("regenerating")));
		spider.setHealth(10);
		helper.runAfterDelay(41, () -> {
			helper.assertTrue(spider.getHealth() >= 12, Component.literal("health " + spider.getHealth()));
			helper.succeed();
		});
	}

	@GameTest
	public void rolledRarityMatchesModifierCount(GameTestHelper helper) {
		Zombie zombie = helper.spawn(EntityTypes.ZOMBIE, new BlockPos(1, 2, 1));
		for (Rarity rarity : Rarity.values()) {
			MobData data = MobModifiers.roll(zombie, 40, rarity);
			helper.assertTrue(data.rarity() == rarity,
					Component.literal("zombie has enough modifiers for " + rarity + ", got " + data.rarity()));
			helper.assertValueEqual(data.modifiers().stream().distinct().count(), (long) data.modifiers().size(),
					Component.literal("no repeats"));
		}
		Pig pig = helper.spawn(EntityTypes.PIG, new BlockPos(3, 2, 3));
		helper.assertFalse(pig.hasAttached(PrimordialData.MOB), Component.literal("pig unleveled"));
		helper.succeed();
	}

	@GameTest(maxTicks = 60)
	public void volatileExplodesOnDeath(GameTestHelper helper) {
		Zombie zombie = zombie(helper, Rarity.UNCOMMON, "volatile");
		Pig pig = helper.spawnWithNoFreeWill(EntityTypes.PIG, new BlockPos(2, 2, 1));
		// let both land first, so the blast happens where the pig stands
		helper.runAfterDelay(10, () -> {
			zombie.hurtServer(helper.getLevel(), helper.getLevel().damageSources().playerAttack(net.fabricmc.fabric.api.entity.FakePlayer.get(helper.getLevel())), 1000);
			helper.assertTrue(pig.getHealth() == pig.getMaxHealth(), Component.literal("the blast waits for its fuse"));
			helper.runAfterDelay(25, () -> {
				helper.assertTrue(pig.getHealth() < pig.getMaxHealth(), Component.literal("pig hurt by the blast"));
				helper.assertBlockPresent(net.minecraft.world.level.block.Blocks.AIR, new BlockPos(1, 2, 1));
				helper.succeed();
			});
		});
	}

	@GameTest(maxTicks = 100)
	public void summonerCallsCopiesBelowHalfHealth(GameTestHelper helper) {
		Zombie zombie = zombie(helper, Rarity.UNCOMMON, "summoner");
		zombie.hurtServer(helper.getLevel(), helper.getLevel().damageSources().generic(), 18);
		helper.assertTrue(zombie.getAttached(PrimordialData.MOB).summoned(), Component.literal("marked as summoned"));
		var zombies = helper.getLevel().getEntitiesOfClass(Zombie.class, zombie.getBoundingBox().inflate(5));
		int copies = (int) obujekuto.primordial.core.config.PrimordialConfig.get().mobModifiers().get("summoner").value();
		helper.assertValueEqual(zombies.size(), 1 + copies, Component.literal("zombie and its copies"));
		for (Zombie copy : zombies) {
			if (copy != zombie) {
				helper.assertTrue(copy.getHealth() == 10 && copy.getMaxHealth() == 10, Component.literal("half health, has " + copy.getHealth()));
				helper.assertTrue(copy.getScale() < 0.8, Component.literal("smaller"));
				helper.assertTrue(copy.getAttached(PrimordialData.MOB).equals(MobData.COMMON), Component.literal("plain"));
				helper.assertFalse(copy.canPickUpLoot() || copy.isPassenger(), Component.literal("picks up gear or rides"));
				copy.setItemSlot(net.minecraft.world.entity.EquipmentSlot.MAINHAND, new net.minecraft.world.item.ItemStack(net.minecraft.world.item.Items.DIAMOND));
				copy.setGuaranteedDrop(net.minecraft.world.entity.EquipmentSlot.MAINHAND);
				copy.hurtServer(helper.getLevel(), helper.getLevel().damageSources().playerAttack(helper.makeMockServerPlayerInLevel()), 1000);
				helper.assertTrue(copy.isDeadOrDying(), Component.literal("killed"));
			}
		}
		helper.runAfterDelay(30, () -> {
			var around = zombie.getBoundingBox().inflate(8);
			helper.assertTrue(helper.getLevel().getEntitiesOfClass(net.minecraft.world.entity.item.ItemEntity.class, around).isEmpty(), Component.literal("no loot"));
			helper.assertTrue(helper.getLevel().getEntitiesOfClass(net.minecraft.world.entity.ExperienceOrb.class, around).isEmpty(), Component.literal("no XP"));
			helper.succeed();
		});
	}

	@GameTest
	public void summonedCopiesDealHalfDamage(GameTestHelper helper) {
		Zombie zombie = zombie(helper, Rarity.UNCOMMON, "summoner");
		zombie.hurtServer(helper.getLevel(), helper.getLevel().damageSources().generic(), 18);
		Zombie copy = helper.getLevel().getEntitiesOfClass(Zombie.class, zombie.getBoundingBox().inflate(5), other -> other != zombie).getFirst();
		float[] lost = new float[2];
		Zombie[] attackers = {copy, helper.spawnWithNoFreeWill(EntityTypes.ZOMBIE, new BlockPos(1, 2, 1))};
		MobRarity.assign(attackers[1], MobData.COMMON);
		for (int i = 0; i < 2; i++) {
			var pig = helper.spawnWithNoFreeWill(EntityTypes.COW, new BlockPos(2, 2, 2));
			pig.hurtServer(helper.getLevel(), helper.getLevel().damageSources().mobAttack(attackers[i]), 6);
			lost[i] = pig.getMaxHealth() - pig.getHealth();
		}
		helper.assertTrue(Math.abs(lost[0] * 2 - lost[1]) < 0.01, Component.literal("half damage: " + lost[0] + " of " + lost[1]));
		helper.succeed();
	}

	@GameTest
	public void someMobsAreAlwaysCommon(GameTestHelper helper) {
		for (var type : List.of(EntityTypes.ENDERMITE, EntityTypes.SILVERFISH, EntityTypes.IRON_GOLEM, EntityTypes.POLAR_BEAR, EntityTypes.GOAT)) {
			net.minecraft.world.entity.Mob mob = type.create(helper.getLevel(), net.minecraft.world.entity.EntitySpawnReason.COMMAND);
			helper.assertTrue(obujekuto.primordial.mob.MobModifiers.roll(mob, 1, 1, true).equals(MobData.COMMON), Component.literal(type + " rolls nothing"));
			// one from a world saved before
			MobRarity.assign(mob, new MobData(Rarity.EPIC, List.of("brutal")));
			mob.snapTo(helper.absoluteVec(new net.minecraft.world.phys.Vec3(2, 2, 2)));
			helper.getLevel().addFreshEntity(mob);
			helper.assertTrue(mob.getAttached(PrimordialData.MOB).equals(MobData.COMMON) && !mob.hasCustomName(), Component.literal(type + " is plain again"));
		}
		helper.succeed();
	}

	@GameTest
	public void chargedCreeperIsAVanillaChargedCreeper(GameTestHelper helper) {
		Creeper creeper = helper.spawn(EntityTypes.CREEPER, new BlockPos(1, 2, 1));
		MobRarity.assign(creeper, new MobData(Rarity.UNCOMMON, List.of("charged")));
		helper.assertTrue(creeper.isPowered(), Component.literal("powered"));
		helper.succeed();
	}

	@GameTest
	public void vanillaEffectModifiersStay(GameTestHelper helper) {
		Zombie zombie = zombie(helper, Rarity.UNCOMMON, "oozing", "weaving");
		helper.assertTrue(zombie.hasEffect(net.minecraft.world.effect.MobEffects.OOZING) && zombie.hasEffect(net.minecraft.world.effect.MobEffects.WEAVING),
				Component.literal("Oozing and Weaving"));
		helper.assertTrue(zombie.getEffect(net.minecraft.world.effect.MobEffects.OOZING).isInfiniteDuration(), Component.literal("for good"));
		MobRarity.assign(zombie, new MobData(Rarity.COMMON, List.of()));
		helper.assertTrue(!zombie.hasEffect(net.minecraft.world.effect.MobEffects.OOZING), Component.literal("gone with the modifier"));
		helper.succeed();
	}

	@GameTest(maxTicks = 80)
	public void onDeathModifiersNeedAPlayerKill(GameTestHelper helper) {
		var level = helper.getLevel();
		var area = new net.minecraft.world.phys.AABB(helper.absolutePos(BlockPos.ZERO)).inflate(16);
		Zombie burnt = zombie(helper, Rarity.UNCOMMON, "oozing");
		burnt.hurtServer(level, level.damageSources().onFire(), 1000);
		// the effect goes off when the body is removed, a second after death
		helper.runAfterDelay(30, () -> {
			helper.assertTrue(level.getEntitiesOfClass(net.minecraft.world.entity.monster.cubemob.Slime.class, area).isEmpty(),
					Component.literal("no slimes after burning to death"));
			Zombie slain = zombie(helper, Rarity.UNCOMMON, "oozing");
			slain.hurtServer(level, level.damageSources().playerAttack(net.fabricmc.fabric.api.entity.FakePlayer.get(level)), 1000);
			helper.runAfterDelay(30, () -> {
				helper.assertFalse(level.getEntitiesOfClass(net.minecraft.world.entity.monster.cubemob.Slime.class, area).isEmpty(),
						Component.literal("slimes after a player kill"));
				helper.succeed();
			});
		});
	}
}
