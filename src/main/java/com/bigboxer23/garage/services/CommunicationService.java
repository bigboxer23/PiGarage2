package com.bigboxer23.garage.services;

import com.bigboxer23.utils.http.OkHttpUtil;
import java.io.IOException;
import lombok.extern.slf4j.Slf4j;
import okhttp3.Response;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

/**
 * Service to communicate status changes back to a central hub. If hub url isn't defined, does
 * nothing.
 */
@Slf4j
@Component
public class CommunicationService extends BaseService {

	@Value("${GarageOpenUrl}")
	private String kOpenUrl;

	@Value("${GarageCloseUrl}")
	private String kCloseUrl;

	@Value("${GarageNotificationUrl}")
	private String kNotificationUrl;

	@Value("${GarageMotionUrl}")
	private String kMotionUrl;

	@Value("${GarageHouseDoorUrl}")
	private String kHouseDoorUrl;

	@Value("${GarageCloseWarningUrl}")
	private String kGarageCloseWarningUrl;

	/** Makes the GET request for a notification url, the caller closes the response */
	interface HttpCaller {
		Response get(String url) throws IOException;
	}

	private final HttpCaller httpCaller;

	public CommunicationService() {
		this(url -> OkHttpUtil.getSynchronous(url, null));
	}

	CommunicationService(HttpCaller httpCaller) {
		this.httpCaller = httpCaller;
	}

	public void garageDoorOpened() {
		log.info("Potentially Sending Notification " + myStatusService.isHouseDoorRecentlyOpened());
		// Don't trigger notification if house door was recently used, assuming someone inside the
		// house is opening it
		if (!myStatusService.isHouseDoorRecentlyOpened()) {
			doAction(kNotificationUrl);
		}
		doAction(kOpenUrl);
	}

	public void garageDoorClosing() {
		log.debug("garageDoorClosing");
		doAction(kGarageCloseWarningUrl);
	}

	public void garageDoorClosed() {
		doAction(kCloseUrl);
	}

	public void motionDetected() {
		log.debug("informing motion url");
		doAction(kMotionUrl);
	}

	public void houseDoorOpened() {
		log.info("House door opened");
		doAction(kHouseDoorUrl);
	}

	private void doAction(String theUrl) {
		if (theUrl == null || theUrl.length() == 0) {
			return;
		}
		// close the response so the connection goes back to the pool instead of leaking
		try (Response ignored = httpCaller.get(theUrl)) {
		} catch (IOException | RuntimeException e) {
			// RuntimeException: OkHttp rejects malformed urls with IllegalArgumentException, which
			// must not escape into the scheduler or GPIO listener threads
			log.warn("error doing action: " + theUrl, e);
		}
	}
}
