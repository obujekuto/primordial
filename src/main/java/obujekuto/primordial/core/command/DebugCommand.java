package obujekuto.primordial.core.command;

import com.mojang.brigadier.builder.LiteralArgumentBuilder;
import com.mojang.brigadier.context.CommandContext;
import com.mojang.brigadier.exceptions.CommandSyntaxException;
import com.mojang.serialization.Codec;
import net.minecraft.commands.arguments.IntegerArgument;
import java.util.concurrent.ThreadLocalRandom;
import java.util.function.Consumer;
import net.minecraft.commands.CommandPermissionLevels;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.commands.arguments.CompoundTagArgument;
import net.minecraft.commands.arguments.EntityArgument;
import net.minecraft.commands.arguments.coordinates.BlockPosArgument;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.NbtOps;
import net.minecraft.nbt.NbtUtils;
import net.minecraft.nbt.Tag;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.Mob;
import net.minecraft.core.component.DataComponents;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.enchantment.ItemEnchantments;
import net.minecraft.world.level.chunk.LevelChunk;
import obujekuto.primordial.core.config.PrimordialConfig;
import obujekuto.primordial.core.data.ChunkData;
import obujekuto.primordial.core.data.ItemData;
import obujekuto.primordial.core.data.MobData;
import obujekuto.primordial.level.MobLevels;
import obujekuto.primordial.loot.Shard;
import obujekuto.primordial.season.Seasons;
import obujekuto.primordial.temperature.BodyTemperature;
import obujekuto.primordial.loot.ShardItems;
import obujekuto.primordial.mob.MobModifiers;
import obujekuto.primordial.core.data.PlayerData;
import obujekuto.primordial.core.data.PrimordialData;
import obujekuto.primordial.item.ItemModifiers;
import obujekuto.primordial.rarity.Rarity;

/**
 * /primordial debug shows and edits stored data as NBT:
 * {@code player [<player>]}, {@code mob <entity>}, {@code chunk [<pos>]}, {@code item} (main hand),
 * each followed by an optional {@code set <nbt>} that merges into the current values.
 * {@code item roll <rarity> [<level>]} rolls fresh modifiers onto the held item; {@code mob <entity> roll <rarity>}
 * onto a leveled mob. {@code shard|fragment <shard> [<count>]} gives shards or fragments.
 */
public final class DebugCommand {
	private DebugCommand() {
	}

	public static LiteralArgumentBuilder<CommandSourceStack> build() {
		return Commands.literal("debug")
				.requires(Commands.hasPermission(CommandPermissionLevels.LEVEL_GAMEMASTERS))
				.then(Commands.literal("player")
						.executes(c -> player(c, c.getSource().getPlayerOrException(), null))
						.then(Commands.argument("player", EntityArgument.player())
								.executes(c -> player(c, EntityArgument.getPlayer(c, "player"), null))
								.then(set(c -> player(c, EntityArgument.getPlayer(c, "player"), patch(c))))))
				.then(Commands.literal("mob")
						.then(Commands.argument("mob", EntityArgument.entity())
								.executes(c -> mob(c, EntityArgument.getEntity(c, "mob"), null))
								.then(set(c -> mob(c, EntityArgument.getEntity(c, "mob"), patch(c))))
								.then(mobRoll())))
				.then(Commands.literal("chunk")
						.executes(c -> chunk(c, BlockPos.containing(c.getSource().getPosition()), null))
						.then(Commands.argument("pos", BlockPosArgument.blockPos())
								.executes(c -> chunk(c, BlockPosArgument.getLoadedBlockPos(c, "pos"), null))
								.then(set(c -> chunk(c, BlockPosArgument.getLoadedBlockPos(c, "pos"), patch(c))))))
				.then(Commands.literal("item")
						.executes(c -> item(c, null))
						.then(set(c -> item(c, patch(c))))
						.then(roll()))
				.then(give("shard", false))
				.then(give("fragment", true))
				.then(Commands.literal("biome").then(Commands.argument("pos", BlockPosArgument.blockPos()).executes(c -> {
					BlockPos pos = BlockPosArgument.getLoadedBlockPos(c, "pos");
					var level = c.getSource().getLevel();
					String season = level.getChunkAt(pos).getAttached(PrimordialData.CHUNK_SEASON);
					c.getSource().sendSuccess(() -> Component.literal(level.getBiome(pos).getRegisteredName() + ", chunk " + season + ", world " + Seasons.current(level)), false);
					return 1;
				})))
				.then(Commands.literal("season").then(Commands.literal("skip").then(Commands.argument("days", IntegerArgument.integer(1))
						.executes(c -> {
							Seasons.skipDays(c.getSource().getServer(), IntegerArgument.getInteger(c, "days"));
							return 1;
						}))))
				.then(Commands.literal("temperature").executes(c -> {
					ServerPlayer player = c.getSource().getPlayerOrException();
					double insulation = BodyTemperature.effectiveInsulation(player);
					var data = player.getAttachedOrCreate(PrimordialData.PLAYER);
					c.getSource().sendSuccess(() -> Component.literal(String.format(
							"Body %.1f (%s), environment %.1f, insulation %d%%, wetness %.1f (%+.1f/s)", data.temperature(),
							BodyTemperature.state(player).label(), BodyTemperature.environment(player, insulation), Math.round(insulation * 100),
							data.wetness(), BodyTemperature.wetnessChange(player))), false);
					return 1;
				}));
	}

	/** {@code shard|fragment <tides|resonance|echoes> [<count>]} gives shards or fragments. */
	private static LiteralArgumentBuilder<CommandSourceStack> give(String name, boolean fragment) {
		LiteralArgumentBuilder<CommandSourceStack> give = Commands.literal(name);
		for (Shard shard : Shard.values()) {
			give.then(Commands.literal(shard.id())
					.executes(c -> give(c, shard, fragment, 1))
					.then(Commands.argument("count", IntegerArgument.integer(1))
							.executes(c -> give(c, shard, fragment, IntegerArgument.getInteger(c, "count")))));
		}
		return give;
	}

	private static int give(CommandContext<CommandSourceStack> c, Shard shard, boolean fragment, int count) throws CommandSyntaxException {
		c.getSource().getPlayerOrException().getInventory().add(fragment ? ShardItems.fragment(shard, count) : ShardItems.shard(shard, count));
		return 1;
	}

	private interface Run {
		int run(CommandContext<CommandSourceStack> context) throws CommandSyntaxException;
	}

	private static LiteralArgumentBuilder<CommandSourceStack> set(Run run) {
		return Commands.literal("set").then(Commands.argument("nbt", CompoundTagArgument.compoundTag()).executes(run::run));
	}

	private static CompoundTag patch(CommandContext<CommandSourceStack> context) {
		return CompoundTagArgument.getCompoundTag(context, "nbt");
	}

	private static int player(CommandContext<CommandSourceStack> c, ServerPlayer player, CompoundTag patch) {
		PlayerData data = player.getAttachedOrCreate(PrimordialData.PLAYER);
		return showOrSet(c, player.getScoreboardName(), PlayerData.CODEC, data, patch, value -> player.setAttached(PrimordialData.PLAYER, value));
	}

	private static int mob(CommandContext<CommandSourceStack> c, Entity entity, CompoundTag patch) {
		if (!(entity instanceof Mob mob)) {
			c.getSource().sendFailure(Component.literal(entity.getScoreboardName() + " isn't a mob"));
			return 0;
		}
		MobData data = mob.getAttached(PrimordialData.MOB);
		String label = mob.getType().getDescription().getString();
		if (data == null && patch == null) {
			c.getSource().sendSuccess(() -> Component.literal(label + ": no data"), false);
			return 1;
		}
		if (data == null) {
			data = MobData.CODEC.parse(NbtOps.INSTANCE, new CompoundTag()).getOrThrow();
		}
		return showOrSet(c, label, MobData.CODEC, data, patch, value -> MobLevels.assign(mob, value));
	}

	private static LiteralArgumentBuilder<CommandSourceStack> mobRoll() {
		LiteralArgumentBuilder<CommandSourceStack> roll = Commands.literal("roll");
		for (Rarity rarity : Rarity.values()) {
			roll.then(Commands.literal(rarity.getSerializedName()).executes(c -> {
				if (!(EntityArgument.getEntity(c, "mob") instanceof Mob mob) || !mob.hasAttached(PrimordialData.MOB)) {
					c.getSource().sendFailure(Component.literal("Pick a leveled mob"));
					return 0;
				}
				MobLevels.assign(mob, MobModifiers.roll(mob, mob.getAttached(PrimordialData.MOB).level(), rarity));
				return mob(c, mob, null);
			}));
		}
		return roll;
	}

	private static int chunk(CommandContext<CommandSourceStack> c, BlockPos pos, CompoundTag patch) {
		LevelChunk chunk = c.getSource().getLevel().getChunkAt(pos);
		ChunkData data = chunk.getAttachedOrCreate(PrimordialData.CHUNK);
		return showOrSet(c, "Chunk " + chunk.getPos(), ChunkData.CODEC, data, patch, value -> chunk.setAttached(PrimordialData.CHUNK, value));
	}

	private static int item(CommandContext<CommandSourceStack> c, CompoundTag patch) throws CommandSyntaxException {
		ItemStack stack = c.getSource().getPlayerOrException().getMainHandItem();
		if (stack.isEmpty()) {
			c.getSource().sendFailure(Component.literal("Hold an item"));
			return 0;
		}
		ItemData data = ItemData.get(stack).orElse(ItemData.DEFAULT);
		return showOrSet(c, stack.getHoverName().getString(), ItemData.CODEC, data, patch, value -> ItemData.set(stack, value));
	}

	private static LiteralArgumentBuilder<CommandSourceStack> roll() {
		LiteralArgumentBuilder<CommandSourceStack> roll = Commands.literal("roll");
		for (Rarity rarity : Rarity.values()) {
			roll.then(Commands.literal(rarity.getSerializedName())
					.executes(c -> roll(c, rarity, PrimordialConfig.get().player().maxLevel()))
					.then(Commands.argument("level", IntegerArgument.integer(0))
							.executes(c -> roll(c, rarity, IntegerArgument.getInteger(c, "level")))));
		}
		return roll;
	}

	private static int roll(CommandContext<CommandSourceStack> c, Rarity rarity, int level) throws CommandSyntaxException {
		ItemStack stack = c.getSource().getPlayerOrException().getMainHandItem();
		String type = ItemModifiers.type(stack);
		if (type == null) {
			c.getSource().sendFailure(Component.literal("Hold an item that modifiers can roll on"));
			return 0;
		}
		stack.set(DataComponents.ENCHANTMENTS, ItemEnchantments.EMPTY);
		ItemModifiers.enchant(stack, level, rarity, c.getSource().getServer().registryAccess(), ThreadLocalRandom.current());
		return item(c, null);
	}

	/** Shows the value, or merges {@code patch} into it, stores the result and shows that. */
	private static <T> int showOrSet(CommandContext<CommandSourceStack> c, String label, Codec<T> codec, T value, CompoundTag patch, Consumer<T> store) {
		CompoundTag tag = (CompoundTag) codec.encodeStart(NbtOps.INSTANCE, value).getOrThrow();
		if (patch != null) {
			var result = codec.parse(NbtOps.INSTANCE, tag.copy().merge(patch));
			if (result.isError()) {
				c.getSource().sendFailure(Component.literal("Invalid data: " + result.error().orElseThrow().message()));
				return 0;
			}
			store.accept(result.getOrThrow());
			tag = (CompoundTag) codec.encodeStart(NbtOps.INSTANCE, result.getOrThrow()).getOrThrow();
		}
		Tag shown = tag;
		c.getSource().sendSuccess(() -> Component.literal(label + ": ").append(NbtUtils.toPrettyComponent(shown)), false);
		return 1;
	}
}
