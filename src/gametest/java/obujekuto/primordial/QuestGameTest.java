package obujekuto.primordial;

import java.util.List;
import java.util.Optional;
import net.fabricmc.fabric.api.event.player.UseEntityCallback;
import net.fabricmc.fabric.api.gametest.v1.GameTest;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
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
import net.minecraft.world.inventory.ContainerInput;
import net.minecraft.world.inventory.MerchantMenu;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import obujekuto.primordial.core.config.PrimordialConfig;
import obujekuto.primordial.quest.Difficulty;
import obujekuto.primordial.quest.QuestData;
import obujekuto.primordial.quest.QuestTask;
import obujekuto.primordial.quest.Quests;
import obujekuto.primordial.rarity.Rarity;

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

	/** A weaponsmith book holding its common task with zombies picked. */
	private static ItemStack zombieBook(ServerPlayer player) {
		ItemStack book = Quests.blank("weaponsmith", Difficulty.MEDIUM);
		player.getInventory().setItem(0, book);
		do {
			QuestData.set(book, QuestData.get(book).orElseThrow().withTask(Optional.empty()));
			Quests.roll(book, player);
		} while (!QuestData.get(book).orElseThrow().task().orElseThrow().equals("weaponsmith_common")
				|| !QuestData.get(book).orElseThrow().picked().equals(java.util.List.of(0)));
		return book;
	}

	/** The Quest Books a villager sells, as "name price". */
	private static List<String> books(Villager villager) {
		return villager.getOffers().stream().filter(offer -> QuestData.get(offer.getResult()).isPresent())
				.map(offer -> offer.getResult().getHoverName().getString() + " " + offer.getCostA().getCount()).toList();
	}

	@GameTest
	public void everyProfessionSellsAQuestBook(GameTestHelper helper) {
		Villager fletcher = villager(helper, VillagerProfession.FLETCHER);
		Quests.offer(fletcher);
		Quests.offer(fletcher);
		helper.assertValueEqual(books(fletcher), List.of("Easy Fletcher Quest 4"), Component.literal("a Novice's books"));
		fletcher.setVillagerData(fletcher.getVillagerData().withLevel(3));
		Quests.offer(fletcher);
		helper.assertValueEqual(books(fletcher), List.of("Medium Fletcher Quest 8", "Easy Fletcher Quest 4"), Component.literal("a Journeyman's books"));
		fletcher.setVillagerData(fletcher.getVillagerData().withLevel(5));
		Quests.offer(fletcher);
		helper.assertValueEqual(books(fletcher), List.of("Hard Fletcher Quest 12", "Medium Fletcher Quest 8"), Component.literal("a Master's books"));
		fletcher.getOffers().stream().filter(offer -> offer.getCostA().getCount() == 8).findFirst().orElseThrow().increaseUses();
		Quests.offer(fletcher);
		helper.assertValueEqual(fletcher.getOffers().stream().filter(offer -> offer.getCostA().getCount() == 8).findFirst().orElseThrow().getUses(), 1,
				Component.literal("sold books stay sold"));

		var pool = PrimordialConfig.get().questPool().values();
		for (String profession : List.of("armorer", "butcher", "cartographer", "cleric", "farmer", "fisherman", "fletcher",
				"leatherworker", "librarian", "mason", "shepherd", "toolsmith", "weaponsmith")) {
			for (Difficulty difficulty : Difficulty.values()) {
				long tasks = pool.stream().filter(t -> t.profession().equals(profession) && Difficulty.of(t) == difficulty).count();
				helper.assertTrue(tasks >= 2, Component.literal(profession + " has " + tasks + " " + difficulty + " tasks"));
			}
		}
		helper.succeed();
	}

	@GameTest
	public void booksRollTrackAndTurnIn(GameTestHelper helper) {
		ServerPlayer player = player(helper);
		ItemStack book = zombieBook(player);
		QuestData quest = QuestData.get(book).orElseThrow();
		QuestTask task = PrimordialConfig.get().questPool().get("weaponsmith_common");
		int expected = (int) Math.ceil(task.counts().getFirst() * PrimordialConfig.get().quests().count(quest.rarity()));
		helper.assertValueEqual(quest.counts(), java.util.List.of(expected), Component.literal("count scales with rarity"));
		helper.assertValueEqual(quest.xp(), (int) Math.round(75 * PrimordialConfig.get().quests().reward(quest.rarity())), Component.literal("XP follows task and rarity"));
		helper.assertTrue(book.get(DataComponents.LORE).lines().getFirst().getString().equals("Slay zombies with melee 0/" + expected),
				Component.literal("lore " + book.get(DataComponents.LORE).lines()));

		Zombie zombie = helper.spawn(EntityTypes.ZOMBIE, new BlockPos(1, 2, 2));
		// a modifier could dodge the hit
		obujekuto.primordial.mob.MobRarity.assign(zombie, obujekuto.primordial.core.data.MobData.COMMON);
		zombie.hurtServer(helper.getLevel(), player.damageSources().playerAttack(player), 1000);
		helper.assertValueEqual(QuestData.get(book).orElseThrow().progress(0), 1, Component.literal("a melee kill counts"));
		Quests.progress(player, QuestTask.Type.KILL_MELEE, t -> true, 1000);
		var pages = book.get(DataComponents.WRITTEN_BOOK_CONTENT).getPages(false);
		helper.assertValueEqual(pages.size(), 1, Component.literal("one page"));
		helper.assertTrue(pages.getFirst().getString().contains("More zombies") && pages.getFirst().getString().contains(expected + "/" + expected),
				Component.literal("pages " + pages));
		helper.assertValueEqual(book.getHoverName().getString(), "Medium Weaponsmith Quest", Component.literal("the pages keep the name"));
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
		helper.assertTrue(player.getInventory().countItem(Items.EMERALD) >= 8, Component.literal("and at least the book's price"));
		helper.assertValueEqual(weaponsmith.getVillagerData().level(), 2, Component.literal("the weaponsmith levels up"));
		helper.assertValueEqual(weaponsmith.getVillagerXp(), 30, Component.literal("on 30 experience"));
		helper.succeed();
	}

	@GameTest
	public void usingADoneBookKeepsIt(GameTestHelper helper) {
		ServerPlayer player = player(helper);
		ItemStack book = zombieBook(player);
		Quests.progress(player, QuestTask.Type.KILL_MELEE, t -> true, 1000);
		player.setItemInHand(InteractionHand.MAIN_HAND, book);
		player.gameMode.useItem(player, helper.getLevel(), book, InteractionHand.MAIN_HAND);
		helper.assertTrue(QuestData.get(player.getMainHandItem()).isPresent(), Component.literal("reading keeps the book"));

		BlockPos lectern = new BlockPos(3, 2, 3);
		helper.setBlock(lectern, Blocks.LECTERN);
		BlockPos at = helper.absolutePos(lectern);
		player.gameMode.useItemOn(player, helper.getLevel(), player.getMainHandItem(), InteractionHand.MAIN_HAND,
				new BlockHitResult(Vec3.atCenterOf(at), Direction.UP, at, false));
		helper.assertTrue(QuestData.get(player.getMainHandItem()).isPresent(), Component.literal("a lectern doesn't take it"));
		helper.succeed();
	}

	@GameTest
	public void mixedTasksTrackEachTarget(GameTestHelper helper) {
		ServerPlayer player = player(helper);
		ItemStack book = Quests.blank("weaponsmith", Difficulty.MEDIUM);
		QuestData.set(book, new QuestData("weaponsmith", Difficulty.MEDIUM, Optional.of("weaponsmith_night_shift"), Rarity.COMMON, List.of(2, 1), List.of(), 10, 1,
				List.of(0, 1), List.of()));
		player.getInventory().setItem(0, book);
		for (int i = 0; i < 3; i++) {
			helper.spawn(EntityTypes.ZOMBIE, new BlockPos(1, 2, 2)).hurtServer(helper.getLevel(), player.damageSources().playerAttack(player), 1000);
		}
		helper.assertValueEqual(book.get(DataComponents.LORE).lines().stream().map(Component::getString).toList(),
				List.of("Slay zombies with melee 2/2", "Slay skeletons with melee 0/1", "10 XP, 1 Emerald"), Component.literal("lore"));
		helper.assertFalse(QuestData.get(book).orElseThrow().done(), Component.literal("skeletons are still left"));
		helper.spawn(EntityTypes.SKELETON, new BlockPos(1, 2, 2)).hurtServer(helper.getLevel(), player.damageSources().playerAttack(player), 1000);
		helper.assertTrue(QuestData.get(book).orElseThrow().done(), Component.literal("both met"));
		helper.succeed();
	}

	/** Every quest, with each of its targets and its biggest numbers, fits the 14 lines of a book page. */
	@GameTest
	public void everyQuestFitsOnePage(GameTestHelper helper) {
		PrimordialConfig.get().questPool().forEach((id, task) -> {
			for (int choice = 0; choice < task.choices().size(); choice++) {
				int second = (choice + 1) % task.choices().size();
				List<Integer> picked = !task.mixed() ? List.of(choice) : List.of(choice, second);
				ItemStack book = Quests.blank("mason", Difficulty.EASY);
				QuestData.set(book, new QuestData("mason", Difficulty.EASY, Optional.of(id), Rarity.EPIC,
						picked.stream().map(i -> task.counts().get(task.mixed() ? i : 0) * 5).toList(), List.of(), 4800, 100, picked, List.of()));
				Quests.draw(book);
				String page = book.get(DataComponents.WRITTEN_BOOK_CONTENT).getPages(false).getFirst().getString();
				int lines = page.lines().mapToInt(QuestGameTest::bookLines).sum();
				helper.assertTrue(lines <= 14, Component.literal(id + " takes " + lines + " lines: " + page));
			}
		});
		helper.succeed();
	}

	/** Lines a paragraph takes in a book, 114 pixels wide in the default font. */
	private static int bookLines(String paragraph) {
		int lines = 1;
		int width = 0;
		for (String word : paragraph.split(" ")) {
			int wordWidth = word.chars().map(c -> switch (c) {
				case 'i', '.', ',', '!', ':' -> 2;
				case 'l', '\'' -> 3;
				case 't', 'I' -> 4;
				case 'f', 'k' -> 5;
				default -> 6;
			}).sum();
			if (width > 0 && width + 4 + wordWidth > 114) {
				lines++;
				width = wordWidth;
			} else {
				width += (width > 0 ? 4 : 0) + wordWidth;
			}
		}
		return lines;
	}

	/** Hard mason books: an Ender Dragon is 1 in 100, a bastion 43, and specials are always Epic with their count as listed. */
	@GameTest
	public void booksRollByChance(GameTestHelper helper) {
		ServerPlayer player = player(helper);
		var pool = PrimordialConfig.get().questPool();
		var rolls = new java.util.HashMap<String, Integer>();
		for (int i = 0; i < 4000; i++) {
			ItemStack book = Quests.blank("mason", Difficulty.HARD);
			Quests.roll(book, player);
			QuestData quest = QuestData.get(book).orElseThrow();
			String task = quest.task().orElseThrow();
			rolls.merge(task, 1, Integer::sum);
			helper.assertTrue(!task.startsWith("special_") || quest.rarity() == Rarity.EPIC && quest.counts().equals(List.of(1)), Component.literal("special " + quest));
		}
		double total = rolls.keySet().stream().mapToDouble(task -> pool.get(task).chance()).sum();
		rolls.forEach((task, times) -> helper.assertTrue(Math.abs(times / 4000.0 - pool.get(task).chance() / total) < 0.05,
				Component.literal(task + " rolled " + times + " times in 4000")));
		helper.assertValueEqual(rolls.size(), 6, Component.literal("both mason tasks and the four specials"));
		helper.succeed();
	}

	@GameTest
	public void hardTasksPayMost(GameTestHelper helper) {
		var pool = PrimordialConfig.get().questPool();
		helper.assertTrue(pool.get("farmer_saplings").reward() < pool.get("weaponsmith_common").reward()
				&& pool.get("weaponsmith_common").reward() < pool.get("armorer_raid").reward(), Component.literal("saplings < zombies < a raid"));
		helper.succeed();
	}

	@GameTest
	public void aFourthBookClosesTheTrades(GameTestHelper helper) {
		ServerPlayer player = player(helper);
		Villager mason = villager(helper, VillagerProfession.MASON);
		for (int i = 0; i < 3; i++) {
			player.getInventory().add(Quests.blank("mason", Difficulty.EASY));
		}
		player.getInventory().add(new ItemStack(Items.EMERALD, 8));
		Quests.offer(mason);
		int quest = java.util.stream.IntStream.range(0, mason.getOffers().size())
				.filter(i -> QuestData.get(mason.getOffers().get(i).getResult()).isPresent()).findFirst().orElseThrow();

		mason.setTradingPlayer(player);
		mason.openTradingScreen(player, Component.literal("Mason"), 1);
		((MerchantMenu) player.containerMenu).tryMoveItems(quest);
		helper.assertTrue(player.containerMenu == player.inventoryMenu, Component.literal("picking the trade closes the menu"));

		mason.setTradingPlayer(player);
		mason.openTradingScreen(player, Component.literal("Mason"), 1);
		MerchantMenu menu = (MerchantMenu) player.containerMenu;
		menu.setSelectionHint(quest);
		menu.getSlot(0).set(new ItemStack(Items.EMERALD, 4));
		helper.assertTrue(QuestData.get(menu.getSlot(2).getItem()).isPresent(), Component.literal("the book is on offer"));
		menu.clicked(2, 0, ContainerInput.PICKUP, player);
		helper.assertTrue(player.containerMenu == player.inventoryMenu, Component.literal("so does taking the book"));
		helper.assertValueEqual(Quests.books(player).size(), 3, Component.literal("still three books"));
		helper.assertValueEqual(player.getInventory().countItem(Items.EMERALD), 12, Component.literal("the emeralds come back"));
		helper.succeed();
	}

	@GameTest
	public void booksAreGoneOutsideTheInventory(GameTestHelper helper) {
		ServerPlayer player = player(helper);
		ItemStack dropped = Quests.blank("mason", Difficulty.EASY);
		ItemEntity item = new ItemEntity(helper.getLevel(), player.getX(), player.getY(), player.getZ(), dropped);
		helper.getLevel().addFreshEntity(item);
		helper.assertTrue(item.isRemoved(), Component.literal("a dropped book is gone"));

		ItemStack crafted = Quests.blank("mason", Difficulty.EASY);
		player.inventoryMenu.getSlot(1).set(crafted);
		player.inventoryMenu.broadcastChanges();
		helper.assertTrue(player.inventoryMenu.getSlot(1).getItem().isEmpty(), Component.literal("a book in the crafting grid is gone"));

		for (int i = 0; i < 3; i++) {
			player.getInventory().add(Quests.blank("mason", Difficulty.EASY));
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
		helper.assertValueEqual(player.getFoodData().getFoodLevel(), 3, Component.literal("golden carrot fills 3"));
		helper.assertValueEqual(player.getFoodData().getSaturationLevel(), 3f, Component.literal("saturation capped by food"));
		player.getFoodData().setFoodLevel(0);
		new ItemStack(Items.RABBIT_STEW).finishUsingItem(helper.getLevel(), player);
		helper.assertValueEqual(player.getFoodData().getFoodLevel(), 10, Component.literal("rabbit stew feeds 10"));
		helper.succeed();
	}
}
