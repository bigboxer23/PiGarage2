package com.bigboxer23.garage.services;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

import java.io.IOException;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;
import okhttp3.MediaType;
import okhttp3.Protocol;
import okhttp3.Request;
import okhttp3.Response;
import okhttp3.ResponseBody;
import okio.Buffer;
import okio.BufferedSource;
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
		service = new CommunicationService(url -> {
			requested.add(url);
			return response(url, new TrackingBody());
		});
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
	public void responseIsClosed() {
		List<TrackingBody> bodies = new ArrayList<>();
		CommunicationService closing = new CommunicationService(url -> {
			TrackingBody body = new TrackingBody();
			bodies.add(body);
			return response(url, body);
		});
		ReflectionTestUtils.setField(closing, "kMotionUrl", MOTION);
		closing.motionDetected();
		assertEquals(1, bodies.size());
		assertTrue(bodies.get(0).closed, "response left open, leaks the connection");
	}

	@Test
	public void unexpectedExceptionIsLoggedNotThrown() {
		// e.g. OkHttp rejecting a malformed url, must not escape into the scheduler or pin
		// listeners
		CommunicationService failing = new CommunicationService(url -> {
			throw new IllegalArgumentException("Expected URL scheme 'http' or 'https'");
		});
		ReflectionTestUtils.setField(failing, "kGarageCloseWarningUrl", "not a url");
		assertDoesNotThrow(failing::garageDoorClosing);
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

	private static Response response(String url, ResponseBody body) {
		return new Response.Builder()
				.request(new Request.Builder().url(url).build())
				.protocol(Protocol.HTTP_1_1)
				.code(200)
				.message("OK")
				.body(body)
				.build();
	}

	private static class TrackingBody extends ResponseBody {
		boolean closed;

		private final Buffer source = new Buffer().writeUtf8("ok");

		@Override
		public MediaType contentType() {
			return null;
		}

		@Override
		public long contentLength() {
			return 2;
		}

		@Override
		public BufferedSource source() {
			return source;
		}

		@Override
		public void close() {
			closed = true;
			super.close();
		}
	}
}
