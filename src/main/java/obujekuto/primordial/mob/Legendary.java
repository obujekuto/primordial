package obujekuto.primordial.mob;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import it.unimi.dsi.fastutil.longs.Long2LongOpenHashMap;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerBossEvent;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.RandomSource;
import net.minecraft.util.datafix.DataFixTypes;
import net.minecraft.world.BossEvent;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.boss.enderdragon.EnderDragon;
import net.minecraft.world.entity.boss.wither.WitherBoss;
import net.minecraft.world.level.saveddata.SavedData;
import net.minecraft.world.level.saveddata.SavedDataType;
import net.minecraft.world.phys.AABB;
import obujekuto.primordial.Primordial;
import obujekuto.primordial.core.config.PrimordialConfig;
import obujekuto.primordial.core.data.MobData;
import obujekuto.primordial.core.data.PrimordialData;
import obujekuto.primordial.loot.KillRules;
import obujekuto.primordial.rarity.Rarity;

/**
 * Legendary mobs: a generated name, a boss bar for players near them who can see them, and limits per region of 8×8 chunks so neither
 * they nor other Rare and stronger mobs can be farmed by reloading chunks. A region spawns one Legendary every
 * legendary_cooldown_days (saved with the world), and while it holds region_rare_cap living Rare or stronger mobs, new
 * spawns there roll no higher than Uncommon.
 */
public final class Legendary {
	private static final int REGION_SHIFT = 7; // 8 chunks, 128 blocks
	private static final double BAR_RANGE = 32;
	private static final List<String> NAME_START = List.of("Gore", "Grim", "Ash", "Bone", "Blight", "Dread", "Frost", "Gloom", "Hollow",
			"Iron", "Mire", "Rot", "Rust", "Shade", "Skull", "Storm", "Thorn", "Venom", "Void", "Wrath");
	private static final List<String> NAME_END = List.of("fang", "maw", "claw", "hide", "bane", "born", "grip", "howl", "jaw", "scar",
			"shard", "spine", "tooth", "wound", "gore", "eye", "heart", "root", "brand", "crown");
	private static final List<String> TITLE_WORD = List.of("Hollow", "Ashen", "Bloated", "Broken", "Cursed", "Drowned", "Eternal",
			"Feral", "Forsaken", "Frozen", "Gnawing", "Hungering", "Rotting", "Restless", "Silent", "Starving", "Sundered", "Twisted",
			"Unseen", "Weeping");
	private static final List<String> TITLE_NOUN = List.of("Maw", "Blight", "Butcher", "Devourer", "Herald", "Husk", "King", "Lurker",
			"Matriarch", "Plague", "Reaper", "Shepherd", "Stalker", "Tyrant", "Warden", "Widow", "Wretch", "Hunger", "Fury", "Scourge");
	private static final Map<Mob, ServerBossEvent> BARS = new HashMap<>();

	private Legendary() {
	}

	public static void register() {
		ServerTickEvents.END_SERVER_TICK.register(server -> {
			boolean players = server.getTickCount() % 20 == 0;
			BARS.entrySet().removeIf(entry -> {
				Mob mob = entry.getKey();
				ServerBossEvent bar = entry.getValue();
				if (mob.isRemoved()) {
					bar.removeAllPlayers();
					return true;
				}
				bar.setProgress(mob.getHealth() / mob.getMaxHealth());
				if (players) {
					for (ServerPlayer player : List.copyOf(bar.getPlayers())) {
						if (!near(player, mob)) {
							bar.removePlayer(player);
						}
					}
					((ServerLevel) mob.level()).getPlayers(player -> near(player, mob)).forEach(bar::addPlayer);
				}
				return false;
			});
		});
	}

	/** Within range and in sight, so a Legendary in a cave doesn't show its bar to players on the surface above it. */
	private static boolean near(ServerPlayer player, Mob mob) {
		return player.level() == mob.level() && player.isAlive() && player.distanceToSqr(mob) <= BAR_RANGE * BAR_RANGE && player.hasLineOfSight(mob);
	}

	/** Shows the mob's boss bar to players near it while it is loaded. The Ender Dragon and Wither have vanilla's. */
	static void track(Mob mob) {
		if (mob instanceof EnderDragon || mob instanceof WitherBoss) {
			return;
		}
		ServerBossEvent bar = BARS.computeIfAbsent(mob, key -> new ServerBossEvent(UUID.randomUUID(), mob.getDisplayName(),
				BossEvent.BossBarColor.YELLOW, BossEvent.BossBarOverlay.PROGRESS));
		bar.setName(mob.getDisplayName());
	}

	/** "Gorefang, the Hollow Maw". */
	static String name(RandomSource random) {
		return pick(NAME_START, random) + pick(NAME_END, random) + ", the " + pick(TITLE_WORD, random) + " " + pick(TITLE_NOUN, random);
	}

	private static String pick(List<String> words, RandomSource random) {
		return words.get(random.nextInt(words.size()));
	}

	/**
	 * A newly spawned mob's roll within its region's limits: Legendary only where danger reaches legendary_min_danger
	 * and the region's cooldown is over; nothing above Uncommon while the region is full of Rare and stronger mobs.
	 */
	public static MobData roll(Mob mob, ServerLevel level) {
		DangerConfig config = PrimordialConfig.get().danger();
		BlockPos pos = mob.blockPosition();
		long region = region(pos);
		long now = level.getGameTime();
		long cooldown = Math.round(config.legendaryCooldownDays() * 24_000);
		double danger = Danger.at(level, pos);
		boolean legendary = danger >= config.legendaryMinDanger() && regions(level).ready(region, now, cooldown);
		MobData data = MobModifiers.roll(mob, danger, KillRules.fatigueMultiplier(mob), legendary);
		if (data.rarity().compareTo(Rarity.RARE) >= 0 && liveRare(level, pos, mob) >= config.regionRareCap()) {
			data = MobModifiers.roll(mob, danger, 0, false);
		}
		if (data.rarity() == Rarity.LEGENDARY) {
			regions(level).claim(region, now);
		}
		return data;
	}

	private static int liveRare(ServerLevel level, BlockPos pos, Mob self) {
		int x = pos.getX() >> REGION_SHIFT << REGION_SHIFT;
		int z = pos.getZ() >> REGION_SHIFT << REGION_SHIFT;
		AABB area = new AABB(x, level.getMinY(), z, x + (1 << REGION_SHIFT), level.getMaxY() + 1, z + (1 << REGION_SHIFT));
		return level.getEntitiesOfClass(Mob.class, area, mob -> mob != self && mob.hasAttached(PrimordialData.MOB)
				&& mob.getAttached(PrimordialData.MOB).rarity().compareTo(Rarity.RARE) >= 0).size();
	}

	private static long region(BlockPos pos) {
		return ((long) (pos.getX() >> REGION_SHIFT) << 32) | ((pos.getZ() >> REGION_SHIFT) & 0xFFFFFFFFL);
	}

	private static Regions regions(ServerLevel level) {
		return level.getDataStorage().computeIfAbsent(Regions.TYPE);
	}

	/** When each region last spawned a Legendary, per dimension. */
	private static final class Regions extends SavedData {
		private record Entry(long region, long time) {
			static final Codec<Entry> CODEC = RecordCodecBuilder.create(instance -> instance.group(
					Codec.LONG.fieldOf("region").forGetter(Entry::region),
					Codec.LONG.fieldOf("time").forGetter(Entry::time)
			).apply(instance, Entry::new));
		}

		private static final Codec<Regions> CODEC = Entry.CODEC.listOf().optionalFieldOf("regions", List.of())
				.xmap(Regions::new, Regions::entries).codec();
		// datafixers only touch the fields they know; this file has none of command storage's
		static final SavedDataType<Regions> TYPE = new SavedDataType<>(Primordial.id("legendary_regions"), Regions::new, CODEC,
				DataFixTypes.SAVED_DATA_COMMAND_STORAGE);

		private final Long2LongOpenHashMap last = new Long2LongOpenHashMap();

		Regions() {
		}

		private Regions(List<Entry> entries) {
			entries.forEach(entry -> last.put(entry.region(), entry.time()));
		}

		private List<Entry> entries() {
			return last.long2LongEntrySet().stream().map(entry -> new Entry(entry.getLongKey(), entry.getLongValue())).toList();
		}

		boolean ready(long region, long now, long cooldown) {
			return !last.containsKey(region) || now - last.get(region) >= cooldown;
		}

		void claim(long region, long now) {
			last.put(region, now);
			setDirty();
		}
	}
}
