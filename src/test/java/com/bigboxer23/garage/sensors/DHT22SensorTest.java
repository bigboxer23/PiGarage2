package com.bigboxer23.garage.sensors;

import static org.junit.jupiter.api.Assertions.*;

import com.bigboxer23.garage.TestClock;
import java.io.IOException;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Deque;
import java.util.List;
import org.junit.jupiter.api.Test;

public class DHT22SensorTest {
	/** What the Adafruit_DHT driver prints on a good read */
	private static final String GOOD = "Temp =  21.5 *C, Hum = 45.2 %\n";

	private static final String GOOD_2 = "Temp =  30.0 *C, Hum = 60.0 %\n";

	private static final String READ_COMMAND = "Adafruit_DHT 22 10";

	private static final String KILL_COMMAND = "sudo killall -9 Adafruit_DHT";

	private final TestClock clock = new TestClock(1_700_000_000_000L);

	private final FakeRunner runner = new FakeRunner();

	private final DHT22Sensor sensor = new DHT22Sensor(10, clock, runner, 0);

	@Test
	public void noReadingYetReturnsMinValue() {
		assertEquals(Float.MIN_VALUE, sensor.getTemperature());
		assertEquals(Float.MIN_VALUE, sensor.getHumidity());
	}

	@Test
	public void goodReadingParsedAndConvertedToFahrenheit() {
		runner.outputs.add(GOOD);
		sensor.checkForUpdates();
		assertEquals(70.7f, sensor.getTemperature(), 0.001);
		assertEquals(45.2f, sensor.getHumidity(), 0.001);
		assertEquals(Arrays.asList(READ_COMMAND), runner.commands);
	}

	@Test
	public void badReadingRetried() {
		runner.outputs.add("Failed to get reading. Try again!");
		runner.outputs.add(GOOD);
		sensor.checkForUpdates();
		assertEquals(70.7f, sensor.getTemperature(), 0.001);
		assertEquals(2, runner.commands.size());
	}

	@Test
	public void givesUpAfterTenBadReadingsAndKeepsLastValue() {
		runner.outputs.add(GOOD);
		sensor.checkForUpdates();
		for (int i = 0; i < 20; i++) {
			runner.outputs.add("Failed to get reading. Try again!");
		}
		sensor.checkForUpdates();
		assertEquals(11, runner.commands.size());
		assertEquals(70.7f, sensor.getTemperature(), 0.001);
	}

	@Test
	public void readingWithoutHumidityIgnored() {
		runner.outputs.add(GOOD);
		sensor.checkForUpdates();
		runner.outputs.add("Temp =  30.0 *C, Hum = ");
		sensor.checkForUpdates();
		assertEquals(70.7f, sensor.getTemperature(), 0.001);
	}

	@Test
	public void driverFailureKeepsLastValue() {
		runner.outputs.add(GOOD);
		sensor.checkForUpdates();
		runner.failRead = true;
		assertDoesNotThrow(sensor::checkForUpdates);
		assertEquals(70.7f, sensor.getTemperature(), 0.001);
	}

	@Test
	public void newerReadingReplacesOlder() {
		runner.outputs.add(GOOD);
		sensor.checkForUpdates();
		runner.outputs.add(GOOD_2);
		sensor.checkForUpdates();
		assertEquals(86f, sensor.getTemperature(), 0.001);
		assertEquals(60f, sensor.getHumidity(), 0.001);
	}

	@Test
	public void hungDriverKilledAfterFiveMinutesWithoutGoodRead() {
		clock.advance(300_000);
		sensor.getTemperature();
		assertFalse(runner.commands.contains(KILL_COMMAND), "not hung at exactly 5 minutes");

		clock.advance(1);
		sensor.getTemperature();
		assertEquals(Arrays.asList(KILL_COMMAND), runner.commands);

		// killing resets the timer, no repeat kill right away
		sensor.getTemperature();
		assertEquals(1, runner.commands.size());
	}

	@Test
	public void goodReadResetsHungTimer() {
		clock.advance(200_000);
		runner.outputs.add(GOOD);
		sensor.checkForUpdates();
		clock.advance(200_000);
		sensor.getTemperature();
		assertFalse(runner.commands.contains(KILL_COMMAND));
	}

	@Test
	public void killFailureDoesNotThrow() {
		runner.failKill = true;
		clock.advance(300_001);
		assertDoesNotThrow(sensor::getTemperature);
	}

	private static class FakeRunner implements DHT22Sensor.ProcessRunner {
		final Deque<String> outputs = new ArrayDeque<>();

		final List<String> commands = new ArrayList<>();

		boolean failRead;

		boolean failKill;

		@Override
		public String readOutput(String command) throws Exception {
			commands.add(command);
			if (failRead) {
				throw new IOException("Adafruit_DHT not found");
			}
			return outputs.isEmpty() ? "" : outputs.removeFirst();
		}

		@Override
		public int waitFor(String command) throws Exception {
			commands.add(command);
			if (failKill) {
				throw new IOException("sudo not found");
			}
			return 0;
		}
	}
}
