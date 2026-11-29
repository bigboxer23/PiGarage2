package com.bigboxer23.garage.util;

import static org.junit.jupiter.api.Assertions.*;

import com.pi4j.io.gpio.RaspiPin;
import org.junit.jupiter.api.Test;

public class GPIOUtilsTest {
	@Test
	public void mapsWiringPiNumbersToPins() {
		for (int i = 0; i <= 20; i++) {
			assertEquals(i, GPIOUtils.getPin(i).getAddress(), "pin " + i);
			assertEquals(String.format("GPIO %d", i), GPIOUtils.getPin(i).getName());
		}
	}

	@Test
	public void outOfRangeFallsBackToGpio2() {
		assertEquals(RaspiPin.GPIO_02, GPIOUtils.getPin(-1));
		assertEquals(RaspiPin.GPIO_02, GPIOUtils.getPin(21));
	}
}
