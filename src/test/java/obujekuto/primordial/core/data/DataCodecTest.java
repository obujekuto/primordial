package obujekuto.primordial.core.data;

import static org.junit.jupiter.api.Assertions.assertEquals;

import com.mojang.serialization.Codec;
import java.util.List;
import java.util.Optional;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.NbtOps;
import obujekuto.primordial.rarity.ModifierRoll;
import obujekuto.primordial.rarity.Rarity;
import org.junit.jupiter.api.Test;

class DataCodecTest {
	@Test
	void valuesRoundTrip() {
		roundTrip(PlayerData.CODEC, new PlayerData(-42.5, 80, Optional.of(false), true, 72000));
		roundTrip(MobData.CODEC, new MobData(Rarity.EPIC, List.of(new ModifierRoll("hasted", 0.25))));
		roundTrip(MobData.CODEC, new MobData(Rarity.LEGENDARY, List.of()).withName("Gorefang, the Hollow Maw"));
		roundTrip(ChunkData.CODEC, new ChunkData(Optional.of(5)));
		roundTrip(ItemData.CODEC, new ItemData(Rarity.RARE, false, Optional.of("diamond_nugget")));
	}

	@Test
	void missingFieldsGetDefaults() {
		assertEquals(PlayerData.DEFAULT, decode(PlayerData.CODEC, new CompoundTag()));
		assertEquals(ChunkData.DEFAULT, decode(ChunkData.CODEC, new CompoundTag()));
		assertEquals(ItemData.DEFAULT, decode(ItemData.CODEC, new CompoundTag()));
		assertEquals(MobData.COMMON, decode(MobData.CODEC, new CompoundTag()));
	}

	private static <T> void roundTrip(Codec<T> codec, T value) {
		assertEquals(value, decode(codec, codec.encodeStart(NbtOps.INSTANCE, value).getOrThrow()));
	}

	private static <T> T decode(Codec<T> codec, net.minecraft.nbt.Tag tag) {
		return codec.parse(NbtOps.INSTANCE, tag).getOrThrow();
	}
}
