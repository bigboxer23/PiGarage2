package com.bigboxer23.garage;

import static org.junit.jupiter.api.Assertions.*;

import org.junit.jupiter.api.Test;

public class GarageDataTest {
	@Test
	public void constructorStoresValuesWithStringStatusAndLevel() {
		GarageData data = new GarageData(70.5f, 45.25f, true, 1234, 1111, 2222);
		assertEquals(70.5f, data.getTemperature());
		assertEquals(45.25f, data.getHumidity());
		assertEquals("true", data.getStatus());
		assertEquals(1234, data.getAutoClose());
		assertEquals("1111", data.getLevel());
		assertEquals(2222, data.getHistoricOpenTime());

		assertEquals("false", new GarageData(0, 0, false, 0, 0, 0).getStatus());
	}
}
