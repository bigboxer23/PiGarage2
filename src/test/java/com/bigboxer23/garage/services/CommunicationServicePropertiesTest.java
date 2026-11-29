package com.bigboxer23.garage.services;

import static org.junit.jupiter.api.Assertions.*;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.util.ReflectionTestUtils;

/** Every hub url is read from its property */
@SpringBootTest(
		properties = {
			"GarageOpenUrl=http://hub/open",
			"GarageCloseUrl=http://hub/close",
			"GarageCloseWarningUrl=http://hub/warning",
			"GarageMotionUrl=http://hub/motion",
			"GarageHouseDoorUrl=http://hub/house",
			"GarageNotificationUrl=http://hub/notify"
		})
public class CommunicationServicePropertiesTest {
	@Autowired
	private CommunicationService service;

	private String field(String name) {
		return (String) ReflectionTestUtils.getField(service, name);
	}

	@Test
	public void urlsInjectedFromProperties() {
		assertEquals("http://hub/open", field("kOpenUrl"));
		assertEquals("http://hub/close", field("kCloseUrl"));
		assertEquals("http://hub/warning", field("kGarageCloseWarningUrl"));
		assertEquals("http://hub/motion", field("kMotionUrl"));
		assertEquals("http://hub/house", field("kHouseDoorUrl"));
		assertEquals("http://hub/notify", field("kNotificationUrl"));
	}
}
