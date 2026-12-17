package obujekuto.primordial.core.data;

import com.mojang.serialization.Codec;
import net.fabricmc.fabric.api.attachment.v1.AttachmentRegistry;
import net.fabricmc.fabric.api.attachment.v1.AttachmentType;
import obujekuto.primordial.Primordial;

/** Persistent attachment types. Fields are only ever added, so old saves keep loading. */
public final class PrimordialData {
	public static final AttachmentType<PlayerData> PLAYER = AttachmentRegistry.create(Primordial.id("player"),
			builder -> builder.persistent(PlayerData.CODEC).initializer(() -> PlayerData.DEFAULT).copyOnDeath());

	public static final AttachmentType<MobData> MOB = AttachmentRegistry.create(Primordial.id("mob"),
			builder -> builder.persistent(MobData.CODEC));

	/** Mobs from spawners and trial spawners, which never drop shards or modified items. */
	/** The season a chunk's biomes were last converted to; see SeasonalBiomes. */
	public static final AttachmentType<String> CHUNK_SEASON = AttachmentRegistry.create(Primordial.id("season"),
			builder -> builder.persistent(com.mojang.serialization.Codec.STRING));
	/** Snow and ice placed by players in a chunk, as packed block positions; seasonal melting leaves them. Saved as a list. */
	public static final AttachmentType<it.unimi.dsi.fastutil.longs.LongOpenHashSet> PLACED_SNOW = AttachmentRegistry.create(Primordial.id("placed_snow"),
			builder -> builder.persistent(Codec.LONG.listOf().xmap(it.unimi.dsi.fastutil.longs.LongOpenHashSet::new, java.util.ArrayList::new)));
	/** The name a player gave their wolf; its nameplate shows it after the level. */
	public static final AttachmentType<String> PET_NAME = AttachmentRegistry.create(Primordial.id("pet_name"),
			builder -> builder.persistent(Codec.STRING));
	public static final AttachmentType<Boolean> FROM_SPAWNER = AttachmentRegistry.create(Primordial.id("from_spawner"),
			builder -> builder.persistent(Codec.BOOL));

	public static final AttachmentType<ChunkData> CHUNK = AttachmentRegistry.create(Primordial.id("chunk"),
			builder -> builder.persistent(ChunkData.CODEC).initializer(() -> ChunkData.DEFAULT));

	private PrimordialData() {
	}

	/** Loads the class so the attachment types register during mod init. */
	public static void register() {
	}
}
