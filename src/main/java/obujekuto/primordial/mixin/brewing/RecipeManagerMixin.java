package obujekuto.primordial.mixin.brewing;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.item.crafting.Ingredient;
import net.minecraft.world.item.crafting.RecipeManager;
import net.minecraft.world.item.crafting.RecipePropertySet;
import obujekuto.primordial.brewing.Brewing;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Clients learn here what the brewing stand's slots take. */
@Mixin(RecipeManager.class)
public class RecipeManagerMixin {
	@Shadow
	private Map<ResourceKey<RecipePropertySet>, RecipePropertySet> propertySets;

	@Inject(method = "finalizeRecipeLoading", at = @At("TAIL"))
	private void primordial$brewingSlots(CallbackInfo ci) {
		Map<ResourceKey<RecipePropertySet>, RecipePropertySet> sets = new HashMap<>(propertySets);
		sets.put(RecipePropertySet.BREWING_REAGENTS, RecipePropertySet.create(List.of(Ingredient.of(Brewing.ingredients()))));
		sets.put(RecipePropertySet.BREWING_INPUTS, RecipePropertySet.create(List.of(Ingredient.of(Brewing.containers()))));
		propertySets = Map.copyOf(sets);
	}
}
