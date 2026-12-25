package obujekuto.primordial.quest;

import java.util.ArrayList;
import java.util.Collections;
import java.util.EnumMap;
import java.util.EnumSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.WeakHashMap;
import java.util.concurrent.ThreadLocalRandom;
import java.util.function.Predicate;
import java.util.stream.IntStream;
import java.util.stream.Stream;
import net.fabricmc.fabric.api.entity.event.v1.ServerLivingEntityEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerEntityEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.TamableAnimal;
import net.minecraft.world.entity.raid.Raider;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.levelgen.structure.StructureStart;
import net.minecraft.world.phys.Vec3;
import net.fabricmc.fabric.api.event.player.PlayerBlockBreakEvents;
import net.fabricmc.fabric.api.event.player.UseBlockCallback;
import net.fabricmc.fabric.api.event.player.UseEntityCallback;
import net.fabricmc.fabric.api.event.player.UseItemCallback;
import net.minecraft.ChatFormatting;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.network.Filterable;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.animal.allay.Allay;
import net.minecraft.world.entity.decoration.ArmorStand;
import net.minecraft.world.entity.decoration.ItemFrame;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.npc.villager.Villager;
import net.minecraft.world.entity.npc.villager.VillagerData;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.projectile.arrow.AbstractArrow;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.component.ItemLore;
import net.minecraft.world.item.component.TooltipDisplay;
import net.minecraft.world.item.component.WrittenBookContent;
import net.minecraft.world.item.enchantment.EnchantmentHelper;
import net.minecraft.world.item.enchantment.Enchantments;
import net.minecraft.world.item.trading.ItemCost;
import net.minecraft.world.item.trading.MerchantOffer;
import net.minecraft.world.level.block.ChiseledBookShelfBlock;
import net.minecraft.world.level.block.DecoratedPotBlock;
import net.minecraft.world.level.block.LecternBlock;
import net.minecraft.world.level.block.ShelfBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.IntegerProperty;
import obujekuto.primordial.core.config.PrimordialConfig;
import obujekuto.primordial.core.data.MobData;
import obujekuto.primordial.core.data.PrimordialData;
import obujekuto.primordial.mixin.quest.VillagerInvoker;
import obujekuto.primordial.mob.KillerBunny;
import obujekuto.primordial.rarity.Rarity;
import obujekuto.primordial.season.Season;
import obujekuto.primordial.season.SeasonalBiomes;
import obujekuto.primordial.season.Seasons;

/**
 * Villager quests. Every profession with tasks in the quest pool sells a Quest Book (a written book that looks
 * like a knowledge book). The villager's level decides how hard its quests are, capped by what the buyer's XP level reaches.
 * The book rolls a task when its buyer first carries it, scaled by their XP level and a rarity;
 * its page holds the villager's request, the objectives and the reward, its lore tracks progress, and it glows once done. A villager of the same profession takes a done book for XP and
 * a few emeralds, and gains experience toward its own next level. A book that leaves its owner's inventory, or whose owner dies, is gone.
 */
public final class Quests {
	/** Profession of the special tasks any villager may give. */
	private static final String SPECIAL = "any";
	/** Chance a Hard book holds a special task instead of its profession's. */
	private static final double SPECIAL_CHANCE = 0.05;
	/** Task types whose text names its target in the plural. */
	private static final Set<QuestTask.Type> PLURAL = EnumSet.of(QuestTask.Type.KILL, QuestTask.Type.KILL_BOW,
			QuestTask.Type.KILL_MELEE, QuestTask.Type.BREED, QuestTask.Type.BUCKET, QuestTask.Type.SMELT, QuestTask.Type.ENCHANT, QuestTask.Type.FISH, QuestTask.Type.PLACE);
	/** Structures whose id doesn't read as their name. */
	private static final Map<String, String> STRUCTURE_NAMES = Map.ofEntries(
			Map.entry("village_plains", "plains village"), Map.entry("village_desert", "desert village"),
			Map.entry("village_savanna", "savanna village"), Map.entry("village_snowy", "snowy village"),
			Map.entry("village_taiga", "taiga village"), Map.entry("desert_pyramid", "desert temple"),
			Map.entry("jungle_pyramid", "jungle temple"), Map.entry("swamp_hut", "witch hut"),
			Map.entry("monument", "ocean monument"), Map.entry("mansion", "woodland mansion"),
			Map.entry("fortress", "nether fortress"), Map.entry("ocean_ruin_cold", "ocean ruin"),
			Map.entry("mineshaft_mesa", "mineshaft"), Map.entry("end_city", "End city"));
	/** Where each player was a second ago, for distance quests. */
	private static final Map<ServerPlayer, Vec3> LAST_POSITION = new WeakHashMap<>();

	private Quests() {
	}

	public static void register() {
		UseItemCallback.EVENT.register((player, level, hand) -> {
			ItemStack stack = player.getItemInHand(hand);
			if (stack.is(Items.MAP) && player instanceof ServerPlayer serverPlayer) {
				String biome = SeasonalBiomes.base(level.getBiome(player.blockPosition())).getRegisteredName();
				progress(serverPlayer, QuestTask.Type.MAP, task -> task.has(biome), 1);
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
				// the client has already handed the book over
				player.containerMenu.sendAllDataToRemote();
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
			if (block instanceof DecoratedPotBlock || block instanceof ShelfBlock || block instanceof ChiseledBookShelfBlock || block instanceof LecternBlock) {
				player.containerMenu.sendAllDataToRemote();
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
				boolean arrow = source.getDirectEntity() instanceof AbstractArrow;
				boolean melee = source.getDirectEntity() == player;
				double distance = player.distanceTo(entity);
				progress(player, null, task -> task.has(entity) && killedWith(task.with(), entity) && switch (task.type()) {
					case KILL -> true;
					case KILL_BOW -> arrow;
					case KILL_MELEE -> melee;
					case KILL_BOW_DISTANCE -> arrow && distance >= Integer.parseInt(task.with());
					default -> false;
				}, 1);
			}
		});
		ServerTickEvents.END_SERVER_TICK.register(server -> {
			for (ServerPlayer player : server.getPlayerList().getPlayers()) {
				if ((server.getTickCount() + player.getUUID().hashCode()) % 20 == 0) {
					everySecond(player);
				}
			}
		});
		PlayerBlockBreakEvents.AFTER.register((level, player, pos, state, blockEntity) -> {
			if (player instanceof ServerPlayer serverPlayer && grown(state) && EnchantmentHelper.getItemEnchantmentLevel(
					level.registryAccess().lookupOrThrow(Registries.ENCHANTMENT).getOrThrow(Enchantments.SILK_TOUCH), player.getMainHandItem()) == 0) {
				boolean winter = Seasons.current(level) == Season.WINTER;
				progress(serverPlayer, QuestTask.Type.BREAK, task -> task.has(state) && (!task.with().equals("winter") || winter), 1);
			}
		});
	}

	/** Whether a kill meets a kill task's condition; conditions that aren't about the mob (a bow distance) pass. */
	private static boolean killedWith(String with, Entity entity) {
		MobData data = entity.getAttached(PrimordialData.MOB);
		return switch (with) {
			case "captain" -> entity instanceof Raider raider && (raider.isCaptain() || raider.isPatrolLeader());
			case "untamed" -> !(entity instanceof TamableAnimal animal && animal.isTame());
			case "killer" -> KillerBunny.is(entity);
			case "rare", "epic", "legendary" -> data != null && data.rarity().compareTo(Rarity.valueOf(with.toUpperCase(Locale.ROOT))) >= 0;
			default -> true;
		};
	}

	/**
	 * Once a second: structures entered for visit quests, Y levels reached, and the blocks swum, ridden or travelled
	 * since the last second (a jump past 50 blocks is a teleport and doesn't count).
	 */
	private static void everySecond(ServerPlayer player) {
		Vec3 last = LAST_POSITION.put(player, player.position());
		if (player.isSpectator() || books(player).isEmpty()) {
			return;
		}
		ServerLevel level = player.level();
		BlockPos pos = player.blockPosition();
		for (ItemStack book : books(player)) {
			QuestData data = QuestData.get(book).orElseThrow();
			QuestTask task = task(data);
			if (task == null || data.done() || task.type() != QuestTask.Type.VISIT) {
				continue;
			}
			StructureStart start = level.structureManager().getStructureWithPieceAt(pos, structure -> task.has(structure.getRegisteredName()));
			if (start != null && !data.seen().contains(start.getChunkPos().pack())) {
				List<Long> seen = new ArrayList<>(data.seen());
				seen.add(start.getChunkPos().pack());
				QuestData.set(book, data.withSeen(seen));
				advance(player, book, goal -> true, 1);
			}
		}
		progress(player, QuestTask.Type.REACH_Y, task -> task.targets().stream().mapToInt(Integer::parseInt)
				.anyMatch(y -> y < level.getSeaLevel() ? pos.getY() <= y : pos.getY() >= y), 1);
		double moved = last == null || last.distanceTo(player.position()) > 50 ? 0 : last.distanceTo(player.position());
		if (moved < 1) {
			return;
		}
		int blocks = (int) Math.round(moved);
		Entity vehicle = player.getVehicle();
		if (vehicle != null) {
			progress(player, QuestTask.Type.RIDE_DISTANCE, task -> task.has(vehicle), blocks);
			return;
		}
		if (player.isFallFlying() || player.getAbilities().flying) {
			return;
		}
		if (player.isInWater()) {
			progress(player, QuestTask.Type.SWIM_DISTANCE, task -> task.with().isEmpty() || BuiltInRegistries.MOB_EFFECT
					.get(Identifier.parse(task.with())).map(player::hasEffect).orElse(false), blocks);
		}
		progress(player, QuestTask.Type.TRAVEL_DISTANCE, task -> true, blocks);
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

	/** A fresh Quest Book of a profession and difficulty, before it rolls its task. */
	public static ItemStack blank(String profession, Difficulty difficulty) {
		ItemStack stack = new ItemStack(Items.WRITTEN_BOOK);
		QuestData.set(stack, new QuestData(profession, difficulty, Optional.empty(), Rarity.COMMON, List.of(), List.of(), 0, 0, List.of(), List.of()));
		stack.set(DataComponents.ITEM_MODEL, Identifier.withDefaultNamespace("knowledge_book"));
		stack.set(DataComponents.MAX_STACK_SIZE, 1);
		stack.set(DataComponents.ENCHANTMENT_GLINT_OVERRIDE, false);
		stack.set(DataComponents.TOOLTIP_DISPLAY, TooltipDisplay.DEFAULT.withHidden(DataComponents.WRITTEN_BOOK_CONTENT, true));
		draw(stack);
		return stack;
	}

	/**
	 * Puts Quest Books among a villager's trades when a player opens them: the hardest its level sells and the player's
	 * XP level reaches, and the next easier. A villager sells the same number of each per restock to everyone.
	 */
	public static void offer(Villager villager, Player player) {
		String profession = profession(villager);
		QuestConfig config = PrimordialConfig.get().quests();
		Map<Difficulty, Integer> uses = new EnumMap<>(Difficulty.class);
		villager.getOffers().removeIf(offer -> {
			Optional<QuestData> quest = QuestData.get(offer.getResult());
			quest.ifPresent(data -> uses.put(data.difficulty(), offer.getUses()));
			return quest.isPresent();
		});
		Difficulty hardest = Difficulty.ofVillager(villager.getVillagerData().level());
		Stream.of(Difficulty.HARD, Difficulty.MEDIUM, Difficulty.EASY)
				.filter(difficulty -> difficulty.compareTo(hardest) <= 0 && !tasksFor(profession, difficulty, player.experienceLevel).isEmpty())
				.limit(2)
				.forEach(difficulty -> villager.getOffers().add(new MerchantOffer(new ItemCost(Items.EMERALD, config.price(difficulty)), Optional.empty(),
						blank(profession, difficulty), uses.getOrDefault(difficulty, 0), config.booksPerRestock(), 0, 0.05f, 0)));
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

	/** Turns down a purchase past the limit: closes the trades and says why. */
	public static void refuse(ServerPlayer player) {
		player.closeContainer();
		// the client may have already moved the book it thought it bought
		player.inventoryMenu.sendAllDataToRemote();
		player.sendSystemMessage(Component.literal("Hrrrm! You already carry " + PrimordialConfig.get().quests().maxBooks()
				+ " Quest Books. Finish one and bring it back to its villager, or drop one to abandon it."));
		player.level().playSound(null, player.getX(), player.getY(), player.getZ(), SoundEvents.VILLAGER_NO, SoundSource.NEUTRAL, 1, 1);
	}

	/**
	 * Gives a fresh book its task, from the profession's tasks of its difficulty that the player's XP level reaches, its rarity and its
	 * picked targets. One Hard book in 20 is a special task instead (profession "any"): always Epic, its count as listed.
	 */
	public static void roll(ItemStack stack, ServerPlayer player) {
		QuestData blank = QuestData.get(stack).orElseThrow();
		QuestConfig config = PrimordialConfig.get().quests();
		int level = player.experienceLevel;
		ThreadLocalRandom random = ThreadLocalRandom.current();
		List<String> specials = tasksFor(SPECIAL, blank.difficulty(), level);
		boolean special = !specials.isEmpty() && random.nextDouble() < SPECIAL_CHANCE;
		List<String> tasks = special ? specials : tasksFor(blank.profession(), blank.difficulty(), level);
		if (tasks.isEmpty()) {
			return;
		}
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
		if (special) {
			rarity = Rarity.EPIC;
		}
		double scale = Math.min(config.countMaxScale(), 1 + level * config.countPerLevel());
		double countScale = special ? 1 : (task.scales() ? scale : 1) * config.count(rarity);
		int xp = (int) Math.round(config.xpBase() * scale * config.reward(rarity) * task.reward());
		int emeralds = Math.max(1, (int) Math.round(config.price(blank.difficulty()) * config.emeraldsBack() * config.count(rarity)));
		List<Integer> indexes = new ArrayList<>(IntStream.range(0, task.choices().size()).boxed().toList());
		Collections.shuffle(indexes, random);
		List<Integer> picked = task.mixed() && task.picks() == 0 ? IntStream.range(0, task.choices().size()).boxed().toList()
				: List.copyOf(indexes.subList(0, task.picks()));
		List<Integer> counts = (task.mixed() ? picked.stream().map(task.counts()::get).toList() : task.counts()).stream()
				.map(count -> (int) Math.ceil(count * countScale)).toList();
		// a visit quest doesn't count the structure the book was bought in, such as its own village
		List<Long> seen = new ArrayList<>();
		if (task.type() == QuestTask.Type.VISIT) {
			QuestTask narrowed = task.narrow(picked);
			StructureStart here = player.level().structureManager().getStructureWithPieceAt(player.blockPosition(),
					structure -> narrowed.has(structure.getRegisteredName()));
			if (here != null) {
				seen.add(here.getChunkPos().pack());
			}
		}
		QuestData.set(stack, new QuestData(blank.profession(), blank.difficulty(), Optional.of(id), rarity, counts, List.of(), xp, emeralds, picked, List.copyOf(seen)));
		draw(stack);
	}

	/** Task ids of a profession and difficulty that an XP level reaches, sorted. */
	private static List<String> tasksFor(String profession, Difficulty difficulty, int level) {
		return PrimordialConfig.get().questPool().entrySet().stream()
				.filter(entry -> entry.getValue().profession().equals(profession) && entry.getValue().minLevel() <= level
						&& Difficulty.of(entry.getValue()) == difficulty)
				.map(Map.Entry::getKey).sorted().toList();
	}

	/** The book's task with only its picked targets, or null before it rolls or when the task was removed from the pool. */
	private static QuestTask task(QuestData data) {
		return data.task().map(PrimordialConfig.get().questPool()::get).map(task -> task.narrow(data.picked())).orElse(null);
	}

	/** The book's objectives, each a task with its own targets and count: one, or one per picked choice of a mixed task. */
	private static List<QuestTask> goals(QuestData data, QuestTask task) {
		// limited to the counts the book was made with, in case the task changed since
		return (task.mixed() ? IntStream.range(0, task.choices().size()).mapToObj(i -> task.narrow(List.of(i))) : Stream.of(task))
				.limit(data.counts().size()).toList();
	}

	/**
	 * Counts {@code amount} toward every unfinished book the player holds whose task matches; a book that reaches its
	 * count turns done. {@code type} null means {@code matches} checks the type itself.
	 */
	public static void progress(ServerPlayer player, QuestTask.Type type, Predicate<QuestTask> matches, int amount) {
		for (ItemStack book : books(player)) {
			QuestData data = QuestData.get(book).orElseThrow();
			QuestTask task = task(data);
			if (task != null && !data.done() && (type == null || task.type() == type)) {
				advance(player, book, matches, amount);
			}
		}
	}

	/** Counts {@code amount} toward one book's first unfinished objective that matches; with all of them met it turns done. */
	private static void advance(ServerPlayer player, ItemStack book, Predicate<QuestTask> matches, int amount) {
		QuestData data = QuestData.get(book).orElseThrow();
		List<QuestTask> goals = goals(data, task(data));
		int goal = IntStream.range(0, goals.size()).filter(i -> !data.done(i) && matches.test(goals.get(i))).findFirst().orElse(-1);
		if (goal < 0) {
			return;
		}
		QuestData updated = data.withProgress(goal, Math.min(data.counts().get(goal), data.progress(goal) + amount));
		QuestData.set(book, updated);
		draw(book);
		if (updated.done()) {
			player.level().playSound(null, player.getX(), player.getY(), player.getZ(), SoundEvents.BELL_BLOCK, SoundSource.PLAYERS, 1, 1.2f);
		}
	}

	private static void turnIn(ServerPlayer player, Villager villager, ItemStack book, QuestData quest) {
		player.sendSystemMessage(Component.empty().append(book.getHoverName()).append(" complete: ")
				.append(Component.literal(reward(quest)).withStyle(ChatFormatting.GREEN)));
		book.setCount(0);
		player.giveExperiencePoints(quest.xp());
		for (int left = quest.emeralds(); left > 0; left -= Items.EMERALD.getDefaultMaxStackSize()) {
			ItemStack emeralds = new ItemStack(Items.EMERALD, Math.min(left, Items.EMERALD.getDefaultMaxStackSize()));
			if (!player.getInventory().add(emeralds)) {
				player.spawnAtLocation(player.level(), emeralds);
			}
		}
		villager.playSound(SoundEvents.VILLAGER_CELEBRATE, 1, 1);
		teach(player, villager, PrimordialConfig.get().quests().villagerXp(quest.difficulty()));
		player.level().playSound(null, player.getX(), player.getY(), player.getZ(), SoundEvents.UI_TOAST_CHALLENGE_COMPLETE.value(), SoundSource.PLAYERS, 0.7f, 1);
	}

	/** Gives a villager experience toward its next level, and says so when it gets there. */
	private static void teach(ServerPlayer player, Villager villager, int xp) {
		villager.setVillagerXp(villager.getVillagerXp() + xp);
		int before = villager.getVillagerData().level();
		while (VillagerData.canLevelUp(villager.getVillagerData().level())
				&& villager.getVillagerXp() >= VillagerData.getMaxXpPerLevel(villager.getVillagerData().level())) {
			((VillagerInvoker) villager).primordial$levelUp(player.level());
		}
		int level = villager.getVillagerData().level();
		if (level > before) {
			// the happy sparkles of a trade
			player.level().broadcastEntityEvent(villager, (byte) 14);
			player.sendSystemMessage(Component.empty().append(villager.getDisplayName()).append(" is now ")
					.append(Component.translatable("merchant.level." + level)));
		}
	}

	private static String reward(QuestData data) {
		return data.xp() + " XP, " + data.emeralds() + (data.emeralds() == 1 ? " Emerald" : " Emeralds");
	}

	/** Name with the difficulty in the rarity's color, the objectives and their progress, the reward, the page, and a glint once done. */
	public static void draw(ItemStack stack) {
		QuestData data = QuestData.get(stack).orElseThrow();
		String profession = Character.toUpperCase(data.profession().charAt(0)) + data.profession().substring(1);
		Component name = Component.literal(data.difficulty().title() + " " + profession + " Quest");
		QuestTask task = task(data);
		if (task == null) {
			stack.set(DataComponents.ITEM_NAME, name);
			return;
		}
		boolean plural = PLURAL.contains(task.type());
		List<QuestTask> goals = goals(data, task);
		List<Component> lore = new ArrayList<>();
		MutableComponent page = Component.literal(task.story().isEmpty() ? "" : QuestText.fill(task.story(), name(task), plural) + "\n\n");
		for (int i = 0; i < goals.size(); i++) {
			boolean done = data.done(i);
			String line = QuestText.fill(task.text(), name(goals.get(i)), plural) + " " + data.progress(i) + "/" + data.counts().get(i);
			lore.add(Component.literal(line).withStyle(style -> style.withColor(done ? ChatFormatting.GREEN : ChatFormatting.GRAY).withItalic(false)));
			page.append(Component.literal(line + "\n").withStyle(done ? ChatFormatting.DARK_GREEN : ChatFormatting.BLACK));
		}
		lore.add(Component.literal(reward(data)).withStyle(style -> style.withColor(ChatFormatting.DARK_GREEN).withItalic(false)));
		page.append(Component.literal(reward(data)).withStyle(ChatFormatting.DARK_GREEN));
		stack.set(DataComponents.ITEM_NAME, data.rarity() == Rarity.COMMON ? name : name.copy().withStyle(data.rarity().color()));
		stack.set(DataComponents.LORE, new ItemLore(List.copyOf(lore)));
		// no title, or it would replace the colored item name
		stack.set(DataComponents.WRITTEN_BOOK_CONTENT, new WrittenBookContent(Filterable.passThrough(""), "", 0, List.of(Filterable.passThrough(page)), true));
		stack.set(DataComponents.ENCHANTMENT_GLINT_OVERRIDE, data.done());
	}

	/** English name of the task's first target, from the game's own names where it has one. */
	private static String name(QuestTask task) {
		String id = task.choices().getFirst().getFirst();
		if (id.equals("*")) {
			return "anything";
		}
		if (id.startsWith("#") || !id.contains(":")) {
			return words(id.substring(id.lastIndexOf(':') + 1).replace("#", ""));
		}
		Identifier key = Identifier.parse(id);
		String path = key.getPath();
		Component name = switch (task.type()) {
			case KILL, KILL_BOW, KILL_MELEE, KILL_BOW_DISTANCE, BREED, TAME, FEED, RIDE_DISTANCE, DESTROY, SUMMON, CURE -> BuiltInRegistries.ENTITY_TYPE
					.getOptional(key).map(EntityType::getDescription).orElse(null);
			case BUCKET -> BuiltInRegistries.ENTITY_TYPE.getOptional(Identifier.fromNamespaceAndPath(key.getNamespace(), path.replace("_bucket", "")))
					.map(EntityType::getDescription).orElse(null);
			case BREAK, PLACE, BRUSH, ACTIVATE, OPEN, HIT_TARGET -> BuiltInRegistries.BLOCK.getOptional(key).map(Block::getName).orElse(null);
			case MAP -> Component.translatable("biome." + key.getNamespace() + "." + path);
			case VISIT -> Component.literal(STRUCTURE_NAMES.getOrDefault(path, words(path)));
			case BREW, SPLASH -> Component.literal(words(path));
			default -> BuiltInRegistries.ITEM.getOptional(key).map(item -> new ItemStack(item).getHoverName()).orElse(null);
		};
		String text = name == null ? "" : name.getString();
		return text.isEmpty() || text.contains(".") ? words(path) : text;
	}

	private static String words(String path) {
		return path.replace('_', ' ');
	}

	/** Called for every stack ticking in a player's inventory: a fresh book rolls its task. */
	public static void tick(ItemStack stack, Entity holder) {
		if (holder instanceof ServerPlayer player) {
			QuestData.get(stack).filter(data -> data.task().isEmpty()).ifPresent(data -> roll(stack, player));
		}
	}
}
