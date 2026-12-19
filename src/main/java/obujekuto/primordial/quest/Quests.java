package obujekuto.primordial.quest;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.concurrent.ThreadLocalRandom;
import java.util.function.Predicate;
import net.fabricmc.fabric.api.entity.event.v1.ServerLivingEntityEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerEntityEvents;
import net.fabricmc.fabric.api.event.player.PlayerBlockBreakEvents;
import net.fabricmc.fabric.api.event.player.UseBlockCallback;
import net.fabricmc.fabric.api.event.player.UseEntityCallback;
import net.fabricmc.fabric.api.event.player.UseItemCallback;
import net.minecraft.ChatFormatting;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.animal.allay.Allay;
import net.minecraft.world.entity.decoration.ArmorStand;
import net.minecraft.world.entity.decoration.ItemFrame;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.npc.villager.Villager;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.projectile.arrow.AbstractArrow;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.component.ItemLore;
import net.minecraft.world.item.enchantment.EnchantmentHelper;
import net.minecraft.world.item.enchantment.Enchantments;
import net.minecraft.world.item.trading.ItemCost;
import net.minecraft.world.item.trading.MerchantOffer;
import net.minecraft.world.level.block.ChiseledBookShelfBlock;
import net.minecraft.world.level.block.DecoratedPotBlock;
import net.minecraft.world.level.block.ShelfBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.IntegerProperty;
import obujekuto.primordial.core.config.PrimordialConfig;
import obujekuto.primordial.rarity.Rarity;

/**
 * Villager quests. Every profession with tasks in the quest pool sells a Quest Book (a knowledge book that does
 * nothing when used). The book rolls a task when its buyer first carries it, scaled by their XP level and a rarity;
 * its lore tracks progress, and it glows once done. A villager of the same profession takes a done book for XP and
 * emeralds. A book that leaves its owner's inventory, or whose owner dies, is gone.
 */
public final class Quests {
	private Quests() {
	}

	public static void register() {
		UseItemCallback.EVENT.register((player, level, hand) -> {
			ItemStack stack = player.getItemInHand(hand);
			if (QuestData.get(stack).isPresent()) {
				return InteractionResult.FAIL;
			}
			if (stack.is(Items.MAP) && player instanceof ServerPlayer serverPlayer) {
				String biome = level.getBiome(player.blockPosition()).getRegisteredName();
				progress(serverPlayer, QuestTask.Type.MAP, task -> task.targets().contains(biome), 1);
			}
			return InteractionResult.PASS;
		});
		UseEntityCallback.EVENT.register((player, level, hand, entity, hit) -> {
			ItemStack stack = player.getItemInHand(hand);
			Optional<QuestData> quest = QuestData.get(stack);
			if (quest.isEmpty() || level.isClientSide()) {
				return InteractionResult.PASS;
			}
			if (entity instanceof Villager villager && quest.get().done() && quest.get().profession().equals(profession(villager))) {
				turnIn((ServerPlayer) player, villager, stack, quest.get());
				return InteractionResult.SUCCESS;
			}
			if (entity instanceof ItemFrame || entity instanceof ArmorStand || entity instanceof Allay) {
				stack.setCount(0);
				return InteractionResult.FAIL;
			}
			return InteractionResult.PASS;
		});
		UseBlockCallback.EVENT.register((player, level, hand, hit) -> {
			ItemStack stack = player.getItemInHand(hand);
			if (QuestData.get(stack).isEmpty() || level.isClientSide()) {
				return InteractionResult.PASS;
			}
			var block = level.getBlockState(hit.getBlockPos()).getBlock();
			if (block instanceof DecoratedPotBlock || block instanceof ShelfBlock || block instanceof ChiseledBookShelfBlock) {
				stack.setCount(0);
				return InteractionResult.FAIL;
			}
			return InteractionResult.PASS;
		});
		ServerEntityEvents.ENTITY_LOAD.register((entity, level) -> {
			if (entity instanceof ItemEntity item && QuestData.get(item.getItem()).isPresent()) {
				item.discard();
			}
		});
		ServerLivingEntityEvents.AFTER_DEATH.register((entity, source) -> {
			if (entity instanceof ServerPlayer player) {
				for (ItemStack book : books(player)) {
					book.setCount(0);
				}
				return;
			}
			if (source.getEntity() instanceof ServerPlayer player) {
				String id = BuiltInRegistries.ENTITY_TYPE.getKey(entity.getType()).toString();
				boolean arrow = source.getDirectEntity() instanceof AbstractArrow;
				boolean melee = source.getDirectEntity() == player;
				progress(player, null, task -> task.targets().contains(id) && (task.type() == QuestTask.Type.KILL
						|| task.type() == QuestTask.Type.KILL_BOW && arrow || task.type() == QuestTask.Type.KILL_MELEE && melee), 1);
			}
		});
		PlayerBlockBreakEvents.AFTER.register((level, player, pos, state, blockEntity) -> {
			if (player instanceof ServerPlayer serverPlayer && grown(state) && EnchantmentHelper.getItemEnchantmentLevel(
					level.registryAccess().lookupOrThrow(Registries.ENCHANTMENT).getOrThrow(Enchantments.SILK_TOUCH), player.getMainHandItem()) == 0) {
				String id = BuiltInRegistries.BLOCK.getKey(state.getBlock()).toString();
				progress(serverPlayer, QuestTask.Type.BREAK, task -> task.targets().contains(id), 1);
			}
		});
	}

	/** A block without an age, or one at its last age: a crop only counts fully grown. */
	private static boolean grown(BlockState state) {
		for (var property : state.getProperties()) {
			if (property instanceof IntegerProperty age && age.getName().equals("age")) {
				return state.getValue(age) == age.getPossibleValues().stream().mapToInt(Integer::intValue).max().orElse(0);
			}
		}
		return true;
	}

	/** The villager's profession as the quest pool names it, such as "fletcher". */
	public static String profession(Villager villager) {
		return villager.getVillagerData().profession().unwrapKey().map(key -> key.identifier().getPath()).orElse("none");
	}

	/** A fresh Quest Book of a profession, before it rolls its task. */
	public static ItemStack blank(String profession) {
		ItemStack stack = new ItemStack(Items.KNOWLEDGE_BOOK);
		QuestData.set(stack, new QuestData(profession, Optional.empty(), Rarity.COMMON, 0, 0, 0, 0));
		stack.remove(DataComponents.RECIPES);
		draw(stack);
		return stack;
	}

	/** Villagers whose profession has tasks sell Quest Books, added when a player opens their trades. */
	public static void offer(Villager villager) {
		String profession = profession(villager);
		QuestConfig config = PrimordialConfig.get().quests();
		if (PrimordialConfig.get().questPool().values().stream().noneMatch(task -> task.profession().equals(profession))
				|| villager.getOffers().stream().anyMatch(offer -> QuestData.get(offer.getResult()).isPresent())) {
			return;
		}
		villager.getOffers().add(new MerchantOffer(new ItemCost(Items.EMERALD, config.price()), Optional.empty(), blank(profession), 0,
				config.booksPerRestock(), 0, 0.05f, 0));
	}

	/** Quest Books the player holds: in their inventory and on their cursor. */
	public static List<ItemStack> books(Player player) {
		List<ItemStack> books = new ArrayList<>();
		for (int slot = 0; slot < player.getInventory().getContainerSize(); slot++) {
			ItemStack stack = player.getInventory().getItem(slot);
			if (QuestData.get(stack).isPresent()) {
				books.add(stack);
			}
		}
		if (QuestData.get(player.containerMenu.getCarried()).isPresent()) {
			books.add(player.containerMenu.getCarried());
		}
		return books;
	}

	/** Whether the player may buy another Quest Book. */
	public static boolean canTake(Player player) {
		return books(player).size() < PrimordialConfig.get().quests().maxBooks();
	}

	/** Gives a fresh book its task, from the profession's tasks the player's XP level reaches, and its rarity. */
	public static void roll(ItemStack stack, ServerPlayer player) {
		QuestData blank = QuestData.get(stack).orElseThrow();
		QuestConfig config = PrimordialConfig.get().quests();
		int level = player.experienceLevel;
		List<String> tasks = PrimordialConfig.get().questPool().entrySet().stream()
				.filter(entry -> entry.getValue().profession().equals(blank.profession()) && entry.getValue().minLevel() <= level)
				.map(java.util.Map.Entry::getKey).sorted().toList();
		if (tasks.isEmpty()) {
			return;
		}
		ThreadLocalRandom random = ThreadLocalRandom.current();
		String id = tasks.get(random.nextInt(tasks.size()));
		QuestTask task = PrimordialConfig.get().questPool().get(id);
		List<Rarity> rarities = List.of(Rarity.COMMON, Rarity.UNCOMMON, Rarity.RARE, Rarity.EPIC);
		int roll = random.nextInt(Math.max(1, rarities.stream().mapToInt(config::weight).sum()));
		Rarity rarity = Rarity.COMMON;
		for (Rarity candidate : rarities) {
			roll -= config.weight(candidate);
			if (roll < 0) {
				rarity = candidate;
				break;
			}
		}
		double scale = task.scales() ? Math.min(config.countMaxScale(), 1 + level * config.countPerLevel()) : 1;
		int count = (int) Math.ceil(task.count() * scale * config.count(rarity));
		int xp = (int) Math.round(config.xpLevels() * player.getXpNeededForNextLevel() * config.reward(rarity) * task.reward());
		int emeralds = Math.max(1, (int) Math.round(config.emeraldsBase() * config.reward(rarity) * task.reward()));
		QuestData.set(stack, new QuestData(blank.profession(), Optional.of(id), rarity, count, 0, xp, emeralds));
		draw(stack);
	}

	/**
	 * Counts {@code amount} toward every unfinished book the player holds whose task matches; a book that reaches its
	 * count turns done. {@code type} null means {@code matches} checks the type itself.
	 */
	public static void progress(ServerPlayer player, QuestTask.Type type, Predicate<QuestTask> matches, int amount) {
		for (ItemStack book : books(player)) {
			QuestData data = QuestData.get(book).orElseThrow();
			QuestTask task = data.task().map(PrimordialConfig.get().questPool()::get).orElse(null);
			if (task == null || data.done() || type != null && task.type() != type || !matches.test(task)) {
				continue;
			}
			QuestData updated = data.withProgress(Math.min(data.count(), data.progress() + amount));
			QuestData.set(book, updated);
			draw(book);
			if (updated.done()) {
				player.level().playSound(null, player.getX(), player.getY(), player.getZ(), SoundEvents.PLAYER_LEVELUP, SoundSource.PLAYERS, 0.6f, 1.4f);
			}
		}
	}

	private static void turnIn(ServerPlayer player, Villager villager, ItemStack book, QuestData quest) {
		book.setCount(0);
		player.giveExperiencePoints(quest.xp());
		ItemStack emeralds = new ItemStack(Items.EMERALD, quest.emeralds());
		if (!player.getInventory().add(emeralds)) {
			player.spawnAtLocation(player.level(), emeralds);
		}
		villager.playSound(SoundEvents.VILLAGER_YES, 1, 1);
		player.level().playSound(null, player.getX(), player.getY(), player.getZ(), SoundEvents.EXPERIENCE_ORB_PICKUP, SoundSource.PLAYERS, 0.8f, 1);
	}

	/** Name in the rarity's color, the task and its progress, the reward, and a glint once done. */
	public static void draw(ItemStack stack) {
		QuestData data = QuestData.get(stack).orElseThrow();
		String profession = Character.toUpperCase(data.profession().charAt(0)) + data.profession().substring(1);
		Component name = Component.literal(profession + " Quest");
		QuestTask task = data.task().map(PrimordialConfig.get().questPool()::get).orElse(null);
		if (task == null) {
			stack.set(DataComponents.ITEM_NAME, name);
			return;
		}
		stack.set(DataComponents.ITEM_NAME, data.rarity() == Rarity.COMMON ? name : name.copy().withStyle(data.rarity().color()));
		stack.set(DataComponents.LORE, new ItemLore(List.of(
				Component.literal(task.text() + " " + data.progress() + "/" + data.count())
						.withStyle(style -> style.withColor(data.done() ? ChatFormatting.GREEN : ChatFormatting.GRAY).withItalic(false)),
				Component.literal(data.xp() + " XP, " + data.emeralds() + (data.emeralds() == 1 ? " Emerald" : " Emeralds"))
						.withStyle(style -> style.withColor(ChatFormatting.DARK_GREEN).withItalic(false)))));
		if (data.done()) {
			stack.set(DataComponents.ENCHANTMENT_GLINT_OVERRIDE, true);
		}
	}

	/** Called for every stack ticking in a player's inventory: a fresh book rolls its task. */
	public static void tick(ItemStack stack, Entity holder) {
		if (holder instanceof ServerPlayer player) {
			QuestData.get(stack).filter(data -> data.task().isEmpty()).ifPresent(data -> roll(stack, player));
		}
	}
}
