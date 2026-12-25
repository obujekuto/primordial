package obujekuto.primordial.mixin.season;

import net.minecraft.core.Holder;
import net.minecraft.world.entity.npc.villager.VillagerType;
import net.minecraft.world.level.biome.Biome;
import obujekuto.primordial.season.SeasonalBiomes;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyVariable;

@Mixin(VillagerType.class)
public class VillagerTypeMixin {
	/** Villagers dress for the base biome: a taiga in winter still gives taiga villagers. */
	@ModifyVariable(method = "byBiome", at = @At("HEAD"), argsOnly = true)
	private static Holder<Biome> primordial$baseBiome(Holder<Biome> biome) {
		return SeasonalBiomes.base(biome);
	}
}
