package obujekuto.primordial;

import obujekuto.primordial.quest.SmeltedItems;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.Blocks;
import java.util.Map;
import java.util.List;
import java.util.Optional;
import net.fabricmc.fabric.api.gametest.v1.GameTest;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.NbtOps;
import net.minecraft.network.chat.Component;
import net.minecraft.util.ProblemReporter;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.entity.monster.zombie.Zombie;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.storage.TagValueInput;
import net.minecraft.world.level.storage.TagValueOutput;
import obujekuto.primordial.core.data.ItemData;
import obujekuto.primordial.core.data.MobData;
import obujekuto.primordial.core.data.PrimordialData;
import obujekuto.primordial.rarity.Rarity;

/** Stored data must survive the same saving and loading the server does. */
public class DataGameTest {
	@GameTest
	public void mobDataSurvivesSaveAndLoad(GameTestHelper helper) {
		var level = helper.getLevel();
		MobData data = new MobData(Rarity.RARE, List.of("hasted", "vampiric"));
		Zombie zombie = helper.spawn(EntityTypes.ZOMBIE, new BlockPos(1, 2, 1));
		zombie.setAttached(PrimordialData.MOB, data);

		TagValueOutput output = TagValueOutput.createWithContext(ProblemReporter.DISCARDING, level.registryAccess());
		zombie.saveWithoutId(output);
		Zombie loaded = EntityTypes.ZOMBIE.create(level, EntitySpawnReason.LOAD);
		loaded.load(TagValueInput.create(ProblemReporter.DISCARDING, level.registryAccess(), output.buildResult()));

		helper.assertValueEqual(loaded.getAttached(PrimordialData.MOB), data, Component.literal("mob data"));
		helper.succeed();
	}

	@GameTest
	public void itemDataSurvivesSaveAndLoad(GameTestHelper helper) {
		var ops = helper.getLevel().registryAccess().createSerializationContext(NbtOps.INSTANCE);
		ItemStack stack = new ItemStack(Items.IRON_BOOTS);
		ItemData data = new ItemData(Rarity.EPIC, true, Optional.empty());
		ItemData.set(stack, data);

		ItemStack loaded = ItemStack.CODEC.parse(ops, ItemStack.CODEC.encodeStart(ops, stack).getOrThrow()).getOrThrow();

		helper.assertValueEqual(ItemData.get(loaded), Optional.of(data), Component.literal("item data"));
		ItemData.remove(loaded);
		helper.assertValueEqual(ItemData.get(loaded), Optional.empty(), Component.literal("item data after remove"));
		helper.succeed();
	}

	@GameTest
	public void furnacesRememberWhatTheySmelted(GameTestHelper helper) {
		BlockPos pos = new BlockPos(1, 2, 1);
		helper.setBlock(pos, Blocks.FURNACE);
		var level = helper.getLevel();
		var furnace = level.getBlockEntity(helper.absolutePos(pos));
		((SmeltedItems) furnace).primordial$smelted().put("minecraft:sand", 12);
		var loaded = BlockEntity.loadStatic(furnace.getBlockPos(), furnace.getBlockState(), furnace.saveWithFullMetadata(level.registryAccess()), level.registryAccess());
		helper.assertValueEqual(((SmeltedItems) loaded).primordial$smelted(), Map.of("minecraft:sand", 12), Component.literal("smelted items after loading"));
		helper.succeed();
	}
}
