package obujekuto.primordial.mixin.quest;

import java.util.Collection;
import java.util.Set;
import net.minecraft.advancements.triggers.FishingRodHookedTrigger;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.ItemTags;
import net.minecraft.world.entity.projectile.FishingHook;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import obujekuto.primordial.season.Season;
import obujekuto.primordial.season.Seasons;
import obujekuto.primordial.quest.QuestTask;
import obujekuto.primordial.quest.Quests;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Fish quests: the item caught, or its fishing category: treasure (enchanted gear and books, name tags, nautilus
 * shells, saddles) or junk (anything else that isn't a fish). With raining: it rains at the bobber; winter: in winter.
 */
@Mixin(FishingRodHookedTrigger.class)
public class FishingRodHookedTriggerMixin {
	private static final Set<Item> TREASURE = Set.of(Items.NAME_TAG, Items.NAUTILUS_SHELL, Items.SADDLE, Items.ENCHANTED_BOOK);

	@Inject(method = "trigger", at = @At("HEAD"))
	private void primordial$quest(ServerPlayer player, ItemStack rod, FishingHook hook, Collection<ItemStack> items, CallbackInfo ci) {
		boolean raining = player.level().isRainingAt(hook.blockPosition().above());
		boolean winter = Seasons.current(player.level()) == Season.WINTER;
		for (ItemStack item : items) {
			String category = item.is(ItemTags.FISHES) ? "fish" : TREASURE.contains(item.getItem()) || item.isEnchanted() ? "treasure" : "junk";
			Quests.progress(player, QuestTask.Type.FISH, task -> (task.has(item) || task.has(category))
					&& (!task.with().equals("raining") || raining) && (!task.with().equals("winter") || winter), item.getCount());
		}
	}
}
