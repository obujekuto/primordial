package obujekuto.primordial.rarity;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.Arrays;
import obujekuto.primordial.temperature.WetnessState;
import org.junit.jupiter.api.Test;

class RarityColorTest {
	@Test
	void raritiesUseVanillaColorsAndOrangeLegendary() {
		assertArrayEquals(new int[] {0xFFFFFF, 0xFFFF55, 0x55FFFF, 0xFF55FF, 0xFFAA00},
				Arrays.stream(Rarity.values()).mapToInt(Rarity::rgb).toArray());
	}

	@Test
	void wetnessGetsDarkerButStaysReadable() {
		WetnessState[] states = WetnessState.values();
		for (int i = 1; i < states.length; i++) {
			assertTrue(brightness(states[i].color()) < brightness(states[i - 1].color()), states[i] + " darker than " + states[i - 1]);
		}
		assertTrue(brightness(WetnessState.DRENCHED.color()) > 0x60, "Drenched readable on the dark sidebar");
	}

	/** Mean of the red and green channels, which is what drops as the blue gets deeper. */
	private static int brightness(int rgb) {
		return ((rgb >> 16 & 0xFF) + (rgb >> 8 & 0xFF)) / 2;
	}
}
