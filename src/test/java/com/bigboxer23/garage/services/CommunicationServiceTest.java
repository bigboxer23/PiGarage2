package com.bigboxer23.garage.services;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

import java.io.IOException;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.test.util.ReflectionTestUtils;

public class CommunicationServiceTest {
	private static final String OPEN = "http://hub/open";

	private static final String CLOSE = "http://hub/close";

	private static final String NOTIFY = "http://hub/notify";

	private static final String MOTION = "http://hub/motion";

	private static final String HOUSE = "http://hub/house";

	private static final String WARNING = "http://hub/warning";

	private final List<String> requested = new ArrayList<>();

	private final GarageDoorStatusService status = mock(GarageDoorStatusService.class);

	private CommunicationService service;

	@BeforeEach
	public void setUp() {
		service = new CommunicationService(requested::add);
		service.setStatusService(status);
		setUrls(OPEN, CLOSE, NOTIFY, MOTION, HOUSE, WARNING);
	}

	/** The url fields are normally filled in by Spring's @Value */
	private void setUrls(String open, String close, String notify, String motion, String house, String warning) {
		ReflectionTestUtils.setField(service, "kOpenUrl", open);
		ReflectionTestUtils.setField(service, "kCloseUrl", close);
		ReflectionTestUtils.setField(service, "kNotificationUrl", notify);
		ReflectionTestUtils.setField(service, "kMotionUrl", motion);
		ReflectionTestUtils.setField(service, "kHouseDoorUrl", house);
		ReflectionTestUtils.setField(service, "kGarageCloseWarningUrl", warning);
	}

	@Test
	public void garageDoorOpenedNotifiesWhenHouseDoorNotRecentlyUsed() {
		when(status.isHouseDoorRecentlyOpened()).thenReturn(false);
		service.garageDoorOpened();
		assertEquals(Arrays.asList(NOTIFY, OPEN), requested);
	}

	@Test
	public void garageDoorOpenedSkipsNotificationWhenHouseDoorRecentlyUsed() {
		when(status.isHouseDoorRecentlyOpened()).thenReturn(true);
		service.garageDoorOpened();
		assertEquals(Collections.singletonList(OPEN), requested);
	}

	@Test
	public void eachEventCallsItsUrl() {
		service.garageDoorClosed();
		service.garageDoorClosing();
		service.motionDetected();
		service.houseDoorOpened();
		assertEquals(Arrays.asList(CLOSE, WARNING, MOTION, HOUSE), requested);
	}

	@Test
	public void blankOrMissingUrlsAreSkipped() {
		setUrls(null, "", null, "", null, "");
		when(status.isHouseDoorRecentlyOpened()).thenReturn(false);
		service.garageDoorOpened();
		service.garageDoorClosed();
		service.garageDoorClosing();
		service.motionDetected();
		service.houseDoorOpened();
		assertTrue(requested.isEmpty());
	}

	@Test
	public void ioExceptionIsLoggedNotThrown() {
		List<String> attempted = new ArrayList<>();
		CommunicationService failing = new CommunicationService(url -> {
			attempted.add(url);
			throw new IOException("hub is down");
		});
		failing.setStatusService(status);
		ReflectionTestUtils.setField(failing, "kOpenUrl", OPEN);
		ReflectionTestUtils.setField(failing, "kNotificationUrl", NOTIFY);
		when(status.isHouseDoorRecentlyOpened()).thenReturn(false);
		assertDoesNotThrow(failing::garageDoorOpened);
		// a failure on the first url doesn't stop the second
		assertEquals(Arrays.asList(NOTIFY, OPEN), attempted);
	}
}
