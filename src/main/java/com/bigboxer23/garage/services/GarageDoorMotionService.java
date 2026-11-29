package com.bigboxer23.garage.services;

import com.bigboxer23.garage.util.GPIOUtils;
import com.bigboxer23.garage.util.GpioPinDigitalFactory;
import com.bigboxer23.garage.util.GpioPinDigitalInputFacade;
import com.bigboxer23.garage.util.MotionFilter;
import com.pi4j.io.gpio.*;
import java.time.Clock;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;

/**
 * Panasonic EKMC1601112 PIR sensor wired up to WiringPi 3 (pin 15), 3.3v (pin 17, shared with the
 * DHT22), grd (pin 14). It must be powered from 3.3v since its output swings to its supply voltage.
 * A rising edge means motion, which tells the status service to reset its auto close timer (we're
 * actively in the garage working on something).
 *
 * <p>The previous sensor (DYP-ME003) sometimes got stuck oscillating (a flaky connection or supply
 * noise makes it retrigger itself every few seconds). That would keep the door from ever auto
 * closing, so {@link MotionFilter} detects it and suppresses motion until the sensor calms down.
 */
@Slf4j
@Component
public class GarageDoorMotionService extends BaseService {
	/** Ignore repeat motion within this long of the last accepted motion */
	private static final long kDebounce = Long.getLong("motion.debounce", 5 * 1000);

	/** Window and edge count used to decide the sensor is stuck oscillating */
	private static final long kFaultWindow = Long.getLong("motion.fault.window", 10 * 60 * 1000);

	private static final int kFaultEdges = Integer.getInteger("motion.fault.edges", 120);

	/** Hardware level debounce to filter electrical chatter on the line */
	private static final int kPinDebounceMs = 50;

	private final GpioPinDigitalInputFacade statusPin;

	private final MotionFilter filter;

	private final Clock clock;

	private boolean reportedFaulty = false;

	public GarageDoorMotionService() {
		this(
				GpioPinDigitalFactory.getInstance(),
				Clock.systemUTC(),
				new MotionFilter(kDebounce, kFaultWindow, kFaultEdges));
	}

	GarageDoorMotionService(GpioPinDigitalFactory gpioFactory, Clock clock, MotionFilter filter) {
		this.clock = clock;
		this.filter = filter;
		statusPin = gpioFactory.provisionDigitalInputPin(
				GPIOUtils.getPin(Integer.getInteger("GPIO.motion.pin", 3)), PinPullResistance.PULL_DOWN);
		statusPin.setDebounce(kPinDebounceMs);
		statusPin.addListener(theEvent -> {
			if (theEvent.getState() != PinState.HIGH) {
				return;
			}
			onMotionEdge(clock.millis());
		});
	}

	private void onMotionEdge(long now) {
		MotionFilter.Result result = filter.onRisingEdge(now);
		if (result == MotionFilter.Result.SUPPRESSED) {
			if (!reportedFaulty) {
				reportedFaulty = true;
				log.warn("Motion sensor appears stuck (>= "
						+ kFaultEdges
						+ " triggers in "
						+ (kFaultWindow / 1000)
						+ "s), ignoring motion until it settles. Check sensor wiring.");
			}
			return;
		}
		if (reportedFaulty) {
			reportedFaulty = false;
			log.warn("Motion sensor has settled, resuming motion detection.");
		}
		if (result == MotionFilter.Result.DEBOUNCED) {
			log.debug("Motion detected, within debounce time, ignoring.");
			return;
		}
		log.info("Motion detected.");
		myStatusService.resetGarageDoorOpenTime();
		myCommunicationService.motionDetected();
	}

	public boolean isMotionDetected() {
		return statusPin.isHigh() && !filter.isFaulty();
	}
}
