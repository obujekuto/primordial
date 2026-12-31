package obujekuto.primordial.brewing;

import java.util.List;
import java.util.stream.IntStream;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ColorParticleOption;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.AreaEffectCloud;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import obujekuto.primordial.advancement.Advancements;
import obujekuto.primordial.core.config.PrimordialConfig;

/**
 * The last two seconds of a brew that may fail: a hiss, then smoke, the same either way. The ingredient is already gone.
 * Bottles taken out in time stay as they were; the rest get sparks and the potion, or one of the failures.
 */
public final class UnstableBrew {
	public static final int TICKS = 40;
	/** The sharp hiss isn't among them: it means the last two seconds. */
	private static final List<SoundEvent> ROUGH = List.of(SoundEvents.LAVA_AMBIENT, SoundEvents.BUBBLE_COLUMN_WHIRLPOOL_AMBIENT,
			SoundEvents.BUBBLE_COLUMN_UPWARDS_AMBIENT, SoundEvents.CAMPFIRE_CRACKLE, SoundEvents.BREWING_STAND_BREW);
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

	/** Called every tick of a brew that may fail; plays one now and then, about every second. */
	public static void roughSounds(ServerLevel level, BlockPos pos) {
		if (level.getRandom().nextInt(20) == 0) {
			level.playSound(null, pos, ROUGH.get(level.getRandom().nextInt(ROUGH.size())), SoundSource.BLOCKS, 0.7f, 0.6f + level.getRandom().nextFloat() * 0.4f);
		}
	}

	public int ticksLeft() {
		return left;
	}

	/** One tick; true when it is over. */
	public boolean tick(ServerLevel level, BlockPos pos, List<ItemStack> slots) {
		Vec3 center = Vec3.atCenterOf(pos);
		if (left == TICKS) {
			level.playSound(null, pos, SoundEvents.LAVA_EXTINGUISH, SoundSource.BLOCKS, 1, 1);
		}
		roughSounds(level, pos);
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
			level.playSound(null, pos, SoundEvents.PLAYER_LEVELUP, SoundSource.BLOCKS, 0.6f, 1.5f);
			level.sendParticles(ParticleTypes.FIREWORK, center.x, center.y + 0.4, center.z, 20, 0.1, 0.1, 0.1, 0.1);
			level.sendParticles(ColorParticleOption.create(ParticleTypes.ENTITY_EFFECT, PotionItems.contents(made).getColor() | 0xFF000000),
					center.x, center.y + 0.6, center.z, 20, 0.3, 0.3, 0.3, 0);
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
			level.playSound(null, pos, SoundEvents.WITCH_CELEBRATE, SoundSource.BLOCKS, 1, 1);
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
		level.getEntitiesOfClass(ServerPlayer.class, new AABB(pos).inflate(8)).forEach(player -> Advancements.grant(player, "brewing/blast"));
		for (LivingEntity entity : level.getEntitiesOfClass(LivingEntity.class, new AABB(pos).inflate(RADIUS))) {
			double distance = Math.sqrt(entity.getBoundingBox().distanceToSqr(center));
			if (distance < RADIUS && entity.hurtServer(level, level.damageSources().explosion(null, null), (float) (config.blastDamage() * (1 - distance / RADIUS)))
					&& entity instanceof Player) {
				entity.addEffect(new MobEffectInstance(MobEffects.UNLUCK, (int) (config.blastBadLuckMinutes() * 1200)));
			}
		}
	}
}
