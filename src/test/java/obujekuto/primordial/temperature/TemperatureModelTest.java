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
		assertEquals(15, TemperatureModel.biome(0.8f, config), 1e-9, "plains are comfortable");
		assertEquals(-40, TemperatureModel.biome(0.0f, config), 1e-6, "snowy plains");
		assertEquals(-67.5, TemperatureModel.biome(-0.7f, config), 1e-6, "frozen peaks stop at half again past snowy");
		assertEquals(35, TemperatureModel.biome(2.0f, config), 1e-6, "desert");
		assertEquals(15 - 55 * 0.3 / 0.8, TemperatureModel.biome(0.5f, config), 1e-6, "the End's 0.5");
	}

	@Test
	void insulationAndBodyChange() {
		assertEquals(-20, TemperatureModel.feelsLike(-30, 10, 0, 15, 0.2), 1e-9, "each warm point keeps 1 °C of cold out");
		assertEquals(15, TemperatureModel.feelsLike(-30, 60, 0, 15, 0.2), 1e-9, "but never past comfortable");
		assertEquals(-30, TemperatureModel.feelsLike(-30, 0, 50, 15, 0.2), 1e-9, "a heat shield doesn't help in the cold");
		assertEquals(-37.5, TemperatureModel.feelsLike(-30, -7.5, 0, 15, 0.2), 1e-9, "drenched clothes make it colder");
		assertEquals(25, TemperatureModel.feelsLike(40, 0, 15, 15, 0.2), 1e-9, "each shield point keeps 1 °C of heat out");
		assertEquals(15, TemperatureModel.feelsLike(40, 0, 50, 15, 0.2), 1e-9, "but never below comfortable");
		assertEquals(50, TemperatureModel.feelsLike(40, 50, 0, 15, 0.2), 1e-9, "warm clothes trap 0.2 °C of heat a point");
		assertEquals(14, TemperatureModel.step(15, -5, 1), 1e-9, "5% of the gap per second");
	}

	@Test
	void statesFromTheSheet(@TempDir Path dir) throws IOException {
		TemperatureConfig config = ConfigLoader.load(dir).temperature();
		assertEquals(TemperatureState.COMFORTABLE, TemperatureState.of(15, config));
		assertEquals(TemperatureState.COLD, TemperatureState.of(0, config));
		assertEquals(TemperatureState.FREEZING, TemperatureState.of(-20, config));
		assertEquals(TemperatureState.WARM, TemperatureState.of(28, config));
		assertEquals(TemperatureState.HOT, TemperatureState.of(35, config));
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
		assertEquals(0.8, WetnessState.DAMP.insulationMultiplier(config), 1e-9);
	}
}
