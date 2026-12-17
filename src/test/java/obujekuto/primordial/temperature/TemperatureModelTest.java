package obujekuto.primordial.temperature;

import static org.junit.jupiter.api.Assertions.assertEquals;

import java.io.IOException;
import java.nio.file.Path;
import obujekuto.primordial.core.config.ConfigLoader;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class TemperatureModelTest {
	@Test
	void biomesFromVanillaTemperature(@TempDir Path dir) throws IOException {
		TemperatureConfig config = ConfigLoader.load(dir).temperature();
		assertEquals(0, TemperatureModel.biome(0.8f, config), 1e-9, "plains");
		assertEquals(-40, TemperatureModel.biome(0.0f, config), 1e-6, "snowy plains");
		assertEquals(-60, TemperatureModel.biome(-0.7f, config), 1e-6, "frozen peaks stop at half again");
		assertEquals(35, TemperatureModel.biome(2.0f, config), 1e-6, "desert");
		assertEquals(-15, TemperatureModel.biome(0.5f, config), 1e-6, "the End's 0.5");
	}

	@Test
	void insulationAndBodyChange() {
		assertEquals(14 / 24.0, TemperatureModel.insulation(14, 10), 1e-9, "full leather is 58%");
		assertEquals(0, TemperatureModel.insulation(0, 10));
		assertEquals(-14 / 24.0, TemperatureModel.insulation(-14, 10), 1e-9, "full netherite is a 58% heat shield");
		assertEquals(-40 * 0.5, TemperatureModel.target(-40, 0.5, 0, 60), 1e-9, "warmth keeps its share of the cold out");
		assertEquals(-40, TemperatureModel.target(-40, 0, 0.5, 60), 1e-9, "a heat shield doesn't help in the cold");
		assertEquals(-40 * 1.15, TemperatureModel.target(-40, -0.15, 0, 60), 1e-9, "drenched clothes make it colder");
		assertEquals(50 * 0.5, TemperatureModel.target(50, 0, 0.5, 60), 1e-9, "a heat shield keeps its share of the heat out");
		assertEquals(50 + 60 * 0.5, TemperatureModel.target(50, 0.5, 0, 60), 1e-9, "warmth traps heat");
		assertEquals(-2, TemperatureModel.step(0, -40, 0, 1), 1e-9, "5% of the gap per second bare");
		assertEquals(-1, TemperatureModel.step(0, -40, 0.5, 1), 1e-9, "cooling half as fast at 50% insulation");
		assertEquals(2, TemperatureModel.step(0, 40, 0.5, 1), 1e-9, "insulation never slows heating");
	}

	@Test
	void statesFromTheSheet(@TempDir Path dir) throws IOException {
		TemperatureConfig config = ConfigLoader.load(dir).temperature();
		assertEquals(TemperatureState.COMFORTABLE, TemperatureState.of(0, config));
		assertEquals(TemperatureState.CHILLY, TemperatureState.of(-20, config));
		assertEquals(TemperatureState.COLD, TemperatureState.of(-50, config));
		assertEquals(TemperatureState.FREEZING, TemperatureState.of(-80, config));
		assertEquals(TemperatureState.WARM, TemperatureState.of(20, config));
		assertEquals(TemperatureState.HOT, TemperatureState.of(50, config));
		assertEquals(TemperatureState.HEAT_STROKE, TemperatureState.of(75, config));
	}

	@Test
	void wetnessStatesFromTheSheet(@TempDir Path dir) throws IOException {
		TemperatureConfig config = ConfigLoader.load(dir).temperature();
		assertEquals(WetnessState.DRY, WetnessState.of(4, config));
		assertEquals(WetnessState.DAMP, WetnessState.of(18, config));
		assertEquals(WetnessState.WET, WetnessState.of(25, config));
		assertEquals(WetnessState.SOAKED, WetnessState.of(60, config));
		assertEquals(WetnessState.DRENCHED, WetnessState.of(100, config));
		assertEquals(0.5, WetnessState.WET.insulationMultiplier(config));
		assertEquals(0.8 * 0.4, TemperatureModel.insulation(10, 15) * WetnessState.DAMP.insulationMultiplier(config), 1e-9);
	}
}
