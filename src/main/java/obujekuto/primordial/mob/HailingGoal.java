package obujekuto.primordial.mob;

import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.Difficulty;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.goal.Goal;
import net.minecraft.world.entity.projectile.Projectile;
import net.minecraft.world.entity.projectile.throwableitemprojectile.IceBall;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;

/**
 * Hailing: throws ice balls as a vanilla Frostbite does, while the mob keeps walking toward its target. It claims no goal
 * flags, so movement and melee go on. The balls count as {@link MobAttacks}: fixed damage, and only the target is hurt.
 */
final class HailingGoal extends Goal {
	private static final double MIN_DISTANCE = 2;
	private static final double MAX_DISTANCE = 16;
	private static final float SPEED = 1.6f;

	private final Mob mob;
	private int wait;

	HailingGoal(Mob mob) {
		this.mob = mob;
	}

	@Override
	public boolean canUse() {
		LivingEntity target = mob.getTarget();
		if (target == null || !target.isAlive() || !MobModifiers.has(mob, "hailing")) {
			return false;
		}
		double distance = mob.distanceTo(target);
		return distance > MIN_DISTANCE && distance < MAX_DISTANCE && mob.getSensing().hasLineOfSight(target);
	}

	@Override
	public boolean requiresUpdateEveryTick() {
		return true;
	}

	@Override
	public void start() {
		wait = interval();
	}

	@Override
	public void tick() {
		LivingEntity target = mob.getTarget();
		// the target may have died since the last canUse, which only runs every other tick
		if (--wait > 0 || target == null) {
			return;
		}
		wait = interval();
		ServerLevel level = (ServerLevel) mob.level();
		ItemStack stack = new ItemStack(Items.ICE_BALL);
		IceBall ball = new IceBall(level, mob, stack);
		ball.addTag(MobAttacks.ATTACK_TAG);
		double x = target.getX() - mob.getX();
		double z = target.getZ() - mob.getZ();
		double y = target.getY(1 / 3.0) - ball.getY() + Math.sqrt(x * x + z * z) * ball.getTrajectoryCorrectionFactor();
		// a ranged mob's vanilla aim: better on harder difficulties
		Projectile.spawnProjectileUsingShoot(ball, level, stack, x, y, z, SPEED, 14 - level.getDifficulty().getId() * 4);
		mob.swingForAttack(InteractionHand.MAIN_HAND);
		mob.playSound(SoundEvents.FROSTBITE_THROW, 1, 0.4f / (mob.getRandom().nextFloat() * 0.4f + 0.8f));
	}

	/** Ticks to the next throw: the modifier's seconds on Normal, give or take a third. Twice that on Easy, three quarters on Hard. */
	private int interval() {
		Difficulty difficulty = mob.level().getDifficulty();
		double factor = difficulty == Difficulty.EASY ? 2 : difficulty == Difficulty.HARD ? 0.75 : 1;
		return (int) Math.round(MobModifiers.value(mob, "hailing") * 20 * factor * (2 + 2 * mob.getRandom().nextDouble()) / 3);
	}
}
