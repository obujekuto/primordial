package obujekuto.primordial.item;

import java.util.List;
import java.util.Set;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.tags.ItemTags;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.projectile.FishingHook;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.storage.loot.BuiltInLootTables;
import net.minecraft.world.level.storage.loot.LootParams;
import net.minecraft.world.level.storage.loot.parameters.LootContextParamSets;
import net.minecraft.world.level.storage.loot.parameters.LootContextParams;
import net.minecraft.world.phys.Vec3;

/** Fishing rod enchantments, called by FishingHookMixin as a hook flies, catches and is reeled in. */
public final class FishingEffects {
	private static final Set<Item> TREASURE = Set.of(Items.NAME_TAG, Items.NAUTILUS_SHELL, Items.SADDLE, Items.ENCHANTED_BOOK);

	private static final int GRAPPLING_COOLDOWN = 120;
	/** Durability a pull costs, as much as reeling in a mob. */
	public static final int GRAPPLING_WEAR = 5;

	private FishingEffects() {
	}

	/** Treasure is enchanted gear and books, name tags, nautilus shells and saddles; anything else that isn't a fish is junk. */
	public static String category(ItemStack caught) {
		return caught.is(ItemTags.FISHES) ? "fish" : TREASURE.contains(caught.getItem()) || caught.isEnchanted() ? "treasure" : "junk";
	}

	/** An enchantment's value on the rod the hook's owner holds. */
	public static double value(Entity owner, String modifier) {
		return owner instanceof Player player ? ItemEffects.value(rod(player), modifier) : 0;
	}

	private static ItemStack rod(Player player) {
		return player.getMainHandItem().is(Items.FISHING_ROD) ? player.getMainHandItem() : player.getOffhandItem();
	}

	/** The hook caught something: the rod's on-hit enchantments apply. */
	public static void hooked(FishingHook hook, Entity target) {
		if (target instanceof LivingEntity living && hook.getPlayerOwner() != null) {
			ItemEffects.hooked(living, hook.getPlayerOwner(), rod(hook.getPlayerOwner()));
		}
	}

	/** Discerning swaps junk for a roll on the fish table; Bountiful may double the catch. */
	public static void catches(List<ItemStack> caught, ItemStack rod, FishingHook hook) {
		ServerLevel level = (ServerLevel) hook.level();
		if (caught.stream().anyMatch(stack -> category(stack).equals("junk")) && level.getRandom().nextDouble() < ItemEffects.value(rod, "discerning")) {
			caught.removeIf(stack -> category(stack).equals("junk"));
			caught.addAll(level.getServer().reloadableRegistries().getLootTable(BuiltInLootTables.FISHING_FISH).getRandomItems(new LootParams.Builder(level)
					.withParameter(LootContextParams.ORIGIN, hook.position()).withParameter(LootContextParams.TOOL, rod)
					.withParameter(LootContextParams.THIS_ENTITY, hook).create(LootContextParamSets.FISHING)));
		}
		ItemEffects.bountiful(caught, rod, level.getRandom());
	}

	/** Smelting rods: a catch may land cooked. */
	public static ItemStack cooked(ItemStack caught, ItemStack rod, ServerLevel level) {
		return level.getRandom().nextDouble() < ItemEffects.value(rod, "smelting") ? ItemEffects.smelted(caught, level) : caught;
	}

	/** Disarming: the hooked mob may lose what's in its main hand, dropped by its usual chance and as worn as from a kill. */
	public static void disarm(Mob mob, ItemStack rod) {
		ItemStack weapon = mob.getMainHandItem();
		if (weapon.isEmpty() || mob.getRandom().nextDouble() >= ItemEffects.value(rod, "disarming")) {
			return;
		}
		if (mob.getRandom().nextFloat() < mob.getDropChances().byEquipment(EquipmentSlot.MAINHAND)) {
			boolean preserved = mob.getDropChances().isPreserved(EquipmentSlot.MAINHAND);
			if (!preserved && weapon.isDamageableItem()) {
				weapon.setDamageValue(weapon.getMaxDamage() - mob.getRandom().nextInt(1 + mob.getRandom().nextInt(Math.max(weapon.getMaxDamage() - 3, 1))));
			}
			Sealing.sealDrop(mob, weapon, preserved);
			mob.spawnAtLocation((ServerLevel) mob.level(), weapon.copy());
		}
		mob.setItemSlot(EquipmentSlot.MAINHAND, ItemStack.EMPTY);
		mob.playSound(SoundEvents.ITEM_BREAK.value());
	}

	/**
	 * Grappling: throws the angler toward a hook that holds on to a block, as far as the rank reaches, and puts the rod on
	 * cooldown. Not while flying with an elytra, which would make it a way to travel. True when it pulled.
	 */
	public static boolean grapple(FishingHook hook, Player angler, ItemStack rod) {
		double reach = ItemEffects.value(rod, "grappling");
		boolean onBlock = BlockPos.betweenClosedStream(hook.getBoundingBox().inflate(0.1))
				.anyMatch(pos -> !hook.level().getBlockState(pos).getCollisionShape(hook.level(), pos).isEmpty());
		if (reach <= 0 || !onBlock || angler.getAbilities().flying) {
			return false;
		}
		Vec3 way = hook.position().subtract(angler.position());
		way = way.scale(Math.min(1, reach / way.length()));
		// in the air a player loses 9% of sideways speed each tick, and 0.08 of upward speed
		angler.setDeltaMovement(way.x * 0.12, 0.3 + Math.sqrt(0.18 * Math.max(0, way.y)), way.z * 0.12);
		angler.syncVelocity = true;
		angler.getCooldowns().addCooldown(rod, GRAPPLING_COOLDOWN);
		return true;
	}
}
