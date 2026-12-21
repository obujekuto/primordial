package obujekuto.primordial.mixin.enchanting;

import it.unimi.dsi.fastutil.objects.Reference2ObjectMap;
import net.minecraft.core.component.DataComponentMap;
import net.minecraft.core.component.DataComponentType;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

/** Lets the enchantment modify event read and replace an enchantment's single-value effects. */
@Mixin(DataComponentMap.Builder.class)
public interface DataComponentMapBuilderAccessor {
	@Accessor("map")
	Reference2ObjectMap<DataComponentType<?>, Object> primordial$map();
}
