package obujekuto.primordial.brewing;

import it.unimi.dsi.fastutil.ints.IntList;
import java.util.List;
import java.util.stream.IntStream;
import net.minecraft.core.BlockPos;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.AreaEffectCloud;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.projectile.FireworkRocketEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.component.FireworkExplosion;
import net.minecraft.world.item.component.Fireworks;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import obujekuto.primordial.core.config.PrimordialConfig;

/**
 * The last two seconds of a brew that may fail: hissing and smoke, the same either way. The ingredient is already gone.
 * Bottles taken out in time stay as they were; the rest get fireworks and the potion, or one of the failures.
 */
public final class UnstableBrew {
	public static final int TICKS = 40;
	private static final byte FIREWORK_EXPLODES = 17;
	private static final double RADIUS = 3;

	private final Brewing.Plan plan;
	private final boolean fails;
	/** The bottles as they were when it began. */
	private final List<ItemStack> bottles;
	private int left = TICKS;

	public UnstableBrew(Brewing.Plan plan, boolean fails, List<ItemStack> bottles) {
		this.plan = plan;
		this.fails = fails;
		this.bottles = bottles.stream().map(ItemStack::copy).toList();
	}

	/** One tick; true when it is over. */
	public boolean tick(ServerLevel level, BlockPos pos, List<ItemStack> slots) {
		Vec3 center = Vec3.atCenterOf(pos);
		if (left == TICKS) {
			level.playSound(null, pos, SoundEvents.CREEPER_PRIMED, SoundSource.BLOCKS, 1, 0.7f);
		}
		level.sendParticles(ParticleTypes.SMOKE, center.x, center.y + 0.4, center.z, 3, 0.15, 0.1, 0.15, 0.02);
		if (IntStream.range(0, bottles.size()).noneMatch(slot -> left(slots, slot))) {
			return true;
		}
		if (--left > 0) {
			return false;
		}
		if (!fails) {
			ItemStack made = ItemStack.EMPTY;
			for (int slot = 0; slot < bottles.size(); slot++) {
				if (left(slots, slot) && !plan.results().get(slot).isEmpty()) {
					made = plan.results().get(slot);
					slots.set(slot, made);
				}
			}
			level.levelEvent(1035, pos, 0);
			firework(level, center, PotionItems.contents(made).getColor() & 0xFFFFFF);
			return true;
		}
		BrewingConfig config = PrimordialConfig.get().brewing();
		double pick = level.getRandom().nextDouble() * (config.cloudWeight() + config.blastWeight() + config.strangeWeight());
		if (plan.blast() || pick < config.blastWeight()) {
			clear(slots);
			blast(level, pos, center);
		} else if (pick < config.blastWeight() + config.cloudWeight()) {
			clear(slots);
			cloud(level, center);
		} else {
			for (int slot = 0; slot < bottles.size(); slot++) {
				if (left(slots, slot) && !plan.results().get(slot).isEmpty()) {
					slots.set(slot, PotionItems.strange(slots.get(slot).getItem(), level.getRandom()));
				}
			}
			level.levelEvent(1035, pos, 0);
		}
		return true;
	}

	/** Still the bottle it began with. */
	private boolean left(List<ItemStack> slots, int slot) {
		return !bottles.get(slot).isEmpty() && ItemStack.matches(bottles.get(slot), slots.get(slot));
	}

	private void clear(List<ItemStack> slots) {
		for (int slot = 0; slot < bottles.size(); slot++) {
			slots.set(slot, ItemStack.EMPTY);
		}
	}

	/** Clients draw the burst; the server deals no damage. */
	private static void firework(ServerLevel level, Vec3 center, int color) {
		ItemStack rocket = new ItemStack(Items.FIREWORK_ROCKET);
		rocket.set(DataComponents.FIREWORKS, new Fireworks(0,
				List.of(new FireworkExplosion(FireworkExplosion.Shape.SMALL_BALL, IntList.of(color), IntList.of(), false, false))));
		FireworkRocketEntity firework = new FireworkRocketEntity(level, center.x, center.y + 0.7, center.z, rocket);
		level.addFreshEntity(firework);
		level.broadcastEntityEvent(firework, FIREWORK_EXPLODES);
		firework.discard();
	}

	private static void cloud(ServerLevel level, Vec3 center) {
		AreaEffectCloud cloud = new AreaEffectCloud(level, center.x, center.y - 0.5, center.z);
		cloud.setRadius((float) RADIUS);
		cloud.setDuration(200);
		cloud.setWaitTime(0);
		cloud.addEffect(new MobEffectInstance(MobEffects.POISON, 100, 1));
		level.addFreshEntity(cloud);
		level.playSound(null, center.x, center.y, center.z, SoundEvents.SPLASH_POTION_BREAK, SoundSource.BLOCKS, 1, 0.8f);
	}

	/** Breaks only the stand, which drops. */
	private static void blast(ServerLevel level, BlockPos pos, Vec3 center) {
		BrewingConfig config = PrimordialConfig.get().brewing();
		level.destroyBlock(pos, true);
		level.sendParticles(ParticleTypes.EXPLOSION, center.x, center.y, center.z, 4, 0.6, 0.6, 0.6, 0);
		level.playSound(null, pos, SoundEvents.GENERIC_EXPLODE.value(), SoundSource.BLOCKS, 2, 1);
		for (LivingEntity entity : level.getEntitiesOfClass(LivingEntity.class, new AABB(pos).inflate(RADIUS))) {
			double distance = Math.sqrt(entity.getBoundingBox().distanceToSqr(center));
			if (distance < RADIUS && entity.hurtServer(level, level.damageSources().explosion(null, null), (float) (config.blastDamage() * (1 - distance / RADIUS)))
					&& entity instanceof Player) {
				entity.addEffect(new MobEffectInstance(MobEffects.UNLUCK, (int) (config.blastBadLuckMinutes() * 1200)));
			}
		}
	}
}
