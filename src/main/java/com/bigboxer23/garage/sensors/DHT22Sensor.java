package com.bigboxer23.garage.sensors;

import java.nio.charset.Charset;
import java.time.Clock;
import lombok.extern.slf4j.Slf4j;
import org.apache.commons.io.IOUtils;

/** Wrapper around the adafruit driver to return temp and humidity from a DHT22 Sensor */
@Slf4j
public class DHT22Sensor {

	private static final String kTemp = "Temp =";
	private static final String kHumidity = "Hum =";
	private static final long kPollingInterval = 60000;

	/** Runs the external sensor driver and kill commands */
	interface ProcessRunner {
		/** Run the command and return its stdout */
		String readOutput(String command) throws Exception;

		/** Run the command and return its exit code */
		int waitFor(String command) throws Exception;
	}

	private static final ProcessRunner kRuntimeRunner = new ProcessRunner() {
		@Override
		public String readOutput(String command) throws Exception {
			Process aProcess = Runtime.getRuntime().exec(command);
			return IOUtils.toString(aProcess.getInputStream(), Charset.defaultCharset());
		}

		@Override
		public int waitFor(String command) throws Exception {
			return Runtime.getRuntime().exec(command).waitFor();
		}
	};

	private final int myPin;
	private String myLastValue;

	private long myLastUpdate;

	private final Clock clock;

	private final ProcessRunner runner;

	/** Wait between reads when the sensor returns a bad result */
	private final long retryDelayMs;

	/**
	 * @param thePin the GPIO pin number to use
	 */
	public DHT22Sensor(int thePin) {
		this(thePin, Clock.systemUTC(), kRuntimeRunner, 1000);
	}

	DHT22Sensor(int thePin, Clock clock, ProcessRunner runner, long retryDelayMs) {
		myPin = thePin;
		this.clock = clock;
		this.runner = runner;
		this.retryDelayMs = retryDelayMs;
		myLastUpdate = clock.millis();
	}

	public float getHumidity() {
		return parseHumidity(myLastValue);
	}

	public void checkForUpdates() {
		String aValues = readValues();
		log.debug("Values read: " + aValues);
		if (aValues != null && aValues.indexOf('%') > 0) {
			log.debug("Updating values.");
			myLastValue = aValues;
		}
	}

	public synchronized float getTemperature() {
		if (isProcessHung()) {
			killHungAdafruit_DHTProcess();
		}
		return parseTemperature(myLastValue);
	}

	private float parseTemperature(String theValue) {
		if (theValue == null) {
			return Float.MIN_VALUE;
		}
		float aCelsius =
				Float.parseFloat(theValue.substring(theValue.indexOf(kTemp) + kTemp.length(), theValue.indexOf('*')));
		return (aCelsius * 1.8000f) + 32.00f;
	}

	private float parseHumidity(String theValue) {
		if (theValue == null) {
			return Float.MIN_VALUE;
		}
		return Float.parseFloat(
				theValue.substring(theValue.indexOf(kHumidity) + kHumidity.length(), theValue.indexOf('%')));
	}

	private String readValues() {
		try {
			for (int ai = 0; ai < 10; ai++) {
				log.debug("Reading value from sensor");
				String aResult = runner.readOutput(String.format("Adafruit_DHT 22 %d", myPin));
				log.debug("done reading value from sensor...");
				if (aResult.contains("Temp")) {
					myLastUpdate = clock.millis();
					return aResult;
				}
				log.debug("Bad result from sensor " + aResult);
				Thread.sleep(retryDelayMs);
			}
			return null;
		} catch (Exception theException) {
			log.error(String.format("Could not read the DHT22 sensor at pin %d", myPin), theException);
			return null;
		}
	}

	/**
	 * If process hasn't updated in > 5min, kill it, try again
	 *
	 * @return
	 */
	private boolean isProcessHung() {
		return myLastUpdate < clock.millis() - (300000); // 5 * 60 * 1000, 5min
	}

	private void killHungAdafruit_DHTProcess() {
		try {
			log.debug("Killing hung process, last update " + myLastUpdate);
			int aProcessResult = runner.waitFor("sudo killall -9 Adafruit_DHT");
			log.info(aProcessResult + " Sensor process is hung, killing process. Last update " + myLastUpdate);
			myLastUpdate = clock.millis();
		} catch (Exception theE) {
			log.error("killHungAdafruit_DHTProcess", theE);
		}
	}
}
