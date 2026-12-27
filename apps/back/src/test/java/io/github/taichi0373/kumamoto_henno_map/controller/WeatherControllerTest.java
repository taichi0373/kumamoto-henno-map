package io.github.taichi0373.kumamoto_henno_map.controller;

import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.util.List;
import java.util.Optional;

import org.junit.jupiter.api.Test;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;

import io.github.taichi0373.kumamoto_henno_map.dto.WeatherAreaDto;
import io.github.taichi0373.kumamoto_henno_map.dto.WeatherDayDto;
import io.github.taichi0373.kumamoto_henno_map.dto.WeatherDto;
import io.github.taichi0373.kumamoto_henno_map.service.WeatherService;

/** WeatherController のテスト */
class WeatherControllerTest {

    private final WeatherService weatherService = mock(WeatherService.class);
    private final MockMvc mockMvc = MockMvcBuilders.standaloneSetup(new WeatherController(weatherService)).build();

    @Test
    void 天気情報を返す() throws Exception {
        WeatherDayDto day = new WeatherDayDto("2026-12-27", "曇", 6, null);
        when(weatherService.getWeather()).thenReturn(Optional.of(new WeatherDto("2026-12-27T11:00:00+09:00",
                List.of(new WeatherAreaDto("430010", "熊本地方", 4.3, List.of(day))))));

        mockMvc.perform(get("/weather"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success").value(true))
                .andExpect(jsonPath("$.data.reportDatetime").value("2026-12-27T11:00:00+09:00"))
                .andExpect(jsonPath("$.data.areas[0].areaName").value("熊本地方"))
                .andExpect(jsonPath("$.data.areas[0].currentTemp").value(4.3))
                .andExpect(jsonPath("$.data.areas[0].days[0].weather").value("曇"));
    }

    @Test
    void 天気情報を取得できないときは503を返す() throws Exception {
        when(weatherService.getWeather()).thenReturn(Optional.empty());

        mockMvc.perform(get("/weather"))
                .andExpect(status().isServiceUnavailable())
                .andExpect(jsonPath("$.success").value(false))
                .andExpect(jsonPath("$.message").value("天気情報を取得できませんでした"));
    }
}
