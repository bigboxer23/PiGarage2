package com.bigboxer23.garage.services;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

import com.bigboxer23.garage.util.GpioPinDigitalFactory;
import com.bigboxer23.garage.util.GpioPinDigitalOutputFacade;
import com.pi4j.io.gpio.Pin;
import com.pi4j.io.gpio.PinState;
import com.pi4j.io.gpio.RaspiPin;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

public class GarageDoorActionServiceTest {
	/** Everything that happened, in order, across the relay pin and the status service */
	private final List<String> calls = new ArrayList<>();

	private final GpioPinDigitalOutputFacade relay = new GpioPinDigitalOutputFacade() {
		@Override
		public void low() {
			calls.add("relay low");
			super.low();
		}

		@Override
		public void high() {
			calls.add("relay high");
			super.high();
		}
	};

	private final GarageDoorStatusService status = mock(GarageDoorStatusService.class);

	private Pin provisionedPin;

	private PinState provisionedState;

	private GarageDoorActionService service;

	@BeforeEach
	public void setUp() {
		GpioPinDigitalFactory gpio = new GpioPinDigitalFactory() {
			@Override
			public GpioPinDigitalOutputFacade provisionDigitalOutputPin(Pin pin, PinState defaultState) {
				provisionedPin = pin;
				provisionedState = defaultState;
				return relay;
			}
		};
		service = new GarageDoorActionService(gpio, 0);
		service.setStatusService(status);
		doAnswer(invocation -> calls.add("changingState")).when(status).changingState();
	}

	@Test
	public void relayProvisionedOnDefaultPinIdleHigh() {
		assertEquals(RaspiPin.GPIO_07, provisionedPin);
		assertEquals(PinState.HIGH, provisionedState);
	}

	@Test
	public void openDoorWhenClosedPressesRelay() {
		when(status.isGarageDoorOpen()).thenReturn(false);
		service.openDoor();
		assertEquals(Arrays.asList("changingState", "relay low", "relay high"), calls);
		assertTrue(relay.isHigh(), "relay must be released after the press");
	}

	@Test
	public void openDoorWhenAlreadyOpenDoesNothing() {
		when(status.isGarageDoorOpen()).thenReturn(true);
		service.openDoor();
		assertTrue(calls.isEmpty());
		verify(status, never()).changingState();
	}

	@Test
	public void closeDoorWhenOpenPressesRelay() {
		when(status.isGarageDoorOpen()).thenReturn(true);
		service.closeDoor();
		assertEquals(Arrays.asList("changingState", "relay low", "relay high"), calls);
		assertTrue(relay.isHigh(), "relay must be released after the press");
	}

	@Test
	public void closeDoorWhenAlreadyClosedDoesNothing() {
		when(status.isGarageDoorOpen()).thenReturn(false);
		service.closeDoor();
		assertTrue(calls.isEmpty());
		verify(status, never()).changingState();
	}

	@Test
	public void relayHeldForTriggerDelay() {
		List<Long> times = new ArrayList<>();
		GpioPinDigitalOutputFacade timedRelay = new GpioPinDigitalOutputFacade() {
			@Override
			public void low() {
				times.add(System.nanoTime());
			}

			@Override
			public void high() {
				times.add(System.nanoTime());
			}
		};
		GarageDoorActionService slow = new GarageDoorActionService(
				new GpioPinDigitalFactory() {
					@Override
					public GpioPinDigitalOutputFacade provisionDigitalOutputPin(Pin pin, PinState defaultState) {
						return timedRelay;
					}
				},
				50);
		slow.setStatusService(status);
		when(status.isGarageDoorOpen()).thenReturn(false);
		slow.openDoor();
		assertEquals(2, times.size());
		assertTrue(times.get(1) - times.get(0) >= 50_000_000L, "relay released before the trigger delay");
	}
}
