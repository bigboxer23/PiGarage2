package com.bigboxer23.garage;

import static com.bigboxer23.garage.services.GarageDoorStatusService.kAutoCloseDelay;
import static org.mockito.Mockito.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

import com.bigboxer23.garage.services.GarageDoorActionService;
import com.bigboxer23.garage.services.GarageDoorStatusService;
import com.bigboxer23.garage.services.WeatherService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;

public class WebServiceControllerTest {
	private final GarageDoorStatusService status = mock(GarageDoorStatusService.class);

	private final GarageDoorActionService action = mock(GarageDoorActionService.class);

	private final WeatherService weather = mock(WeatherService.class);

	private MockMvc mvc;

	@BeforeEach
	public void setUp() {
		WebServiceController controller = new WebServiceController();
		controller.setStatusService(status);
		controller.setActionService(action);
		controller.setWeatherService(weather);
		mvc = MockMvcBuilders.standaloneSetup(controller).build();

		when(weather.getTemperature()).thenReturn(70.5f);
		when(weather.getHumidity()).thenReturn(45.25f);
		when(status.getAutoCloseTimeRemaining()).thenReturn(1234L);
		when(status.getLastHouseDoorOpen()).thenReturn(1111L);
		when(status.getHistoricOpenTime()).thenReturn(2222L);
	}

	private ResultActions call(String path) throws Exception {
		return mvc.perform(get(path))
				.andExpect(status().isOk())
				.andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_JSON));
	}

	@Test
	public void statusReturnsCurrentState() throws Exception {
		when(status.isGarageDoorOpen()).thenReturn(true);
		call("/Status2")
				.andExpect(jsonPath("$.temperature").value(70.5))
				.andExpect(jsonPath("$.humidity").value(45.25))
				.andExpect(jsonPath("$.status").value("true"))
				.andExpect(jsonPath("$.autoClose").value(1234))
				.andExpect(jsonPath("$.level").value("1111"))
				.andExpect(jsonPath("$.historicOpenTime").value(2222));
		verifyNoInteractions(action);
	}

	@Test
	public void closeClosesAndReportsClosed() throws Exception {
		when(status.isGarageDoorOpen()).thenReturn(true);
		call("/Close").andExpect(jsonPath("$.status").value("false"));
		verify(action).closeDoor();
		verify(status).setAutoCloseDelay(-1);
	}

	@Test
	public void openOpensAndReportsFullAutoCloseDelay() throws Exception {
		when(status.isGarageDoorOpen()).thenReturn(false);
		call("/Open")
				.andExpect(jsonPath("$.status").value("true"))
				.andExpect(jsonPath("$.autoClose").value(kAutoCloseDelay));
		verify(action).openDoor();
	}

	@Test
	public void toggleClosesOpenDoor() throws Exception {
		when(status.isGarageDoorOpen()).thenReturn(true);
		call("/ToggleOpenClosed").andExpect(jsonPath("$.status").value("false"));
		verify(action).closeDoor();
		verify(action, never()).openDoor();
	}

	@Test
	public void toggleOpensClosedDoor() throws Exception {
		when(status.isGarageDoorOpen()).thenReturn(false);
		call("/ToggleOpenClosed").andExpect(jsonPath("$.status").value("true"));
		verify(action).openDoor();
		verify(action, never()).closeDoor();
	}

	@Test
	public void setAutoCloseDelayPassesDelay() throws Exception {
		call("/SetAutoCloseDelay/5000").andExpect(jsonPath("$.autoClose").value(1234));
		verify(status).setAutoCloseDelay(5000L);
	}

	@Test
	public void setAutoCloseDelayRejectsNonNumber() throws Exception {
		mvc.perform(get("/SetAutoCloseDelay/soon")).andExpect(status().isBadRequest());
		verify(status, never()).setAutoCloseDelay(anyLong());
	}

	@Test
	public void disableAutoClose() throws Exception {
		call("/DisableAutoClose");
		verify(status).disableAutoClose();
	}
}
