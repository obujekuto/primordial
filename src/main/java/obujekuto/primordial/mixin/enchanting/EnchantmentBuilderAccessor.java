package obujekuto.primordial.mixin.enchanting;

import java.util.List;
import java.util.Map;
import net.minecraft.core.component.DataComponentMap;
import net.minecraft.core.HolderSet;
import net.minecraft.core.component.DataComponentType;
import net.minecraft.world.item.enchantment.Enchantment;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Mutable;
import org.spongepowered.asm.mixin.gen.Accessor;
import org.spongepowered.asm.mixin.gen.Invoker;

/** Lets the enchantment modify event replace an enchantment's definition (top rank, weight, slots) and effects. */
@Mixin(Enchantment.Builder.class)
public interface EnchantmentBuilderAccessor {
	@Accessor("definition")
	Enchantment.EnchantmentDefinition primordial$definition();

	@Mutable
	@Accessor("definition")
	void primordial$setDefinition(Enchantment.EnchantmentDefinition definition);

	@Accessor("exclusiveSet")
	HolderSet<Enchantment> primordial$exclusiveSet();

	@Accessor("effectLists")
	Map<DataComponentType<?>, List<?>> primordial$effectLists();

	@Accessor("effectMapBuilder")
	DataComponentMap.Builder primordial$effectMap();

	@Invoker("getEffectsList")
	<E> List<E> primordial$effects(DataComponentType<List<E>> type);
}
