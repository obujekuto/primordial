package obujekuto.primordial.core.data;

import net.fabricmc.fabric.api.attachment.v1.AttachmentRegistry;
import net.fabricmc.fabric.api.attachment.v1.AttachmentType;
import obujekuto.primordial.Primordial;

/** Persistent attachment types. Fields are only ever added, so old saves keep loading. */
public final class PrimordialData {
	public static final AttachmentType<PlayerData> PLAYER = AttachmentRegistry.create(Primordial.id("player"),
			builder -> builder.persistent(PlayerData.CODEC).initializer(() -> PlayerData.DEFAULT).copyOnDeath());

	public static final AttachmentType<MobData> MOB = AttachmentRegistry.create(Primordial.id("mob"),
			builder -> builder.persistent(MobData.CODEC));

	public static final AttachmentType<ChunkData> CHUNK = AttachmentRegistry.create(Primordial.id("chunk"),
			builder -> builder.persistent(ChunkData.CODEC).initializer(() -> ChunkData.DEFAULT));

	private PrimordialData() {
	}

	/** Loads the class so the attachment types register during mod init. */
	public static void register() {
	}
}
