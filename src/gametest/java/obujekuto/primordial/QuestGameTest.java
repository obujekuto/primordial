package obujekuto.primordial;

import java.util.Optional;
import net.fabricmc.fabric.api.event.player.UseEntityCallback;
import net.fabricmc.fabric.api.gametest.v1.GameTest;
import net.minecraft.core.BlockPos;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.Registries;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.monster.zombie.Zombie;
import net.minecraft.world.entity.npc.villager.Villager;
import net.minecraft.world.entity.npc.villager.VillagerProfession;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.phys.Vec3;
import obujekuto.primordial.core.config.PrimordialConfig;
import obujekuto.primordial.quest.QuestData;
import obujekuto.primordial.quest.QuestTask;
import obujekuto.primordial.quest.Quests;

public class QuestGameTest {
	private static ServerPlayer player(GameTestHelper helper) {
		ServerPlayer player = helper.makeMockServerPlayerInLevel();
		Vec3 at = helper.absoluteVec(Vec3.atBottomCenterOf(new BlockPos(1, 2, 1)));
		player.snapTo(at.x, at.y, at.z, 0, 0);
		return player;
	}

	private static Villager villager(GameTestHelper helper, net.minecraft.resources.ResourceKey<VillagerProfession> profession) {
		Villager villager = helper.spawn(EntityTypes.VILLAGER, new BlockPos(2, 2, 2));
		villager.setVillagerData(villager.getVillagerData().withProfession(
				helper.getLevel().registryAccess().lookupOrThrow(Registries.VILLAGER_PROFESSION).getOrThrow(profession)));
		return villager;
	}

	/** A weaponsmith book holding its common task with zombies picked, rolled at the player's level. */
	private static ItemStack zombieBook(ServerPlayer player) {
		ItemStack book = Quests.blank("weaponsmith");
		player.getInventory().setItem(0, book);
		do {
			QuestData.set(book, QuestData.get(book).orElseThrow().withTask(Optional.empty()));
			Quests.roll(book, player);
		} while (!QuestData.get(book).orElseThrow().task().orElseThrow().equals("weaponsmith_common")
				|| !QuestData.get(book).orElseThrow().picked().equals(java.util.List.of(0)));
		return book;
	}

	@GameTest
	public void everyProfessionSellsAQuestBook(GameTestHelper helper) {
		Villager fletcher = villager(helper, VillagerProfession.FLETCHER);
		Quests.offer(fletcher);
		Quests.offer(fletcher);
		helper.assertValueEqual(fletcher.getOffers().stream().filter(offer -> QuestData.get(offer.getResult()).isPresent()).count(), 1L,
				Component.literal("one Quest Book offer"));
		var offer = fletcher.getOffers().stream().filter(o -> QuestData.get(o.getResult()).isPresent()).findFirst().orElseThrow();
		helper.assertTrue(offer.getCostA().is(Items.EMERALD) && offer.getCostA().getCount() == 4, Component.literal("for 4 emeralds"));
		helper.assertValueEqual(offer.getResult().get(DataComponents.ITEM_NAME).getString(), "Fletcher Quest", Component.literal("name"));
		for (String profession : java.util.List.of("armorer", "butcher", "cartographer", "cleric", "farmer", "fisherman", "fletcher",
				"leatherworker", "librarian", "mason", "shepherd", "toolsmith", "weaponsmith")) {
			long tasks = PrimordialConfig.get().questPool().values().stream().filter(t -> t.profession().equals(profession)).count();
			long starter = PrimordialConfig.get().questPool().values().stream().filter(t -> t.profession().equals(profession) && t.minLevel() == 0).count();
			helper.assertTrue(tasks >= 3 && starter >= 1, Component.literal(profession + " has " + tasks + " tasks, " + starter + " at level 0"));
		}
		helper.succeed();
	}

	@GameTest
	public void booksRollTrackAndTurnIn(GameTestHelper helper) {
		ServerPlayer player = player(helper);
		player.setExperienceLevels(10);
		ItemStack book = zombieBook(player);
		QuestData quest = QuestData.get(book).orElseThrow();
		QuestTask task = PrimordialConfig.get().questPool().get("weaponsmith_common");
		int expected = (int) Math.ceil(task.count() * (1 + 10 * 0.03) * PrimordialConfig.get().quests().count(quest.rarity()));
		helper.assertValueEqual(quest.count(), expected, Component.literal("count scales with level and rarity"));
		helper.assertTrue(book.get(DataComponents.LORE).lines().getFirst().getString().equals("Cut down zombies 0/" + expected),
				Component.literal("lore " + book.get(DataComponents.LORE).lines()));

		Zombie zombie = helper.spawn(EntityTypes.ZOMBIE, new BlockPos(1, 2, 2));
		zombie.hurtServer(helper.getLevel(), player.damageSources().playerAttack(player), 1000);
		helper.assertValueEqual(QuestData.get(book).orElseThrow().progress(), 1, Component.literal("a melee kill counts"));
		Quests.progress(player, QuestTask.Type.KILL_MELEE, t -> true, 1000);
		helper.assertTrue(QuestData.get(book).orElseThrow().done() && Boolean.TRUE.equals(book.get(DataComponents.ENCHANTMENT_GLINT_OVERRIDE)),
				Component.literal("done books glow"));

		player.setItemInHand(InteractionHand.MAIN_HAND, book);
		Villager fletcher = villager(helper, VillagerProfession.FLETCHER);
		UseEntityCallback.EVENT.invoker().interact(player, helper.getLevel(), InteractionHand.MAIN_HAND, fletcher, null);
		helper.assertFalse(book.isEmpty(), Component.literal("a fletcher won't take a weaponsmith's book"));
		Villager weaponsmith = villager(helper, VillagerProfession.WEAPONSMITH);
		int levelBefore = player.experienceLevel;
		UseEntityCallback.EVENT.invoker().interact(player, helper.getLevel(), InteractionHand.MAIN_HAND, weaponsmith, null);
		helper.assertTrue(book.isEmpty(), Component.literal("the weaponsmith takes it"));
		helper.assertTrue(player.experienceLevel > levelBefore, Component.literal("at least a level of XP"));
		helper.assertTrue(player.getInventory().countItem(Items.EMERALD) >= 4, Component.literal("and emeralds"));
		helper.succeed();
	}

	@GameTest
	public void booksAreGoneOutsideTheInventory(GameTestHelper helper) {
		ServerPlayer player = player(helper);
		ItemStack dropped = Quests.blank("mason");
		ItemEntity item = new ItemEntity(helper.getLevel(), player.getX(), player.getY(), player.getZ(), dropped);
		helper.getLevel().addFreshEntity(item);
		helper.assertTrue(item.isRemoved(), Component.literal("a dropped book is gone"));

		ItemStack crafted = Quests.blank("mason");
		player.inventoryMenu.getSlot(1).set(crafted);
		player.inventoryMenu.broadcastChanges();
		helper.assertTrue(player.inventoryMenu.getSlot(1).getItem().isEmpty(), Component.literal("a book in the crafting grid is gone"));

		for (int i = 0; i < 3; i++) {
			player.getInventory().add(Quests.blank("mason"));
		}
		helper.assertFalse(Quests.canTake(player), Component.literal("three books is the most"));
		player.die(player.damageSources().generic());
		helper.assertTrue(Quests.books(player).isEmpty(), Component.literal("dying abandons them"));
		helper.succeed();
	}

	@GameTest
	public void effortFeedsMore(GameTestHelper helper) {
		ServerPlayer player = player(helper);
		player.getFoodData().setFoodLevel(0);
		player.getFoodData().setSaturation(0);
		new ItemStack(Items.GOLDEN_CARROT).finishUsingItem(helper.getLevel(), player);
		helper.assertValueEqual(player.getFoodData().getFoodLevel(), 5, Component.literal("golden carrot nerfed to 5"));
		helper.assertValueEqual(player.getFoodData().getSaturationLevel(), 5f, Component.literal("saturation capped by food"));
		player.getFoodData().setFoodLevel(0);
		new ItemStack(Items.RABBIT_STEW).finishUsingItem(helper.getLevel(), player);
		helper.assertValueEqual(player.getFoodData().getFoodLevel(), 14, Component.literal("rabbit stew feeds 14"));
		helper.assertTrue(player.hasEffect(net.minecraft.world.effect.MobEffects.REGENERATION), Component.literal("and regenerates"));
		helper.succeed();
	}
}
