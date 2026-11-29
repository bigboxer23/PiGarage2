package com.bigboxer23.garage;

import static org.junit.jupiter.api.Assertions.*;

import com.bigboxer23.garage.services.CommunicationService;
import com.bigboxer23.garage.services.GarageDoorActionService;
import com.bigboxer23.garage.services.GarageDoorMotionService;
import com.bigboxer23.garage.services.GarageDoorStatusService;
import com.bigboxer23.garage.services.WeatherService;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.ApplicationContext;

/**
 * Starts the whole Spring context off the pi (no GPIO library, hub urls blank via
 * src/test/resources/application.properties) to catch wiring and @Value mistakes.
 */
@SpringBootTest
public class GarageOpenerApplicationTest {
	@Autowired
	private ApplicationContext context;

	@Test
	public void contextLoads() {
		assertNotNull(context.getBean(WebServiceController.class));
		assertNotNull(context.getBean(GarageDoorStatusService.class));
		assertNotNull(context.getBean(GarageDoorActionService.class));
		assertNotNull(context.getBean(GarageDoorMotionService.class));
		assertNotNull(context.getBean(WeatherService.class));
		assertNotNull(context.getBean(CommunicationService.class));
	}

	@Test
	public void controllerAnswersWithoutHardware() {
		GarageData data = context.getBean(WebServiceController.class).getStatus();
		assertNotNull(data);
		assertNotNull(data.getStatus());
	}
}
