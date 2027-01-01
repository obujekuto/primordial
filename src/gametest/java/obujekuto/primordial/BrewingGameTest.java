package obujekuto.primordial;

import java.util.List;
import java.util.Optional;
import net.fabricmc.fabric.api.gametest.v1.GameTest;
import net.minecraft.core.BlockPos;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.AreaEffectCloud;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.animal.pig.Pig;
import net.minecraft.world.entity.monster.zombie.Zombie;
import net.minecraft.world.inventory.BrewingStandMenu;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.alchemy.PotionContents;
import net.minecraft.world.item.alchemy.Potions;
import net.minecraft.world.item.crafting.RecipePropertySet;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.entity.BrewingStandBlockEntity;
import net.minecraft.world.level.storage.loot.LootParams;
import net.minecraft.world.level.storage.loot.parameters.LootContextParamSets;
import net.minecraft.world.level.storage.loot.parameters.LootContextParams;
import obujekuto.primordial.brewing.Brewing;
import obujekuto.primordial.brewing.BrewingConfig;
import obujekuto.primordial.brewing.Dose;
import obujekuto.primordial.brewing.PotionItems;
import obujekuto.primordial.brewing.PotionKind;
import obujekuto.primordial.brewing.PotionValues;
import obujekuto.primordial.brewing.UnstableBrew;
import obujekuto.primordial.core.config.PrimordialConfig;
import obujekuto.primordial.core.data.MobData;
import obujekuto.primordial.mob.MobRarity;

public class BrewingGameTest {
	private static final BlockPos STAND = new BlockPos(3, 2, 3);

	private static ItemStack water() {
		return PotionContents.createItemStack(Items.POTION, Potions.WATER);
	}

	private static ItemStack potion(PotionKind kind, int rank, int step) {
		return PotionItems.of(Items.POTION, List.of(new Dose(kind, rank, step)));
	}

	private static BrewingConfig config() {
		return PrimordialConfig.get().brewing();
	}

	private static Brewing.Plan plan(ItemStack bottle, ItemStack ingredient) {
		return Brewing.plan(List.of(bottle, ItemStack.EMPTY, ItemStack.EMPTY), ingredient);
	}

	private static void brews(GameTestHelper helper, ItemStack bottle, Item ingredient, Dose expected, double failure) {
		Brewing.Plan plan = plan(bottle, new ItemStack(ingredient));
		helper.assertTrue(plan != null, Component.literal(ingredient + " brews " + expected));
		helper.assertValueEqual(PotionItems.doses(plan.results().getFirst()), List.of(expected), Component.literal(ingredient + " result"));
		helper.assertValueEqual(plan.failure(), failure, Component.literal(ingredient + " failure"));
	}

	private static BrewingStandBlockEntity stand(GameTestHelper helper, ItemStack bottle, ItemStack ingredient, boolean fuel) {
		helper.setBlock(STAND, Blocks.BREWING_STAND);
		BrewingStandBlockEntity stand = helper.getBlockEntity(STAND, BrewingStandBlockEntity.class);
		for (int slot = 0; slot < 3; slot++) {
			stand.setItem(slot, bottle.copy());
		}
		stand.setItem(3, ingredient);
		if (fuel) {
			stand.setItem(4, new ItemStack(Items.BLAZE_POWDER));
		}
		return stand;
	}

	private static void tick(GameTestHelper helper, BrewingStandBlockEntity stand, int ticks) {
		for (int i = 0; i < ticks && !stand.isRemoved(); i++) {
			BrewingStandBlockEntity.serverTick(helper.getLevel(), stand.getBlockPos(), helper.getLevel().getBlockState(stand.getBlockPos()), stand);
		}
	}

	private static ServerPlayer player(GameTestHelper helper) {
		ServerPlayer player = helper.makeMockServerPlayerInLevel();
		player.setGameMode(GameType.SURVIVAL);
		return player;
	}

	@GameTest
	public void everyPotionBrewsFromItsIngredient(GameTestHelper helper) {
		for (PotionKind kind : PotionKind.values()) {
			PotionValues values = kind.config();
			Item ingredient = BuiltInRegistries.ITEM.getValue(Identifier.parse(values.ingredient()));
			helper.assertTrue(ingredient != Items.AIR, Component.literal(values.ingredient() + " exists"));
			for (String from : values.from()) {
				ItemStack base = from.equals("water") ? water() : potion(PotionKind.valueOf(from.toUpperCase(java.util.Locale.ROOT)), 1, 0);
				brews(helper, base, ingredient, new Dose(kind, 1, 0), 0);
			}
			for (int rank = 1; rank <= (kind.ranked ? 3 : 1); rank++) {
				for (int step = 0; step <= (kind.instant() ? 0 : 3); step++) {
					Dose dose = new Dose(kind, rank, step);
					helper.assertValueEqual(PotionItems.doses(PotionItems.of(Items.POTION, List.of(dose))), List.of(dose), Component.literal("read back"));
				}
			}
		}
		helper.succeed();
	}

	@GameTest
	public void upgradesAndSkippedSteps(GameTestHelper helper) {
		PotionKind speed = PotionKind.SWIFTNESS;
		brews(helper, potion(speed, 1, 0), Items.NETHER_WART, new Dose(speed, 2, 0), 0);
		brews(helper, potion(speed, 2, 0), Items.POPPED_CHORUS_FRUIT, new Dose(speed, 3, 0), 0);
		brews(helper, potion(speed, 1, 0), Items.POPPED_CHORUS_FRUIT, new Dose(speed, 3, 0), config().skipOneFailure());
		brews(helper, potion(speed, 1, 0), Items.SUGAR, new Dose(speed, 1, 1), 0);
		brews(helper, potion(speed, 1, 0), Items.REDSTONE, new Dose(speed, 1, 2), config().skipOneFailure());
		brews(helper, potion(speed, 3, 0), Items.GLOWSTONE_DUST, new Dose(speed, 3, 3), config().skipTwoFailure());
		brews(helper, potion(speed, 3, 2), Items.GLOWSTONE_DUST, new Dose(speed, 3, 3), 0);
		brews(helper, potion(speed, 2, 1), Items.FERMENTED_SPIDER_EYE, new Dose(PotionKind.SLOWNESS, 2, 1), 0);
		helper.assertTrue(plan(potion(speed, 2, 0), new ItemStack(Items.NETHER_WART)) == null, Component.literal("already rank II"));
		helper.assertTrue(plan(potion(PotionKind.NIGHT_VISION, 1, 0), new ItemStack(Items.NETHER_WART)) == null, Component.literal("no ranks"));
		helper.assertTrue(plan(potion(PotionKind.HEALING, 1, 0), new ItemStack(Items.REDSTONE)) == null, Component.literal("instant"));
		helper.assertTrue(plan(water(), new ItemStack(Items.NETHER_WART)) == null, Component.literal("nothing for water"));
		helper.succeed();
	}

	@GameTest
	public void mixing(GameTestHelper helper) {
		ItemStack swift = potion(PotionKind.SWIFTNESS, 2, 1);
		ItemStack haste = potion(PotionKind.HASTE, 1, 0);
		Brewing.Plan two = plan(swift, haste);
		ItemStack mix = two.results().getFirst();
		helper.assertValueEqual(PotionItems.doses(mix), List.of(new Dose(PotionKind.SWIFTNESS, 2, 1), new Dose(PotionKind.HASTE, 1, 0)), Component.literal("mix"));
		helper.assertValueEqual(mix.getHoverName().getString(), "Potion of Swiftness and Haste", Component.literal("name"));
		helper.assertValueEqual(two.failure(), config().mixTwoFailure(), Component.literal("two effects"));
		helper.assertValueEqual(plan(mix, potion(PotionKind.LUCK, 1, 0)).failure(), config().mixThreeFailure(), Component.literal("three effects"));
		ItemStack other = plan(potion(PotionKind.LUCK, 1, 0), potion(PotionKind.STRENGTH, 1, 0)).results().getFirst();
		helper.assertValueEqual(plan(mix, other).failure(true, 100), 1.0, Component.literal("four effects fail, Luck or not"));
		helper.assertTrue(plan(mix, haste) == null, Component.literal("a shared effect doesn't mix"));
		helper.assertTrue(plan(potion(PotionKind.TURTLE_MASTER, 1, 0), potion(PotionKind.SLOWNESS, 1, 0)) == null, Component.literal("Turtle Master has Slowness"));
		helper.assertTrue(plan(swift, potion(PotionKind.HEALING, 1, 0)) == null, Component.literal("instant potions don't mix"));
		helper.assertTrue(plan(mix, new ItemStack(Items.NETHER_WART)) == null, Component.literal("no upgrades for mixes"));
		ItemStack splash = plan(mix, new ItemStack(Items.GUNPOWDER)).results().getFirst();
		helper.assertTrue(splash.is(Items.SPLASH_POTION) && PotionItems.doses(splash).size() == 2, Component.literal("gunpowder works on a mix"));
		helper.assertTrue(plan(splash, haste).blast(), Component.literal("different types explode, even with a shared effect"));
		helper.assertTrue(plan(water(), haste) == null, Component.literal("water doesn't mix"));
		helper.assertValueEqual(plan(water(), new ItemStack(Items.SUGAR)).failure(false, -5), 0.0, Component.literal("a safe brew stays safe"));
		helper.assertValueEqual(two.failure(true, 3), 0.0, Component.literal("blaze powder and Luck III"));
		helper.assertTrue(Math.abs(two.failure(false, -1) - 0.25) < 1e-9, Component.literal("Bad Luck"));
		helper.succeed();
	}

	@GameTest
	public void standBrewsWithAndWithoutFuel(GameTestHelper helper) {
		int fast = config().fueledBrewSeconds() * 20;
		BrewingStandBlockEntity stand = stand(helper, water(), new ItemStack(Items.SUGAR, 2), true);
		tick(helper, stand, fast);
		helper.assertTrue(PotionItems.doses(stand.getItem(0)).isEmpty(), Component.literal("not yet"));
		tick(helper, stand, 1);
		for (int slot = 0; slot < 3; slot++) {
			helper.assertValueEqual(PotionItems.doses(stand.getItem(slot)), List.of(new Dose(PotionKind.SWIFTNESS, 1, 0)), Component.literal("brewed"));
		}
		helper.assertValueEqual(stand.getItem(3).getCount(), 1, Component.literal("one sugar used"));
		helper.assertTrue(stand.getItem(4).isEmpty(), Component.literal("blaze powder used"));

		stand = stand(helper, ItemStack.EMPTY, ItemStack.EMPTY, false);
		helper.setBlock(STAND, Blocks.AIR);
		stand = stand(helper, water(), new ItemStack(Items.SUGAR), false);
		tick(helper, stand, config().brewSeconds() * 20);
		helper.assertTrue(PotionItems.doses(stand.getItem(0)).isEmpty(), Component.literal("slow without fuel"));
		tick(helper, stand, 1);
		helper.assertFalse(PotionItems.doses(stand.getItem(0)).isEmpty(), Component.literal("but it brews"));
		helper.succeed();
	}

	@GameTest
	public void bottlesCanBeGrabbedFromAnUnstableBrew(GameTestHelper helper) {
		ItemStack swift = potion(PotionKind.SWIFTNESS, 1, 0);
		BrewingStandBlockEntity stand = stand(helper, swift, new ItemStack(Items.GLOWSTONE_DUST), true);
		tick(helper, stand, config().fueledBrewSeconds() * 20 + 1 - UnstableBrew.TICKS);
		helper.assertTrue(stand.getItem(3).isEmpty(), Component.literal("the ingredient is lost when it builds up"));
		int before = stand.saveWithoutMetadata(helper.getLevel().registryAccess()).getShortOr("BrewTime", (short) 0);
		tick(helper, stand, 5);
		int after = stand.saveWithoutMetadata(helper.getLevel().registryAccess()).getShortOr("BrewTime", (short) 0);
		helper.assertValueEqual(before - after, 5, Component.literal("the arrow keeps its pace"));
		helper.assertTrue(ItemStack.matches(stand.getItem(1), swift), Component.literal("bottles are as before"));
		for (int slot = 0; slot < 3; slot++) {
			stand.setItem(slot, ItemStack.EMPTY);
		}
		tick(helper, stand, UnstableBrew.TICKS);
		helper.assertBlockPresent(Blocks.BREWING_STAND, STAND);
		helper.assertTrue(stand.isEmpty(), Component.literal("nothing left behind"));
		helper.succeed();
	}

	@GameTest
	public void differentTypesBlowUp(GameTestHelper helper) {
		BrewingStandBlockEntity stand = stand(helper, potion(PotionKind.SWIFTNESS, 1, 0),
				PotionItems.of(Items.SPLASH_POTION, List.of(new Dose(PotionKind.HASTE, 1, 0))), true);
		Pig pig = helper.spawnWithNoFreeWill(EntityTypes.PIG, STAND.east());
		float before = pig.getHealth();
		ServerPlayer near = player(helper);
		near.setPos(helper.absoluteVec(net.minecraft.world.phys.Vec3.atCenterOf(STAND.north())));
		helper.setBlock(STAND.west(), Blocks.GLASS);
		tick(helper, stand, config().fueledBrewSeconds() * 20 + 1);
		helper.assertTrue(has(helper, near, "blast"), Component.literal("Handle with Care"));
		helper.assertBlockPresent(Blocks.AIR, STAND);
		helper.assertBlockPresent(Blocks.GLASS, STAND.west());
		helper.assertTrue(pig.getHealth() < before, Component.literal("hurts those near"));
		helper.assertItemEntityPresent(Items.BREWING_STAND);
		helper.assertItemEntityNotPresent(Items.POTION);
		helper.succeed();
	}

	/** Runs sure failures until each other outcome has shown up. */
	private static boolean has(GameTestHelper helper, ServerPlayer player, String advancement) {
		return player.getAdvancements().getOrStartProgress(helper.getLevel().getServer().getAdvancements().get(Primordial.id("brewing/" + advancement))).isDone();
	}

	@GameTest
	public void takenBottlesGrantAdvancements(GameTestHelper helper) {
		BrewingStandBlockEntity stand = stand(helper, water(), ItemStack.EMPTY, false);
		ServerPlayer player = player(helper);
		var slot = stand.createMenu(0, player.getInventory(), player).getSlot(0);
		slot.onTake(player, water());
		helper.assertFalse(has(helper, player, "root"), Component.literal("water is no brew"));
		slot.onTake(player, potion(PotionKind.SWIFTNESS, 1, 0));
		helper.assertTrue(has(helper, player, "root") && has(helper, player, "first"), Component.literal("first"));
		helper.assertFalse(has(helper, player, "longest") || has(helper, player, "rank_three") || has(helper, player, "mix"), Component.literal("only the first"));
		slot.onTake(player, potion(PotionKind.SWIFTNESS, 3, 0));
		slot.onTake(player, potion(PotionKind.SWIFTNESS, 1, 3));
		helper.assertTrue(has(helper, player, "rank_three") && has(helper, player, "longest"), Component.literal("rank III and longest"));
		Dose swift = new Dose(PotionKind.SWIFTNESS, 1, 0);
		Dose strong = new Dose(PotionKind.STRENGTH, 1, 0);
		slot.onTake(player, PotionItems.of(Items.POTION, List.of(swift, strong)));
		helper.assertTrue(has(helper, player, "mix") && !has(helper, player, "mix_three"), Component.literal("two"));
		slot.onTake(player, PotionItems.of(Items.POTION, List.of(swift, strong, new Dose(PotionKind.LEAPING, 1, 0))));
		helper.assertTrue(has(helper, player, "mix_three"), Component.literal("three"));
		helper.succeed();
	}

	@GameTest
	public void cloudsAndStrangePotions(GameTestHelper helper) {
		ItemStack first = plan(potion(PotionKind.SWIFTNESS, 1, 0), potion(PotionKind.HASTE, 1, 0)).results().getFirst();
		ItemStack second = plan(potion(PotionKind.LUCK, 1, 0), potion(PotionKind.STRENGTH, 1, 0)).results().getFirst();
		boolean cloud = false;
		boolean strange = false;
		for (int i = 0; i < 200 && !(cloud && strange); i++) {
			BrewingStandBlockEntity stand = stand(helper, first, second.copy(), true);
			tick(helper, stand, config().fueledBrewSeconds() * 20 + 1);
			ItemStack bottle = stand.isRemoved() ? ItemStack.EMPTY : stand.getItem(0);
			if (!bottle.isEmpty()) {
				strange = true;
				helper.assertValueEqual(bottle.getHoverName().getString(), "Strange Potion", Component.literal("name"));
				helper.assertTrue(PotionItems.doses(bottle).isEmpty(), Component.literal("tells nothing"));
				ServerPlayer player = player(helper);
				stand.createMenu(0, player.getInventory(), player).getSlot(0).onTake(player, bottle);
				helper.assertTrue(has(helper, player, "strange") && !has(helper, player, "first"), Component.literal("Mystery Drink"));
			}
			cloud |= !helper.getEntities(EntityTypes.AREA_EFFECT_CLOUD).isEmpty();
			helper.setBlock(STAND, Blocks.AIR);
		}
		helper.assertTrue(cloud && strange, Component.literal("cloud " + cloud + ", strange " + strange));
		helper.getEntities(EntityTypes.AREA_EFFECT_CLOUD).forEach(AreaEffectCloud::discard);
		helper.succeed();
	}

	@GameTest
	public void vanillaPotionsBecomeOurs(GameTestHelper helper) {
		helper.assertTrue(ItemStack.isSameItemSameComponents(PotionContents.createItemStack(Items.POTION, Potions.STRONG_SWIFTNESS), potion(PotionKind.SWIFTNESS, 2, 0)),
				Component.literal("stacks with a brewed one"));
		helper.assertValueEqual(water().getMaxStackSize(), config().potionStack(), Component.literal("water bottles stack"));
		ItemStack custom = new ItemStack(Items.POTION);
		custom.set(DataComponents.POTION_CONTENTS, PotionContents.EMPTY.withEffectAdded(new MobEffectInstance(MobEffects.SPEED, 77, 7)));
		PotionContents before = custom.get(DataComponents.POTION_CONTENTS);
		PotionItems.refresh(custom);
		helper.assertValueEqual(custom.get(DataComponents.POTION_CONTENTS), before, Component.literal("custom potions stay"));
		ItemStack healing = potion(PotionKind.HEALING, 1, 0);
		helper.assertValueEqual(healing.get(DataComponents.USE_COOLDOWN).ticks(), (int) (PotionKind.HEALING.config().cooldownSeconds() * 20), Component.literal("cooldown"));
		helper.succeed();
	}

	@GameTest
	public void slotsTakeWhatBrews(GameTestHelper helper) {
		var recipes = helper.getLevel().recipeAccess();
		for (Item item : List.of(Items.POTION, Items.SPLASH_POTION, Items.POPPED_CHORUS_FRUIT, Items.ECHO_SHARD, Items.GOLDEN_APPLE, Items.RABBIT_HIDE, Items.FEATHER)) {
			helper.assertTrue(recipes.propertySet(RecipePropertySet.BREWING_REAGENTS).test(new ItemStack(item)), Component.literal(item + " is an ingredient"));
		}
		BrewingStandBlockEntity stand = stand(helper, ItemStack.EMPTY, ItemStack.EMPTY, false);
		helper.assertFalse(stand.canPlaceItem(3, water()), Component.literal("no water bottles in the ingredient slot"));
		ServerPlayer player = player(helper);
		player.getInventory().setItem(9, potion(PotionKind.SWIFTNESS, 1, 0).copyWithCount(5));
		player.openMenu(stand);
		BrewingStandMenu menu = (BrewingStandMenu) player.containerMenu;
		menu.clicked(5, 0, net.minecraft.world.inventory.ContainerInput.QUICK_MOVE, player);
		helper.assertTrue(stand.getItem(3).isEmpty() && stand.getItem(2).getCount() == 1, Component.literal("shift-click fills the bottle slots"));
		helper.assertValueEqual(player.getInventory().getItem(9).getCount(), 2, Component.literal("the rest stays"));
		player.closeContainer();
		helper.succeed();
	}

	@GameTest
	public void strengths(GameTestHelper helper) {
		Zombie zombie = helper.spawnWithNoFreeWill(EntityTypes.ZOMBIE, new BlockPos(1, 2, 1));
		MobRarity.assign(zombie, MobData.COMMON);
		double damage = zombie.getAttributeValue(Attributes.ATTACK_DAMAGE);
		zombie.addEffect(new MobEffectInstance(MobEffects.WEAKNESS, 100, 2));
		near(helper, zombie.getAttributeValue(Attributes.ATTACK_DAMAGE), damage * (1 - PotionKind.WEAKNESS.config().strengths().get(2)), "Weakness III");
		zombie.removeAllEffects();
		zombie.addEffect(new MobEffectInstance(MobEffects.STRENGTH, 100, 1));
		near(helper, zombie.getAttributeValue(Attributes.ATTACK_DAMAGE), damage * (1 + PotionKind.STRENGTH.config().strengths().get(1)), "Strength II");

		ServerPlayer player = player(helper);
		player.addEffect(new MobEffectInstance(MobEffects.HASTE, 100, 2));
		near(helper, 1.6 * player.getAttributeValue(Attributes.BLOCK_BREAK_SPEED), 1 + PotionKind.HASTE.config().strengths().get(2), "Haste III");
		near(helper, player.getAttributeValue(Attributes.ATTACK_SPEED), player.getAttributeBaseValue(Attributes.ATTACK_SPEED), "Haste leaves attacks alone");
		player.addEffect(new MobEffectInstance(MobEffects.ABSORPTION, 100, 1));
		near(helper, player.getAbsorptionAmount(), PotionKind.ABSORPTION.config().strengths().get(1), "Absorption II");
		player.setHealth(4);
		player.addEffect(new MobEffectInstance(MobEffects.INSTANT_HEALTH, 1, 2));
		player.tick();
		player.doTick();
		near(helper, player.getHealth(), 4 + PotionKind.HEALING.config().strengths().get(2), "Healing III");
		helper.succeed();
	}

	private static void near(GameTestHelper helper, double actual, double expected, String what) {
		helper.assertTrue(Math.abs(actual - expected) < 0.01, Component.literal(what + ": " + actual + ", expected " + expected));
	}

	@GameTest
	public void saturationPotionsLast(GameTestHelper helper) {
		ServerPlayer player = player(helper);
		player.getFoodData().setFoodLevel(5);
		potion(PotionKind.SATURATION, 3, 0).get(DataComponents.POTION_CONTENTS).applyToLivingEntity(player, 1);
		MobEffectInstance effect = player.getEffect(MobEffects.SATURATION);
		helper.assertTrue(effect != null && effect.getDuration() == config().longSeconds0() * 20, Component.literal("lasts"));
		for (int tick = 0; tick < 1200; tick++) {
			effect.tickServer(helper.getLevel(), player, () -> { });
		}
		near(helper, player.getFoodData().getFoodLevel(), 5 + PotionKind.SATURATION.config().strengths().get(2), "a minute of Saturation III");
		helper.succeed();
	}

	@GameTest
	public void luckRollsLootTwice(GameTestHelper helper) {
		ServerPlayer player = player(helper);
		player.getAttribute(Attributes.LUCK).setBaseValue(100);
		Zombie zombie = helper.spawnWithNoFreeWill(EntityTypes.ZOMBIE, new BlockPos(1, 2, 1));
		MobRarity.assign(zombie, MobData.COMMON);
		zombie.hurtServer(helper.getLevel(), player.damageSources().playerAttack(player), 1000);
		helper.assertValueEqual(((obujekuto.primordial.brewing.LuckyDrops) zombie).primordial$dropRolls(), 2, Component.literal("drops rolled"));

		var table = helper.getLevel().getServer().reloadableRegistries().getLootTable(
				ResourceKey.create(Registries.LOOT_TABLE, Identifier.withDefaultNamespace("chests/simple_dungeon")));
		int[] items = new int[2];
		for (int i = 0; i < 40; i++) {
			for (int lucky = 0; lucky < 2; lucky++) {
				items[lucky] += table.getRandomItems(new LootParams.Builder(helper.getLevel()).withParameter(LootContextParams.ORIGIN, player.position())
						.withLuck(lucky * 100).create(LootContextParamSets.CHEST)).size();
			}
		}
		helper.assertTrue(items[1] > items[0] * 1.5, Component.literal(items[0] + " stacks, " + items[1] + " with Luck"));
		player.getAttribute(Attributes.LUCK).setBaseValue(0);
		helper.succeed();
	}

	private static void splash(GameTestHelper helper, ItemStack potion, BlockPos at) {
		var pos = net.minecraft.world.phys.Vec3.atCenterOf(helper.absolutePos(at));
		var thrown = new net.minecraft.world.entity.projectile.throwableitemprojectile.ThrownSplashPotion(helper.getLevel(), pos.x, pos.y, pos.z, potion);
		thrown.setDeltaMovement(0, -2, 0);
		helper.getLevel().addFreshEntity(thrown);
		for (int i = 0; i < 20 && !thrown.isRemoved(); i++) {
			thrown.tick();
		}
		helper.assertTrue(thrown.isRemoved(), Component.literal("the potion broke"));
	}

	@GameTest
	public void silenceBrewsAndSplashes(GameTestHelper helper) {
		ItemStack drinkable = plan(water(), new ItemStack(Items.FEATHER)).results().getFirst();
		helper.assertValueEqual(drinkable.getHoverName().getString(), "Potion of Silence", Component.literal("name"));
		ItemStack silence = plan(drinkable, new ItemStack(Items.GUNPOWDER)).results().getFirst();
		ItemStack splashWater = PotionContents.createItemStack(Items.SPLASH_POTION, Potions.WATER);
		helper.assertTrue(ItemStack.isSameItemSameComponents(silence, plan(splashWater, new ItemStack(Items.FEATHER)).results().getFirst()), Component.literal("both ways stack"));
		helper.assertTrue(plan(silence, new ItemStack(Items.DRAGON_BREATH)) == null, Component.literal("no lingering one"));
		helper.assertTrue(plan(potion(PotionKind.SWIFTNESS, 1, 0), drinkable) == null, Component.literal("doesn't mix"));

		BlockPos middle = new BlockPos(3, 2, 3);
		helper.setBlock(middle.below(), Blocks.STONE);
		Pig pig = helper.spawnWithNoFreeWill(EntityTypes.PIG, middle.east());
		splash(helper, silence, middle);
		helper.assertTrue(pig.isSilent(), Component.literal("silenced"));
		splash(helper, splashWater, middle);
		helper.assertFalse(pig.isSilent(), Component.literal("water brings the sounds back"));
		helper.succeed();
	}

	@GameTest
	public void splashInvisibilityHidesDecorations(GameTestHelper helper) {
		BlockPos middle = new BlockPos(3, 2, 3);
		helper.setBlock(middle.below(), Blocks.STONE);
		helper.setBlock(middle.north(2), Blocks.STONE);
		var stand = helper.spawn(EntityTypes.ARMOR_STAND, middle.east());
		var frame = new net.minecraft.world.entity.decoration.ItemFrame(helper.getLevel(), helper.absolutePos(middle.north()), net.minecraft.core.Direction.SOUTH);
		helper.getLevel().addFreshEntity(frame);
		splash(helper, PotionItems.of(Items.SPLASH_POTION, List.of(new Dose(PotionKind.SWIFTNESS, 1, 0))), middle);
		helper.assertFalse(stand.isInvisible() || frame.isInvisible(), Component.literal("only Invisibility hides"));
		splash(helper, PotionItems.of(Items.SPLASH_POTION, List.of(new Dose(PotionKind.INVISIBILITY, 1, 0))), middle);
		helper.assertTrue(stand.isInvisible() && frame.isInvisible(), Component.literal("hidden"));

		ServerPlayer player = player(helper);
		for (int hit = 0; hit < 2; hit++) {
			stand.hurtServer(helper.getLevel(), player.damageSources().playerAttack(player), 1);
		}
		helper.assertTrue(stand.isRemoved(), Component.literal("a hidden armor stand still breaks"));
		var command = helper.spawn(EntityTypes.ARMOR_STAND, middle.west());
		command.setInvisible(true);
		for (int hit = 0; hit < 2; hit++) {
			command.hurtServer(helper.getLevel(), player.damageSources().playerAttack(player), 1);
		}
		helper.assertFalse(command.isRemoved(), Component.literal("one hidden by a command doesn't"));
		command.discard();
		frame.discard();
		helper.succeed();
	}

	@GameTest
	public void clericsSellEverything(GameTestHelper helper) {
		var villager = helper.spawnWithNoFreeWill(EntityTypes.VILLAGER, new BlockPos(1, 2, 1));
		var professions = helper.getLevel().registryAccess().lookupOrThrow(Registries.VILLAGER_PROFESSION);
		villager.setVillagerData(villager.getVillagerData().withProfession(professions.getOrThrow(net.minecraft.world.entity.npc.villager.VillagerProfession.CLERIC)).withLevel(5));
		List<Item> sold = villager.getOffers().stream().map(offer -> offer.getResult().getItem()).toList();
		helper.assertTrue(sold.containsAll(List.of(Items.MAGMA_CREAM, Items.GHAST_TEAR, Items.DRAGON_BREATH, Items.EXPERIENCE_BOTTLE)), Component.literal("Master sells " + sold));
		Optional<Integer> stock = villager.getOffers().stream().filter(offer -> offer.getResult().is(Items.DRAGON_BREATH)).map(offer -> offer.getMaxUses()).findFirst();
		helper.assertValueEqual(stock.orElseThrow(), 2, Component.literal("dragon's breath per restock"));
		helper.succeed();
	}

	@GameTest
	public void equalBrewsMakeTheirOwnStacks(GameTestHelper helper) {
		int fast = config().fueledBrewSeconds() * 20;
		BrewingStandBlockEntity stand = stand(helper, water(), new ItemStack(Items.SUGAR, 2), true);
		tick(helper, stand, fast + 1);
		ItemStack first = stand.getItem(0);
		for (int slot = 0; slot < 3; slot++) {
			stand.setItem(slot, water());
		}
		tick(helper, stand, fast + 1);
		helper.assertTrue(ItemStack.isSameItemSameComponents(first, stand.getItem(0)) && first != stand.getItem(0), Component.literal("a second, separate potion"));
		helper.succeed();
	}
}
