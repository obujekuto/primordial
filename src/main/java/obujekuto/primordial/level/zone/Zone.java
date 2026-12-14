package obujekuto.primordial.level.zone;

/**
 * A zone: a patch of one biome (or one distance band of a big patch) with its level range.
 * {@code id} is the packed position of its first chunk, so rebuilding the cache gives the same ids.
 * {@code size} is its chunk count, used when small patches pick the largest neighbouring zone.
 */
public record Zone(long id, String biome, int minLevel, int maxLevel, int size) {
}
