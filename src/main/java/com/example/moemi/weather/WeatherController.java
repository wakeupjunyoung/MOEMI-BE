package com.example.moemi.weather;

import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import com.example.moemi.lifeindex.Region;
import com.example.moemi.weather.dto.WeatherResponse;

import lombok.RequiredArgsConstructor;

@RestController
@RequestMapping("/api/weather")
@RequiredArgsConstructor
public class WeatherController {

    private final WeatherService weatherService;

    /**
     * Current weather, today's min/max and the next hours of a region, e.g.
     * {@code GET /api/weather?regionCode=1233000000}. Regions are those of {@code /api/life-index/regions}.
     */
    @GetMapping
    public WeatherResponse weather(@RequestParam(required = false) String regionCode) {
        return WeatherResponse.from(weatherService.get(Region.require(regionCode)));
    }
}
