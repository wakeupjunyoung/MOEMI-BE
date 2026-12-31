package com.example.moemi.weather;

import java.time.LocalDateTime;
import java.util.List;

import com.example.moemi.lifeindex.Region;

/**
 * The weather of a region for the home card. When {@code status} is FAILED, everything but the
 * region and status is empty.
 *
 * @param fetchedAt when KMA was last reached successfully for this data
 * @param todayMin  today's lowest temperature, or {@code null}
 * @param todayMax  today's highest temperature, or {@code null}
 * @param hourly    from the current hour on, in time order
 */
public record Weather(Region region, WeatherStatus status, LocalDateTime fetchedAt, Current current,
        Double todayMin, Double todayMax, List<Hour> hourly) {

    static Weather failed(Region region) {
        return new Weather(region, WeatherStatus.FAILED, null, null, null, null, List.of());
    }

    Weather withStatus(WeatherStatus status) {
        return new Weather(region, status, fetchedAt, current, todayMin, todayMax, hourly);
    }

    /**
     * @param condition                 {@code null} when KMA gave neither sky nor precipitation
     * @param precipitationProbability percent, from the current hour's forecast
     */
    public record Current(Double temperature, WeatherCondition condition, Integer humidity, Double windSpeed,
            Integer precipitationProbability) {
    }

    public record Hour(LocalDateTime time, Double temperature, WeatherCondition condition,
            Integer precipitationProbability) {
    }
}
