package obujekuto.primordial.core.data;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import it.unimi.dsi.fastutil.longs.Long2ObjectOpenHashMap;
import net.minecraft.world.level.block.state.BlockState;
import net.fabricmc.fabric.api.attachment.v1.AttachmentRegistry;
import net.fabricmc.fabric.api.attachment.v1.AttachmentType;
import obujekuto.primordial.Primordial;

/** Persistent attachment types. Fields are only ever added, so old saves keep loading. */
public final class PrimordialData {
	public static final AttachmentType<PlayerData> PLAYER = AttachmentRegistry.create(Primordial.id("player"),
			builder -> builder.persistent(PlayerData.CODEC).initializer(() -> PlayerData.DEFAULT).copyOnDeath());

	public static final AttachmentType<MobData> MOB = AttachmentRegistry.create(Primordial.id("mob"),
			builder -> builder.persistent(MobData.CODEC));

	/** The season a chunk's biomes were last converted to; see SeasonalBiomes. */
	public static final AttachmentType<String> CHUNK_SEASON = AttachmentRegistry.create(Primordial.id("season"),
			builder -> builder.persistent(com.mojang.serialization.Codec.STRING));
	/** Snow and ice placed by players in a chunk, as packed block positions; seasonal melting leaves them. Saved as a list. */
	public static final AttachmentType<it.unimi.dsi.fastutil.longs.LongOpenHashSet> PLACED_SNOW = AttachmentRegistry.create(Primordial.id("placed_snow"),
			builder -> builder.persistent(Codec.LONG.listOf().xmap(it.unimi.dsi.fastutil.longs.LongOpenHashSet::new, java.util.ArrayList::new)));

	/** Plants in a chunk that shears stopped from growing, as packed block positions; see ShearedPlants. Saved as a list. */
	public static final AttachmentType<it.unimi.dsi.fastutil.longs.LongOpenHashSet> SHEARED_PLANTS = AttachmentRegistry.create(Primordial.id("sheared_plants"),
			builder -> builder.persistent(Codec.LONG.listOf().xmap(it.unimi.dsi.fastutil.longs.LongOpenHashSet::new, java.util.ArrayList::new)));

	/** On the Overworld: clock time of the last downfall long enough to cover or clear the land; see SeasonalSnow. */
	public static final AttachmentType<Long> LAST_DOWNFALL = AttachmentRegistry.create(Primordial.id("last_downfall"),
			builder -> builder.persistent(Codec.LONG));
	/** The downfall or season start, as clock time, that a chunk's snow is up to date with. */
	public static final AttachmentType<Long> SNOW_UP_TO = AttachmentRegistry.create(Primordial.id("snow_up_to"),
			builder -> builder.persistent(Codec.LONG));
	/** Grass and ferns under the snow, by packed position; the thaw puts them back. Saved as a list. */
	public static final AttachmentType<Long2ObjectOpenHashMap<BlockState>> BURIED_PLANTS = AttachmentRegistry.create(Primordial.id("buried_plants"),
			builder -> builder.persistent(BuriedPlant.CODEC.listOf().xmap(
					plants -> plants.stream().collect(Long2ObjectOpenHashMap::new, (map, plant) -> map.put(plant.pos(), plant.state()), Long2ObjectOpenHashMap::putAll),
					map -> map.long2ObjectEntrySet().stream().map(entry -> new BuriedPlant(entry.getLongKey(), entry.getValue())).toList())));

	private record BuriedPlant(long pos, BlockState state) {
		private static final Codec<BuriedPlant> CODEC = RecordCodecBuilder.create(instance -> instance.group(
				Codec.LONG.fieldOf("pos").forGetter(BuriedPlant::pos),
				BlockState.CODEC.fieldOf("state").forGetter(BuriedPlant::state)
		).apply(instance, BuriedPlant::new));
	}

	public static final AttachmentType<ChunkData> CHUNK = AttachmentRegistry.create(Primordial.id("chunk"),
			builder -> builder.persistent(ChunkData.CODEC).initializer(() -> ChunkData.DEFAULT));

	/** How settled a chunk was when last recorded; see Danger. */
	public static final AttachmentType<Settling> SETTLING = AttachmentRegistry.create(Primordial.id("settling"),
			builder -> builder.persistent(Settling.CODEC));

	private PrimordialData() {
	}

	/** Loads the class so the attachment types register during mod init. */
	public static void register() {
	}
}
