package com.bigboxer23.garage.services;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

import ch.qos.logback.classic.Level;
import ch.qos.logback.classic.Logger;
import ch.qos.logback.classic.spi.ILoggingEvent;
import ch.qos.logback.core.read.ListAppender;
import com.bigboxer23.garage.TestClock;
import com.bigboxer23.garage.util.GpioPinDigitalFactory;
import com.bigboxer23.garage.util.GpioPinDigitalInputFacade;
import com.bigboxer23.garage.util.MotionFilter;
import com.pi4j.io.gpio.Pin;
import com.pi4j.io.gpio.PinPullResistance;
import com.pi4j.io.gpio.PinState;
import com.pi4j.io.gpio.RaspiPin;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.slf4j.LoggerFactory;

public class GarageDoorMotionServiceTest {
	private static final long DEBOUNCE = 5_000;

	private static final long WINDOW = 100_000;

	/** Small threshold so a stuck sensor is quick to simulate */
	private static final int MAX_EDGES = 4;

	private final TestClock clock = new TestClock(1_700_000_000_000L);

	private final GpioPinDigitalInputFacade motionPin = new GpioPinDigitalInputFacade();

	private final GarageDoorStatusService status = mock(GarageDoorStatusService.class);

	private final CommunicationService communication = mock(CommunicationService.class);

	private final ListAppender<ILoggingEvent> logs = new ListAppender<>();

	private final Logger logger = (Logger) LoggerFactory.getLogger(GarageDoorMotionService.class);

	private Pin provisionedPin;

	private GarageDoorMotionService service;

	@BeforeEach
	public void setUp() {
		logs.start();
		logger.addAppender(logs);
		GpioPinDigitalFactory gpio = new GpioPinDigitalFactory() {
			@Override
			public GpioPinDigitalInputFacade provisionDigitalInputPin(Pin pin, PinPullResistance resistance) {
				provisionedPin = pin;
				return motionPin;
			}
		};
		service = new GarageDoorMotionService(gpio, clock, new MotionFilter(DEBOUNCE, WINDOW, MAX_EDGES));
		service.setStatusService(status);
		service.setCommunicationService(communication);
	}

	@AfterEach
	public void tearDown() {
		logger.detachAppender(logs);
	}

	private void motion() {
		motionPin.simulate(PinState.HIGH);
		motionPin.simulate(PinState.LOW);
	}

	private void assertMotionHandled(int times) {
		verify(status, times(times)).resetGarageDoorOpenTime();
		verify(communication, times(times)).motionDetected();
	}

	private long warnings(String containing) {
		return logs.list.stream()
				.filter(e ->
						e.getLevel() == Level.WARN && e.getFormattedMessage().contains(containing))
				.count();
	}

	@Test
	public void provisionsDefaultPin() {
		assertEquals(RaspiPin.GPIO_03, provisionedPin);
	}

	@Test
	public void motionResetsTimerAndNotifies() {
		motion();
		assertMotionHandled(1);
	}

	@Test
	public void fallingEdgeIgnored() {
		motionPin.simulate(PinState.LOW);
		verifyNoInteractions(status, communication);
	}

	@Test
	public void repeatMotionWithinDebounceIgnored() {
		motion();
		clock.advance(DEBOUNCE - 1);
		motion();
		assertMotionHandled(1);
		clock.advance(1);
		motion();
		assertMotionHandled(2);
	}

	@Test
	public void stuckSensorSuppressedAndWarnedOnceThenRecovers() {
		// MAX_EDGES rising edges inside the window trips the fault, the first is real motion
		for (int i = 0; i < MAX_EDGES; i++) {
			motion();
			clock.advance(1_000);
		}
		assertMotionHandled(1);
		assertEquals(1, warnings("appears stuck"));

		// keeps oscillating, still suppressed, no repeat warning
		for (int i = 0; i < 10; i++) {
			motion();
			clock.advance(1_000);
		}
		assertMotionHandled(1);
		assertEquals(1, warnings("appears stuck"));
		assertEquals(0, warnings("has settled"));

		// sensor goes quiet long enough to drain the window, next motion is real
		clock.advance(WINDOW + 1);
		motion();
		assertMotionHandled(2);
		assertEquals(1, warnings("has settled"));

		motion();
		assertEquals(1, warnings("has settled"));
	}

	@Test
	public void isMotionDetectedFollowsPin() {
		assertFalse(service.isMotionDetected());
		motionPin.setHigh(true);
		assertTrue(service.isMotionDetected());
	}

	@Test
	public void isMotionDetectedFalseWhileSensorStuck() {
		for (int i = 0; i < MAX_EDGES; i++) {
			motion();
		}
		motionPin.setHigh(true);
		assertFalse(service.isMotionDetected());
	}
}
