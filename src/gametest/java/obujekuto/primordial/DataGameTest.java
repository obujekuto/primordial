package obujekuto.primordial;

import java.util.List;
import java.util.Optional;
import net.fabricmc.fabric.api.attachment.v1.AttachmentTarget;
import net.fabricmc.fabric.api.gametest.v1.GameTest;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.NbtOps;
import net.minecraft.network.chat.Component;
import net.minecraft.util.ProblemReporter;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.entity.monster.zombie.Zombie;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.chunk.LevelChunk;
import net.minecraft.world.level.chunk.storage.SerializableChunkData;
import net.minecraft.world.level.storage.TagValueInput;
import net.minecraft.world.level.storage.TagValueOutput;
import obujekuto.primordial.core.data.ChunkData;
import obujekuto.primordial.core.data.ItemData;
import obujekuto.primordial.core.data.MobData;
import obujekuto.primordial.core.data.PrimordialData;
import obujekuto.primordial.rarity.ModifierRoll;
import obujekuto.primordial.rarity.Rarity;

/** Stored data must survive the same saving and loading the server does. */
public class DataGameTest {
	@GameTest
	public void mobDataSurvivesSaveAndLoad(GameTestHelper helper) {
		var level = helper.getLevel();
		MobData data = new MobData(40, Rarity.RARE, List.of(new ModifierRoll("hasted", 0.2), new ModifierRoll("vampiric", 0.1)));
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
	public void chunkDataIsSavedWithTheChunk(GameTestHelper helper) {
		var level = helper.getLevel();
		LevelChunk chunk = level.getChunkAt(helper.absolutePos(BlockPos.ZERO));
		ChunkData data = new ChunkData(Optional.of(42L), Optional.of(3));
		chunk.setAttached(PrimordialData.CHUNK, data);
		helper.assertTrue(chunk.isUnsaved(), Component.literal("chunk marked for saving"));

		CompoundTag saved = SerializableChunkData.copyOf(level, chunk).write();
		Optional<ChunkData> read = saved.getCompoundOrEmpty(AttachmentTarget.NBT_ATTACHMENT_KEY)
				.read(PrimordialData.CHUNK.identifier().toString(), ChunkData.CODEC);

		helper.assertValueEqual(read, Optional.of(data), Component.literal("chunk data in saved chunk"));
		helper.succeed();
	}

	@GameTest
	public void itemDataSurvivesSaveAndLoad(GameTestHelper helper) {
		var ops = helper.getLevel().registryAccess().createSerializationContext(NbtOps.INSTANCE);
		ItemStack stack = new ItemStack(Items.IRON_BOOTS);
		ItemData data = new ItemData(Rarity.EPIC, 62, List.of(new ModifierRoll("swift", 0.15)), true, Optional.empty());
		ItemData.set(stack, data);

		ItemStack loaded = ItemStack.CODEC.parse(ops, ItemStack.CODEC.encodeStart(ops, stack).getOrThrow()).getOrThrow();

		helper.assertValueEqual(ItemData.get(loaded), Optional.of(data), Component.literal("item data"));
		ItemData.remove(loaded);
		helper.assertValueEqual(ItemData.get(loaded), Optional.empty(), Component.literal("item data after remove"));
		helper.succeed();
	}
}
