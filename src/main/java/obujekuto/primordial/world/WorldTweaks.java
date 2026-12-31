package obujekuto.primordial.world;

import java.util.List;
import java.util.Map;
import net.fabricmc.fabric.api.biome.v1.BiomeModifications;
import net.fabricmc.fabric.api.biome.v1.BiomeSelectors;
import net.fabricmc.fabric.api.biome.v1.ModificationPhase;
import net.fabricmc.fabric.api.entity.event.v1.ServerLivingEntityEvents;
import net.fabricmc.fabric.api.event.player.UseBlockCallback;
import net.fabricmc.fabric.api.item.v1.DefaultItemComponentEvents;
import net.minecraft.core.BlockPos;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.valueproviders.UniformInt;
import net.minecraft.tags.ItemTags;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.entity.MobCategory;
import net.minecraft.world.entity.boss.enderdragon.EnderDragon;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.component.Compostable;
import net.minecraft.world.level.biome.MobSpawnSettings;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.CocoaBlock;
import net.minecraft.world.level.block.CropBlock;
import net.minecraft.world.level.block.NetherWartBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.Heightmap;
import obujekuto.primordial.Primordial;
import obujekuto.primordial.core.config.PrimordialConfig;
import obujekuto.primordial.item.ItemEffects;
import obujekuto.primordial.item.ToolEffects;

/**
 * World tweaks from world.json: right-click harvest with a hoe, the dragon's elytra, more compostables and natural phantoms.
 * Double doors, leaf decay, leaf litter, berry bushes, endermen and insomnia are mixins.
 */
public final class WorldTweaks {
	/** Composting chance per item, as vanilla's compostable tiers. */
	private static final Map<String, List<Item>> COMPOSTABLE = Map.of(
			"compostable/low", List.of(Items.ROTTEN_FLESH, Items.BEEF, Items.PORKCHOP, Items.CHICKEN, Items.MUTTON, Items.RABBIT, Items.COD,
					Items.SALMON, Items.TROPICAL_FISH, Items.PUFFERFISH, Items.EGG, Items.BLUE_EGG, Items.BROWN_EGG),
			"compostable/low_medium", List.of(Items.COOKED_BEEF, Items.COOKED_PORKCHOP, Items.COOKED_CHICKEN, Items.COOKED_MUTTON,
					Items.COOKED_RABBIT, Items.COOKED_COD, Items.COOKED_SALMON),
			"compostable/medium", List.of(Items.POISONOUS_POTATO));

	private WorldTweaks() {
	}

	public static void register() {
		DefaultItemComponentEvents.MODIFY.register(context -> COMPOSTABLE.forEach((tier, items) -> context.modify(items, (builder, registries, item) -> builder.set(
				DataComponents.COMPOSTABLE, new Compostable(ResourceKey.create(Registries.CONTEXT_INT_PROVIDER, Identifier.withDefaultNamespace(tier)))))));

		BiomeModifications.create(Primordial.id("phantoms")).add(ModificationPhase.ADDITIONS, BiomeSelectors.foundInOverworld(), context -> {
			int weight = PrimordialConfig.get().world().phantomSpawnWeight();
			if (weight > 0) {
				context.getMobSpawnSettings().addSpawn(MobCategory.MONSTER, new MobSpawnSettings.SpawnerData(EntityTypes.PHANTOM, UniformInt.of(1, 2)), weight);
			}
		});

		UseBlockCallback.EVENT.register((player, level, hand, hit) -> {
			if (level.isClientSide() || hand != InteractionHand.MAIN_HAND || player.isShiftKeyDown() || player.isSpectator()
					|| !player.getMainHandItem().is(ItemTags.HOES) || player.getMainHandItem().isBroken()
					|| !PrimordialConfig.get().world().rightClickHarvest()) {
				return InteractionResult.PASS;
			}
			return harvest((ServerLevel) level, hit.getBlockPos(), player) ? InteractionResult.SUCCESS : InteractionResult.PASS;
		});

		ServerLivingEntityEvents.AFTER_DEATH.register((entity, source) -> {
			if (entity instanceof EnderDragon && entity.level() instanceof ServerLevel level && PrimordialConfig.get().world().dragonElytra()) {
				BlockPos top = level.getHeightmapPos(Heightmap.Types.MOTION_BLOCKING, BlockPos.ZERO);
				ItemEntity elytra = new ItemEntity(level, top.getX() + 0.5, top.getY(), top.getZ() + 0.5, new ItemStack(Items.ELYTRA), 0, 0, 0);
				elytra.setUnlimitedLifetime();
				level.addFreshEntity(elytra);
			}
		});
	}

	/** A ripe crop, nether wart or cocoa as freshly planted, or null when it isn't ripe. */
	public static BlockState replanted(BlockState state) {
		if (state.getBlock() instanceof CropBlock crop && crop.isMaxAge(state)) {
			return crop.getStateForAge(0);
		} else if (state.getBlock() instanceof NetherWartBlock && state.getValue(NetherWartBlock.AGE) == NetherWartBlock.MAX_AGE) {
			return state.setValue(NetherWartBlock.AGE, 0);
		} else if (state.getBlock() instanceof CocoaBlock && state.getValue(CocoaBlock.AGE) == CocoaBlock.MAX_AGE) {
			return state.setValue(CocoaBlock.AGE, 0);
		}
		return null;
	}

	/** Harvests a ripe crop and plants it again, one seed fewer in the drops, one stage grown by chance with a Verdant hoe. False when it isn't ripe. */
	public static boolean harvest(ServerLevel level, BlockPos pos, Player player) {
		BlockState state = level.getBlockState(pos);
		BlockState replanted = replanted(state);
		if (replanted == null) {
			return false;
		}
		List<ItemStack> drops = Block.getDrops(state, level, pos, null, player, player.getMainHandItem());
		ToolEffects.finds(drops, level, pos, state, player, player.getMainHandItem());
		Item seed = state.getBlock().asItem();
		drops.stream().filter(stack -> stack.is(seed)).findFirst().ifPresent(stack -> stack.shrink(1));
		ItemEffects.gathering(drops, level, state, player, player.getMainHandItem());
		drops.forEach(stack -> Block.popResource(level, pos, stack));
		if (level.getRandom().nextDouble() < ItemEffects.value(player.getMainHandItem(), "verdant")) {
			replanted = replanted.getBlock() instanceof CropBlock crop ? crop.getStateForAge(1)
					: replanted.hasProperty(NetherWartBlock.AGE) ? replanted.setValue(NetherWartBlock.AGE, 1)
					: replanted.setValue(CocoaBlock.AGE, 1);
		}
		level.setBlockAndUpdate(pos, replanted);
		ShearedPlants.forget(level.getChunkAt(pos), pos);
		level.playSound(null, pos, SoundEvents.CROP_BREAK, SoundSource.BLOCKS, 1, 1);
		return true;
	}
}
