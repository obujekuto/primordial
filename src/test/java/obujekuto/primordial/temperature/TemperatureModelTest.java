package obujekuto.primordial.temperature;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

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
	}

	@Test
	void insulationInTheCold(@TempDir Path dir) throws IOException {
		TemperatureConfig config = ConfigLoader.load(dir).temperature();
		assertEquals(-20, TemperatureModel.feelsLike(-30, 10, 0, config), 1e-9, "each point keeps 1 °C of cold out");
		assertEquals(15, TemperatureModel.feelsLike(-30, 60, 0, config), 1e-9, "but never past comfortable");
		assertEquals(-30, TemperatureModel.feelsLike(-30, -5, 0, config), 1e-9, "negative points don't make the cold worse");
		assertEquals(-28, TemperatureModel.feelsLike(-30, 10, -8, config), 1e-9, "drenched chill comes on top");
	}

	@Test
	void heatTrapRisesWithTheHeat(@TempDir Path dir) throws IOException {
		TemperatureConfig config = ConfigLoader.load(dir).temperature();
		assertEquals(25, TemperatureModel.feelsLike(25, 40, 0, config), 1e-9, "nothing trapped at 25 °C");
		assertEquals(32.5 + 40 * 0.4 * 0.5, TemperatureModel.feelsLike(32.5, 40, 0, config), 1e-9, "half way to 40 °C traps half");
		assertEquals(40 + 40 * 0.4, TemperatureModel.feelsLike(40, 40, 0, config), 1e-9, "full trap from 40 °C");
		assertEquals(45 + 40 * 0.4, TemperatureModel.feelsLike(45, 40, 0, config), 1e-9, "and no more past it");
		assertEquals(30, TemperatureModel.feelsLike(40, -10, 0, config), 1e-9, "Permeable keeps heat out");
		assertEquals(15, TemperatureModel.feelsLike(20, -10, 0, config), 1e-9, "down to comfortable");
		assertEquals(15, TemperatureModel.feelsLike(40, -40, 0, config), 1e-9, "however much Permeable is worn");
		assertEquals(10, TemperatureModel.feelsLike(10, -40, 0, config), 1e-9, "and mild weather gets no colder");
		assertEquals(32, TemperatureModel.feelsLike(40, 0, -8, config), 1e-9, "getting drenched cools you");
		assertEquals(14, TemperatureModel.step(15, -5, 1), 1e-9, "5% of the gap per second");
	}

	@Test
	void cavesGetMilderWithDepth(@TempDir Path dir) throws IOException {
		TemperatureConfig config = ConfigLoader.load(dir).temperature();
		assertEquals(0.25, TemperatureModel.shelterPull(64, config), 1e-9, "a roof");
		assertEquals(0.75, TemperatureModel.shelterPull(20, config), 1e-9, "half way down");
		assertEquals(1, TemperatureModel.shelterPull(0, config), 1e-9, "fully mild at Y 0");
		assertEquals(1, TemperatureModel.shelterPull(-60, config), 1e-9, "and below");
	}

	@Test
	void dryingTimesFromDrenched(@TempDir Path dir) throws IOException {
		TemperatureConfig config = ConfigLoader.load(dir).temperature();
		double toDry = 100 - config.dampAt();
		assertMinutes(20, 2, toDry / TemperatureModel.drying(0, 0, 20, config), "cold, no fire");
		assertMinutes(15, 2, toDry / TemperatureModel.drying(10, 0, 20, config), "temperate, no fire");
		assertMinutes(10, 2, toDry / TemperatureModel.drying(35, 0, 20, config), "warm, no fire");
		assertMinutes(2, 0.5, toDry / TemperatureModel.drying(0, 20, 20, config), "soul campfire");
		assertMinutes(2.5, 0.5, toDry / TemperatureModel.drying(0, 16, 20, config), "campfire");
		assertMinutes(5.5, 1, toDry / TemperatureModel.drying(0, 6, 20, config), "furnace");
	}

	@Test
	void wholeWetnessPointsKeepTheRate() {
		for (double rate : new double[]{-0.08, -0.78, 0.8, 1, 10}) {
			int total = 0;
			for (int i = 0; i < 1000; i++) {
				total += BodyTemperature.wholePoints(rate, (i + 0.5) / 1000);
			}
			assertEquals(rate * 1000, total, 1, "a thousand seconds at " + rate);
		}
	}

	private static void assertMinutes(double expected, double tolerance, double seconds, String what) {
		double minutes = seconds / 60;
		assertTrue(Math.abs(minutes - expected) <= tolerance, what + ": " + minutes + " min");
	}

	@Test
	void statesFromTheSheet(@TempDir Path dir) throws IOException {
		TemperatureConfig config = ConfigLoader.load(dir).temperature();
		assertEquals(TemperatureState.COMFORTABLE, TemperatureState.of(15, config));
		assertEquals(TemperatureState.COMFORTABLE, TemperatureState.of(29.9, config));
		assertEquals(TemperatureState.COLD, TemperatureState.of(0, config));
		assertEquals(TemperatureState.COLD, TemperatureState.of(-14.9, config));
		assertEquals(TemperatureState.WARM, TemperatureState.of(40, config), "a 40 °C place is fine without insulation");
		assertEquals(TemperatureState.FRIGID, TemperatureState.of(-15, config));
		assertEquals(TemperatureState.WARM, TemperatureState.of(30, config));
		assertEquals(TemperatureState.HOT, TemperatureState.of(41, config));
		assertEquals(TemperatureState.FRIGID, TemperatureState.of(-19.9, config));
		assertEquals(TemperatureState.FREEZING, TemperatureState.of(-20, config), "freeze damage starts at -20");
		assertEquals(TemperatureState.HOT, TemperatureState.of(44.9, config));
		assertEquals(TemperatureState.OVERHEATING, TemperatureState.of(45, config), "heat stroke starts at 45");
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
		assertEquals(0, WetnessState.DRENCHED.insulationMultiplier(config));
		assertEquals(-8, WetnessState.DRENCHED.chill(config));
	}
}
