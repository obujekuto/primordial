package obujekuto.primordial;

import static org.junit.jupiter.api.Assertions.assertEquals;

import org.junit.jupiter.api.Test;

class PrimordialTest {
	@Test
	void idUsesModNamespace() {
		assertEquals("primordial:zone", Primordial.id("zone").toString());
	}
}
