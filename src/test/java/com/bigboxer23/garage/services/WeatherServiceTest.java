package com.bigboxer23.garage.services;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

import com.bigboxer23.garage.sensors.DHT22Sensor;
import org.junit.jupiter.api.Test;

public class WeatherServiceTest {
	private final DHT22Sensor sensor = mock(DHT22Sensor.class);

	private final WeatherService service = new WeatherService(sensor);

	@Test
	public void unsetUntilFirstRefresh() {
		assertEquals(-1, service.getTemperature());
		assertEquals(-1, service.getHumidity());
		verifyNoInteractions(sensor);
	}

	@Test
	public void refreshCachesSensorValues() {
		when(sensor.getTemperature()).thenReturn(70.7f);
		when(sensor.getHumidity()).thenReturn(45.2f);
		service.refreshInformation();
		assertEquals(70.7f, service.getTemperature());
		assertEquals(45.2f, service.getHumidity());

		// reads come from the cache, not the sensor
		service.getTemperature();
		service.getHumidity();
		verify(sensor, times(1)).getTemperature();
		verify(sensor, times(1)).getHumidity();
	}

	@Test
	public void queryAsksSensorToRead() {
		service.queryFromSensor();
		verify(sensor).checkForUpdates();
	}
}
