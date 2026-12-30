package obujekuto.primordial.mixin.terrain;

import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import net.minecraft.core.Holder;
import net.minecraft.core.HolderSet;
import net.minecraft.world.level.levelgen.NoiseBasedChunkGenerator;
import net.minecraft.world.level.levelgen.carver.WorldCarver;
import obujekuto.primordial.terrain.BetaTerrain;
import org.jspecify.annotations.Nullable;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;

@Mixin(NoiseBasedChunkGenerator.class)
public abstract class NoiseBasedChunkGeneratorMixin implements BetaTerrain.CarverOverride {
	@Unique
	private @Nullable HolderSet<WorldCarver> primordial$carvers;

	@Override
	public void primordial$setCarvers(HolderSet<WorldCarver> carvers) {
		primordial$carvers = carvers;
	}

	@ModifyExpressionValue(method = "generateCarvingMask", at = @At(value = "INVOKE",
			target = "Lnet/minecraft/world/level/biome/BiomeGenerationSettings;getCarvers()Ljava/lang/Iterable;"))
	private Iterable<Holder<WorldCarver>> primordial$betaCaves(Iterable<Holder<WorldCarver>> ofBiome) {
		return primordial$carvers == null ? ofBiome : primordial$carvers;
	}
}
