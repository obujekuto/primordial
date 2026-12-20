package obujekuto.primordial.temperature;

/** A block that warms the air around it, from heat_sources.json: full warmth (°C) next to it, fading to nothing at its reach. */
public record HeatSource(double warmth, int reach) {
}
