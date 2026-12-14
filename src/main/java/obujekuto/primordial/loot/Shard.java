package obujekuto.primordial.loot;

import java.util.Locale;
import java.util.Optional;
import obujekuto.primordial.rarity.Rarity;

/** The three shards, by the gear rarity they work on. Their items are in {@link ShardItems}. */
public enum Shard {
	TIDES(Rarity.UNCOMMON, "Adds a modifier to Uncommon gear"),
	RESONANCE(Rarity.RARE, "Adds a modifier to Rare gear"),
	ECHOES(Rarity.EPIC, "Rerolls a modifier on Epic gear");

	private final Rarity usedOn;
	private final String effect;

	Shard(Rarity usedOn, String effect) {
		this.usedOn = usedOn;
		this.effect = effect;
	}

	public Rarity usedOn() {
		return usedOn;
	}

	/** The shard's lore line. */
	public String effect() {
		return effect;
	}

	public String id() {
		return name().toLowerCase(Locale.ROOT);
	}

	/** "Tides", as in "Shard of Tides". */
	public String title() {
		return name().charAt(0) + id().substring(1);
	}

	/** The shard whose tier matches an item rarity: Uncommon gear scraps into Tides, and so on. */
	public static Optional<Shard> forRarity(Rarity rarity) {
		for (Shard shard : values()) {
			if (shard.usedOn == rarity) {
				return Optional.of(shard);
			}
		}
		return Optional.empty();
	}

	public static Optional<Shard> byId(String id) {
		for (Shard shard : values()) {
			if (shard.id().equals(id)) {
				return Optional.of(shard);
			}
		}
		return Optional.empty();
	}
}
