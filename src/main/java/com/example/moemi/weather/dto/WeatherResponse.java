package com.example.moemi.weather.dto;

import java.time.LocalDateTime;
import java.util.List;

import com.example.moemi.weather.Weather;
import com.example.moemi.weather.WeatherCondition;
import com.example.moemi.weather.WeatherStatus;

/**
 * {@code GET /api/weather} response. {@code current} is {@code null} when the status is FAILED.
 */
public record WeatherResponse(String regionCode, String regionName, WeatherStatus status, LocalDateTime fetchedAt,
        Current current, Double todayMin, Double todayMax, List<Hour> hourly) {

    public static WeatherResponse from(Weather weather) {
        return new WeatherResponse(weather.region().getCode(), weather.region().getDisplayName(), weather.status(),
                weather.fetchedAt(), weather.current() == null ? null : Current.from(weather.current()),
                weather.todayMin(), weather.todayMax(), weather.hourly().stream().map(Hour::from).toList());
    }

    /** {@code condition}/{@code conditionLabel} are {@code null} when KMA gave neither sky nor precipitation. */
    public record Current(Double temperature, WeatherCondition condition, String conditionLabel, Integer humidity,
            Double windSpeed, Integer precipitationProbability) {

        static Current from(Weather.Current current) {
            return new Current(current.temperature(), current.condition(), label(current.condition()),
                    current.humidity(), current.windSpeed(), current.precipitationProbability());
        }
    }

    public record Hour(LocalDateTime time, Double temperature, WeatherCondition condition, String conditionLabel,
            Integer precipitationProbability) {

        static Hour from(Weather.Hour hour) {
            return new Hour(hour.time(), hour.temperature(), hour.condition(), label(hour.condition()),
                    hour.precipitationProbability());
        }
    }

    private static String label(WeatherCondition condition) {
        return condition == null ? null : condition.getLabel();
    }
}
