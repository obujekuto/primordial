package obujekuto.primordial.mixin.enchanting;

import net.minecraft.core.HolderSet;
import net.minecraft.world.item.enchantment.Enchantment;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Mutable;
import org.spongepowered.asm.mixin.gen.Accessor;

/** Lets the enchantment modify event replace an enchantment's definition (top rank, weight, slots). */
@Mixin(Enchantment.Builder.class)
public interface EnchantmentBuilderAccessor {
	@Accessor("definition")
	Enchantment.EnchantmentDefinition primordial$definition();

	@Mutable
	@Accessor("definition")
	void primordial$setDefinition(Enchantment.EnchantmentDefinition definition);

	@Accessor("exclusiveSet")
	HolderSet<Enchantment> primordial$exclusiveSet();
}
