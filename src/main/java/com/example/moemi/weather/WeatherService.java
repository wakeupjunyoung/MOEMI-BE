package com.example.moemi.weather;

import java.time.Clock;
import java.time.Duration;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.temporal.ChronoUnit;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.concurrent.ConcurrentHashMap;
import java.util.stream.Stream;

import org.springframework.stereotype.Service;

import com.example.moemi.lifeindex.Region;
import com.example.moemi.weather.kma.Forecast;
import com.example.moemi.weather.kma.KmaGrid;
import com.example.moemi.weather.kma.KmaWeatherClient;
import com.example.moemi.weather.kma.Observation;
import com.example.moemi.weather.kma.WeatherProperties;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;

/**
 * Today's weather per region for the home card: the current observation, the hourly forecast and
 * today's lowest/highest temperature. Cached per region; on failure the last data is served as STALE.
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class WeatherService {

    static final int HOURLY_COUNT = 12;
    /** KMA announces the short-term forecast every 3 hours from 02:00. */
    private static final int ANNOUNCE_INTERVAL_HOURS = 3;
    private static final int FIRST_ANNOUNCE_HOUR = 2;
    /** Margins after which an announcement / observation is usually published. */
    private static final Duration FORECAST_DELAY = Duration.ofMinutes(15);
    private static final Duration OBSERVATION_DELAY = Duration.ofMinutes(45);

    private final KmaWeatherClient client;
    private final WeatherProperties properties;
    private final Clock clock;

    private final Map<Region, Weather> cache = new ConcurrentHashMap<>();
    /** The announcement holding today's min/max (02:00, or 23:00 of the day before), kept for the day. */
    private final Map<Region, Forecast> dailyCache = new ConcurrentHashMap<>();

    public Weather get(Region region) {
        // One KMA round trip per region at a time; others wait for it and read the cache.
        synchronized (region) {
            LocalDateTime now = LocalDateTime.now(clock).truncatedTo(ChronoUnit.SECONDS);
            Weather cached = cache.get(region);
            if (cached != null && cached.fetchedAt().plus(properties.cacheTtl()).isAfter(now)) {
                return cached;
            }
            try {
                Weather fetched = fetch(region, now);
                cache.put(region, fetched);
                return fetched;
            } catch (WeatherFetchException e) {
                log.warn("Weather fetch failed for {}: {}", region, e.getMessage());
                return cached != null ? cached.withStatus(WeatherStatus.STALE) : Weather.failed(region);
            }
        }
    }

    private Weather fetch(Region region, LocalDateTime now) {
        KmaGrid grid = RegionGrids.of(region);
        Forecast forecast = latestForecast(grid, now);
        Optional<Forecast> daily = dailyForecast(region, grid, now, forecast);
        Optional<Observation> observation = observation(grid, now);

        LocalDate today = now.toLocalDate();
        LocalDateTime currentHour = now.truncatedTo(ChronoUnit.HOURS);
        List<Forecast.Hour> upcoming = forecast.hours().stream()
                .filter(hour -> !hour.time().isBefore(currentHour))
                .limit(HOURLY_COUNT)
                .toList();
        Forecast.Hour thisHour = upcoming.isEmpty() ? null : upcoming.getFirst();

        Double temperature = observation.map(Observation::temperature)
                .orElse(thisHour == null ? null : thisHour.temperature());
        Integer pty = observation.map(Observation::pty).orElse(thisHour == null ? null : thisHour.pty());
        Integer sky = thisHour == null ? null : thisHour.sky();
        Weather.Current current = new Weather.Current(temperature, WeatherCondition.of(sky, pty),
                observation.map(Observation::humidity).orElse(null),
                observation.map(Observation::windSpeed).orElse(null),
                thisHour == null ? null : thisHour.pop());

        List<Forecast> sources = Stream.concat(daily.stream(), Stream.of(forecast)).toList();
        Double min = sources.stream().map(f -> f.minByDate().get(today)).filter(Objects::nonNull).findFirst()
                .orElseGet(() -> hourlyExtreme(sources, today, false));
        Double max = sources.stream().map(f -> f.maxByDate().get(today)).filter(Objects::nonNull).findFirst()
                .orElseGet(() -> hourlyExtreme(sources, today, true));
        // The day's range should never exclude the temperature shown right next to it.
        if (temperature != null) {
            min = min == null ? temperature : Math.min(min, temperature);
            max = max == null ? temperature : Math.max(max, temperature);
        }

        List<Weather.Hour> hourly = upcoming.stream()
                .map(hour -> new Weather.Hour(hour.time(), hour.temperature(),
                        WeatherCondition.of(hour.sky(), hour.pty()), hour.pop()))
                .toList();
        return new Weather(region, WeatherStatus.OK, now, current, min, max, hourly);
    }

    /** The newest published announcement; the one before it if the newest is not out yet. */
    private Forecast latestForecast(KmaGrid grid, LocalDateTime now) {
        LocalDateTime base = latestAnnouncement(now);
        return client.fetchForecast(grid, base)
                .or(() -> client.fetchForecast(grid, base.minusHours(ANNOUNCE_INTERVAL_HOURS)))
                .orElseThrow(() -> new WeatherFetchException("KMA has no forecast announcement around " + base));
    }

    /** Today's min/max are only in the first announcement of the day; failing to get it is not fatal. */
    private Optional<Forecast> dailyForecast(Region region, KmaGrid grid, LocalDateTime now, Forecast latest) {
        LocalDate today = now.toLocalDate();
        LocalDateTime base = !now.isBefore(today.atTime(FIRST_ANNOUNCE_HOUR, 0).plus(FORECAST_DELAY))
                ? today.atTime(FIRST_ANNOUNCE_HOUR, 0)
                : today.minusDays(1).atTime(23, 0);
        if (latest.baseTime().equals(base)) {
            return Optional.of(latest);
        }
        Forecast cached = dailyCache.get(region);
        if (cached != null && cached.baseTime().equals(base)) {
            return Optional.of(cached);
        }
        try {
            Optional<Forecast> fetched = client.fetchForecast(grid, base);
            fetched.ifPresent(forecast -> dailyCache.put(region, forecast));
            return fetched;
        } catch (WeatherFetchException e) {
            log.warn("Daily forecast fetch failed for {}: {}", region, e.getMessage());
            return Optional.empty();
        }
    }

    /** The latest published observation; failing to get it only leaves the forecast values in place. */
    private Optional<Observation> observation(KmaGrid grid, LocalDateTime now) {
        LocalDateTime base = now.minus(OBSERVATION_DELAY).truncatedTo(ChronoUnit.HOURS);
        try {
            return client.fetchObservation(grid, base).or(() -> client.fetchObservation(grid, base.minusHours(1)));
        } catch (WeatherFetchException e) {
            log.warn("Weather observation fetch failed: {}", e.getMessage());
            return Optional.empty();
        }
    }

    static LocalDateTime latestAnnouncement(LocalDateTime now) {
        LocalDateTime published = now.minus(FORECAST_DELAY);
        int hour = published.getHour();
        if (hour < FIRST_ANNOUNCE_HOUR) {
            return published.toLocalDate().minusDays(1).atTime(23, 0);
        }
        int announceHour = FIRST_ANNOUNCE_HOUR
                + (hour - FIRST_ANNOUNCE_HOUR) / ANNOUNCE_INTERVAL_HOURS * ANNOUNCE_INTERVAL_HOURS;
        return published.toLocalDate().atTime(announceHour, 0);
    }

    private static Double hourlyExtreme(List<Forecast> sources, LocalDate date, boolean highest) {
        Stream<Double> temperatures = sources.stream()
                .flatMap(forecast -> forecast.hours().stream())
                .filter(hour -> hour.time().toLocalDate().equals(date))
                .map(Forecast.Hour::temperature)
                .filter(Objects::nonNull);
        return (highest ? temperatures.max(Double::compare) : temperatures.min(Double::compare)).orElse(null);
    }
}
