package com.example.moemi.weather;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.time.Clock;
import java.time.Duration;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Optional;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import com.example.moemi.lifeindex.Region;
import com.example.moemi.weather.kma.Forecast;
import com.example.moemi.weather.kma.KmaWeatherClient;
import com.example.moemi.weather.kma.Observation;
import com.example.moemi.weather.kma.WeatherProperties;

class WeatherServiceTest {

    private static final ZoneId KST = ZoneId.of("Asia/Seoul");
    private static final LocalDate TODAY = LocalDate.of(2026, 12, 31);
    /** 15:30: the latest announcement is 14:00, the latest observation 14:00. */
    private static final LocalDateTime NOW = TODAY.atTime(15, 30);
    private static final LocalDateTime LATEST = TODAY.atTime(14, 0);
    private static final LocalDateTime DAILY = TODAY.atTime(2, 0);
    private static final Region REGION = Region.GWANGJU_GWANGSAN;

    private final KmaWeatherClient client = mock(KmaWeatherClient.class);
    private WeatherService service;

    @BeforeEach
    void setUp() {
        WeatherProperties properties = new WeatherProperties("key", "https://example.invalid",
                Duration.ofMinutes(10), Duration.ofSeconds(5));
        service = new WeatherService(client, properties, Clock.fixed(NOW.atZone(KST).toInstant(), KST));
    }

    @Test
    void combinesObservationForecastAndDailyRange() {
        when(client.fetchForecast(any(), eq(LATEST))).thenReturn(Optional.of(hourly(LATEST, 15)));
        when(client.fetchForecast(any(), eq(DAILY))).thenReturn(Optional.of(
                new Forecast(DAILY, List.of(), Map.of(TODAY, -3.0), Map.of(TODAY, 5.0))));
        when(client.fetchObservation(any(), eq(LATEST))).thenReturn(Optional.of(new Observation(LATEST, 6.5, 55, 2.1, 0)));

        Weather weather = service.get(REGION);

        assertThat(weather.status()).isEqualTo(WeatherStatus.OK);
        assertThat(weather.current().temperature()).isEqualTo(6.5);
        assertThat(weather.current().condition()).isEqualTo(WeatherCondition.PARTLY_CLOUDY);
        assertThat(weather.current().humidity()).isEqualTo(55);
        assertThat(weather.current().precipitationProbability()).isEqualTo(30);
        assertThat(weather.todayMin()).isEqualTo(-3.0);
        // The observed 6.5 is above the forecast high of 5.0, so the range widens to include it.
        assertThat(weather.todayMax()).isEqualTo(6.5);
        assertThat(weather.hourly()).hasSize(WeatherService.HOURLY_COUNT);
        assertThat(weather.hourly().getFirst().time()).isEqualTo(TODAY.atTime(15, 0));
    }

    @Test
    void fallsBackToPreviousAnnouncementAndForecastValues() {
        LocalDateTime previous = LATEST.minusHours(3);
        when(client.fetchForecast(any(), eq(LATEST))).thenReturn(Optional.empty());
        when(client.fetchForecast(any(), eq(previous))).thenReturn(Optional.of(hourly(previous, 15)));
        when(client.fetchForecast(any(), eq(DAILY))).thenReturn(Optional.empty());
        when(client.fetchObservation(any(), any())).thenThrow(new WeatherFetchException("down"));

        Weather weather = service.get(REGION);

        assertThat(weather.status()).isEqualTo(WeatherStatus.OK);
        assertThat(weather.current().temperature()).isEqualTo(1.0);
        assertThat(weather.current().condition()).isEqualTo(WeatherCondition.PARTLY_CLOUDY);
        assertThat(weather.current().humidity()).isNull();
        // Without TMN/TMX, the range comes from today's hourly temperatures.
        assertThat(weather.todayMin()).isEqualTo(1.0);
        assertThat(weather.todayMax()).isEqualTo(4.0);
    }

    @Test
    void servesCacheThenStaleThenFailed() {
        when(client.fetchForecast(any(), any())).thenReturn(Optional.of(hourly(LATEST, 15)));
        when(client.fetchObservation(any(), any())).thenReturn(Optional.empty());

        service.get(REGION);
        service.get(REGION);
        verify(client, times(1)).fetchForecast(any(), eq(LATEST));

        WeatherService later = new WeatherService(client, new WeatherProperties("key", "https://example.invalid",
                Duration.ZERO, Duration.ofSeconds(5)), Clock.fixed(NOW.atZone(KST).toInstant(), KST));
        later.get(REGION);
        when(client.fetchForecast(any(), any())).thenThrow(new WeatherFetchException("down"));
        assertThat(later.get(REGION).status()).isEqualTo(WeatherStatus.STALE);
        assertThat(later.get(Region.GWANGJU_BUK).status()).isEqualTo(WeatherStatus.FAILED);
    }

    @Test
    void picksTheLatestPublishedAnnouncement() {
        assertThat(WeatherService.latestAnnouncement(TODAY.atTime(14, 10))).isEqualTo(TODAY.atTime(11, 0));
        assertThat(WeatherService.latestAnnouncement(TODAY.atTime(14, 15))).isEqualTo(TODAY.atTime(14, 0));
        assertThat(WeatherService.latestAnnouncement(TODAY.atTime(23, 59))).isEqualTo(TODAY.atTime(23, 0));
        assertThat(WeatherService.latestAnnouncement(TODAY.atTime(2, 5))).isEqualTo(TODAY.minusDays(1).atTime(23, 0));
    }

    /** Hours from base+1 on: temperature 1 at 15:00 rising to 4 at 18:00, then 4; mostly cloudy, 30 % rain. */
    private static Forecast hourly(LocalDateTime base, int count) {
        List<Forecast.Hour> hours = new ArrayList<>();
        for (int i = 1; i <= count; i++) {
            LocalDateTime time = base.plusHours(i);
            double temperature = Math.min(4.0, Math.max(1.0, time.getHour() - 14.0));
            hours.add(new Forecast.Hour(time, temperature, 3, 0, 30));
        }
        // Values before the current hour must not leak into "now".
        hours.addFirst(new Forecast.Hour(base, 4.0, 1, 0, 0));
        return new Forecast(base, hours, Map.of(), Map.of());
    }
}
