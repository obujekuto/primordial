package obujekuto.primordial.patrol;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import net.fabricmc.fabric.api.loot.v3.LootTableEvents;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.RandomSource;
import net.minecraft.world.DifficultyInstance;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.entity.monster.PatrollingMonster;
import net.minecraft.world.entity.monster.illager.Evoker;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.storage.loot.parameters.LootContextParams;
import obujekuto.primordial.core.config.PrimordialConfig;
import obujekuto.primordial.core.data.MobData;
import obujekuto.primordial.core.data.PrimordialData;
import obujekuto.primordial.mob.Danger;

/**
 * Pillager patrols bring every kind of illager. The captain is a Pillager as in vanilla; each member after it is drawn
 * by weight from patrol_members.json, among the mobs the patrol's danger and size allow and that aren't at their max
 * or a patrol cap (Ravagers, spellcasters, heavy members). A Ravager is ridden by the next Pillager or Vindicator.
 * Patrol Evokers drop their Totem of Undying only at evoker_totem_chance.
 */
public final class Patrols {
	/** Entity tag on every patrol member, so their drops can be told from a raid's. */
	public static final String TAG = "primordial_patrol";
	/** Every vanilla {@link PatrollingMonster}; vanilla can't spawn anything else in a patrol. */
	private static final Set<EntityType<?>> PATROLLING = Set.of(EntityTypes.PILLAGER, EntityTypes.VINDICATOR, EntityTypes.EVOKER,
			EntityTypes.ILLUSIONER, EntityTypes.RAVAGER, EntityTypes.WITCH);
	private static final Set<EntityType<?>> SPELLCASTERS = Set.of(EntityTypes.EVOKER, EntityTypes.ILLUSIONER);
	private static final Set<EntityType<?>> HEAVY = Set.of(EntityTypes.EVOKER, EntityTypes.ILLUSIONER, EntityTypes.RAVAGER);
	private static final Set<EntityType<?>> RIDERS = Set.of(EntityTypes.PILLAGER, EntityTypes.VINDICATOR);

	/** The inhabited time at which vanilla's regional difficulty stops rising. */
	private static final long FULL_INHABITED_TIME = 3_600_000;

	/** The patrol being spawned: vanilla spawns a whole patrol in one go, captain first. */
	private static Patrol current;

	private Patrols() {
	}

	private static final class Patrol {
		final int size;
		final double danger;
		final Map<EntityType<?>, Integer> members = new HashMap<>();
		int spawned = 1;
		PatrollingMonster ravager;

		Patrol(int size, double danger) {
			this.size = size;
			this.danger = danger;
		}
	}

	public static void register() {
		LootTableEvents.MODIFY_DROPS.register((table, context, drops) -> {
			if (context.getOptional(LootContextParams.THIS_ENTITY) instanceof Evoker evoker && evoker.entityTags().contains(TAG)
					&& context.getRandom().nextDouble() >= PrimordialConfig.get().patrols().evokerTotemChance()) {
				drops.removeIf(stack -> stack.is(Items.TOTEM_OF_UNDYING));
			}
		});
	}

	/** The type of the next patrol member; the captain starts a new patrol at its spot. */
	public static EntityType<? extends PatrollingMonster> next(ServerLevel level, BlockPos pos, RandomSource random, boolean captain) {
		if (captain) {
			int size = (int) Math.ceil(difficulty(level, pos).getEffectiveDifficulty()) + 1;
			current = new Patrol(size, Danger.at(level, pos));
			return EntityTypes.PILLAGER;
		}
		if (current == null) {
			return EntityTypes.PILLAGER;
		}
		Patrol patrol = current;
		patrol.spawned++;
		if (patrol.ravager != null) {
			List<EntityType<? extends PatrollingMonster>> riders = List.of(EntityTypes.PILLAGER, EntityTypes.VINDICATOR);
			return riders.get(random.nextInt(riders.size()));
		}
		PatrolsConfig config = PrimordialConfig.get().patrols();
		Map<EntityType<? extends PatrollingMonster>, Integer> weights = new java.util.LinkedHashMap<>();
		PrimordialConfig.get().patrolMembers().forEach((id, member) -> BuiltInRegistries.ENTITY_TYPE.getOptional(Identifier.parse(id))
				.filter(type -> allowed(type, member, patrol, config))
				.ifPresent(type -> weights.put(patrolType(type), member.weight())));
		int total = weights.values().stream().mapToInt(Integer::intValue).sum();
		if (total <= 0) {
			return EntityTypes.PILLAGER;
		}
		int roll = random.nextInt(total);
		for (var entry : weights.entrySet()) {
			roll -= entry.getValue();
			if (roll < 0) {
				return entry.getKey();
			}
		}
		return EntityTypes.PILLAGER;
	}

	/**
	 * What vanilla sizes a patrol by, with danger in place of the chunk's inhabited time: vanilla sends bigger patrols
	 * the longer players have lived somewhere, Primordial the wilder it is.
	 */
	public static DifficultyInstance difficulty(ServerLevel level, BlockPos pos) {
		return new DifficultyInstance(level.getDifficulty(), level.getOverworldClockTime(),
				(long) (Danger.at(level, pos) * FULL_INHABITED_TIME), level.getMoonBrightness(pos));
	}

	private static boolean allowed(EntityType<?> type, PatrolMember member, Patrol patrol, PatrolsConfig config) {
		if (member.weight() <= 0 || patrol.danger < member.fromDanger() || patrol.size < member.fromSize()
				|| !PATROLLING.contains(type)) {
			return false;
		}
		if (member.max() > 0 && patrol.members.getOrDefault(type, 0) >= member.max()) {
			return false;
		}
		if (type == EntityTypes.RAVAGER && (count(patrol, Set.of(EntityTypes.RAVAGER)) >= config.maxRavagers()
				|| config.ravagerRider() && patrol.spawned >= patrol.size)) {
			return false;
		}
		return !(SPELLCASTERS.contains(type) && count(patrol, SPELLCASTERS) >= config.maxSpellcasters()
				|| HEAVY.contains(type) && count(patrol, HEAVY) >= config.maxHeavy());
	}

	private static int count(Patrol patrol, Set<EntityType<?>> types) {
		return types.stream().mapToInt(type -> patrol.members.getOrDefault(type, 0)).sum();
	}

	@SuppressWarnings("unchecked")
	private static EntityType<? extends PatrollingMonster> patrolType(EntityType<?> type) {
		return (EntityType<? extends PatrollingMonster>) type;
	}

	/** After a member is made: tagged, counted, kept Common when members don't roll rarity, and seated on the patrol's Ravager. */
	public static void joined(PatrollingMonster mob) {
		mob.addTag(TAG);
		if (!PrimordialConfig.get().patrols().rollRarity()) {
			mob.setAttached(PrimordialData.MOB, MobData.COMMON);
		}
		Patrol patrol = current;
		if (patrol == null) {
			return;
		}
		patrol.members.merge(mob.getType(), 1, Integer::sum);
		if (mob.getType() == EntityTypes.RAVAGER && PrimordialConfig.get().patrols().ravagerRider()) {
			patrol.ravager = mob;
		}
	}

	/** After a member is in the world: a Pillager or Vindicator mounts the Ravager waiting for a rider. */
	public static void spawned(PatrollingMonster mob) {
		Patrol patrol = current;
		if (patrol != null && patrol.ravager != null && RIDERS.contains(mob.getType()) && patrol.ravager.isAlive()) {
			mob.startRiding(patrol.ravager, true, true);
			patrol.ravager = null;
		}
	}
}
