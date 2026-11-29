package com.bigboxer23.garage.util;

import com.pi4j.io.gpio.GpioFactory;
import com.pi4j.io.gpio.GpioPinDigitalOutput;
import com.pi4j.io.gpio.Pin;
import com.pi4j.io.gpio.PinState;
import java.util.Optional;
import lombok.extern.slf4j.Slf4j;

/**
 * Wraps a GPIO output pin. When the GPIO library can't be loaded (not running on a pi), the pin
 * state is only held in memory.
 */
@Slf4j
public class GpioPinDigitalOutputFacade {
	private Optional<GpioPinDigitalOutput> pin;

	private boolean high = false;

	public GpioPinDigitalOutputFacade(Pin pin, PinState defaultState) {
		try {
			this.pin = Optional.ofNullable(GpioFactory.getInstance().provisionDigitalOutputPin(pin, defaultState));
		} catch (UnsatisfiedLinkError e) {
			log.warn("GpioPinDigitalOutputFacade: can't load GPIO library, maybe not running on pi");
			this.pin = Optional.empty();
		}
	}

	/** Create a facade with no hardware pin behind it, state is only held in memory */
	public GpioPinDigitalOutputFacade() {
		this.pin = Optional.empty();
	}

	public void low() {
		high = false;
		pin.ifPresent(GpioPinDigitalOutput::low);
	}

	public void high() {
		high = true;
		pin.ifPresent(GpioPinDigitalOutput::high);
	}

	/** The last state set through this facade */
	public boolean isHigh() {
		return high;
	}

	protected void setHigh(boolean high) {
		this.high = high;
	}
}
