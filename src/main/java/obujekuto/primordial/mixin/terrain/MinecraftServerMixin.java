package obujekuto.primordial.mixin.terrain;

import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.level.dimension.LevelStem;
import net.minecraft.world.level.storage.SavedDataStorage;
import net.minecraft.world.level.storage.WorldData;
import obujekuto.primordial.terrain.BetaTerrain;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;

@Mixin(MinecraftServer.class)
public abstract class MinecraftServerMixin {
	@Shadow
	@Final
	protected WorldData worldData;
	@Shadow
	@Final
	private SavedDataStorage savedDataStorage;

	@ModifyExpressionValue(method = "createLevels", at = @At(value = "INVOKE", ordinal = 0,
			target = "Lnet/minecraft/core/Registry;getValue(Lnet/minecraft/resources/ResourceKey;)Ljava/lang/Object;"))
	private Object primordial$betaTerrain(Object overworld) {
		return BetaTerrain.overworld((LevelStem) overworld, ((MinecraftServer) (Object) this).registryAccess(), savedDataStorage,
				!worldData.overworldData().isInitialized());
	}
}
