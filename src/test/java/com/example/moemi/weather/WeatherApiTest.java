package com.example.moemi.weather;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.BDDMockito.given;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.time.LocalDateTime;
import java.time.temporal.ChronoUnit;
import java.util.List;
import java.util.Map;
import java.util.Optional;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

import com.example.moemi.common.config.ClockConfig;
import com.example.moemi.weather.kma.Forecast;
import com.example.moemi.weather.kma.KmaWeatherClient;
import com.example.moemi.weather.kma.Observation;

@SpringBootTest
@AutoConfigureMockMvc
class WeatherApiTest {

    @Autowired
    private MockMvc mvc;

    @MockitoBean
    private KmaWeatherClient client;

    @Test
    void returnsCurrentWeatherAndHours() throws Exception {
        LocalDateTime hour = LocalDateTime.now(ClockConfig.KST).truncatedTo(ChronoUnit.HOURS);
        Forecast forecast = new Forecast(hour.minusHours(1),
                List.of(new Forecast.Hour(hour, 3.0, 4, 1, 80), new Forecast.Hour(hour.plusHours(1), 2.0, 1, 0, 10)),
                Map.of(), Map.of());
        given(client.fetchForecast(any(), any())).willReturn(Optional.of(forecast));
        given(client.fetchObservation(any(), any())).willReturn(Optional.of(new Observation(hour, 2.5, 70, 1.5, 1)));

        mvc.perform(get("/api/weather").param("regionCode", "1224000000"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.regionName").value("광주 서구"))
                .andExpect(jsonPath("$.status").value("OK"))
                .andExpect(jsonPath("$.current.temperature").value(2.5))
                .andExpect(jsonPath("$.current.condition").value("RAIN"))
                .andExpect(jsonPath("$.current.conditionLabel").value("비"))
                .andExpect(jsonPath("$.current.precipitationProbability").value(80))
                .andExpect(jsonPath("$.hourly[1].condition").value("CLEAR"))
                .andExpect(jsonPath("$.hourly[1].temperature").value(2.0));
    }

    @Test
    void asksForRegionFirst() throws Exception {
        mvc.perform(get("/api/weather"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("REGION_REQUIRED"));
    }
}
