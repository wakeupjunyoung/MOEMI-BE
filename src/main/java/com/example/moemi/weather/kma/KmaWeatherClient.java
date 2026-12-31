package com.example.moemi.weather.kma;

import java.net.URI;
import java.net.http.HttpClient;
import java.time.LocalDateTime;
import java.util.Optional;

import org.springframework.http.client.JdkClientHttpRequestFactory;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientException;
import org.springframework.web.client.RestClientResponseException;
import org.springframework.web.util.UriComponentsBuilder;

import com.example.moemi.weather.WeatherFetchException;

/**
 * Calls KMA's short-term forecast service (VilageFcstInfoService_2.0): the current observation
 * (getUltraSrtNcst) and the 3-day hourly forecast (getVilageFcst).
 */
@Component
public class KmaWeatherClient {

    /** A whole announcement: about 12 categories x 72 hours, plus the daily min/max. */
    private static final int FORECAST_ROWS = 1000;
    private static final int OBSERVATION_ROWS = 20;

    private final WeatherProperties properties;
    private final RestClient restClient;

    public KmaWeatherClient(WeatherProperties properties) {
        this.properties = properties;
        JdkClientHttpRequestFactory requestFactory = new JdkClientHttpRequestFactory(
                HttpClient.newBuilder().connectTimeout(properties.timeout()).build());
        requestFactory.setReadTimeout(properties.timeout());
        this.restClient = RestClient.builder().requestFactory(requestFactory).build();
    }

    /**
     * @param baseTime the observation hour to read (HH:00); KMA publishes it about 40 minutes later
     * @return the observation, or empty when it is not published yet
     */
    public Optional<Observation> fetchObservation(KmaGrid grid, LocalDateTime baseTime) {
        return KmaWeatherParser.parseObservation(call("getUltraSrtNcst", grid, baseTime, OBSERVATION_ROWS));
    }

    /**
     * @param baseTime the announcement to read; KMA announces at 02, 05, ..., 23 and publishes about 10 minutes later
     * @return the forecast, or empty when that announcement is not published yet
     */
    public Optional<Forecast> fetchForecast(KmaGrid grid, LocalDateTime baseTime) {
        return KmaWeatherParser.parseForecast(baseTime, call("getVilageFcst", grid, baseTime, FORECAST_ROWS));
    }

    private byte[] call(String operation, KmaGrid grid, LocalDateTime baseTime, int rows) {
        if (!properties.hasServiceKey()) {
            throw new WeatherFetchException("KMA weather service key is not configured (moemi.weather.service-key)");
        }
        // Template variables are fully encoded, so '+', '/' and '=' in the key survive.
        URI uri = UriComponentsBuilder.fromUriString(properties.baseUrl())
                .pathSegment(operation)
                .queryParam("serviceKey", "{serviceKey}")
                .queryParam("pageNo", 1)
                .queryParam("numOfRows", rows)
                .queryParam("dataType", "JSON")
                .queryParam("base_date", "{baseDate}")
                .queryParam("base_time", "{baseTime}")
                .queryParam("nx", grid.nx())
                .queryParam("ny", grid.ny())
                .encode()
                .buildAndExpand(properties.serviceKey(), baseTime.format(KmaWeatherParser.DATE),
                        baseTime.format(KmaWeatherParser.TIME))
                .toUri();

        byte[] body;
        try {
            body = restClient.get().uri(uri).retrieve().body(byte[].class);
        } catch (RestClientResponseException e) {
            throw new WeatherFetchException("KMA " + operation + " responded " + e.getStatusCode().value());
        } catch (RestClientException e) {
            // The exception message contains the request URI, which carries the service key.
            throw new WeatherFetchException("KMA " + operation + " request failed: " + e.getClass().getSimpleName());
        }
        if (body == null || body.length == 0) {
            throw new WeatherFetchException("KMA " + operation + " returned an empty body");
        }
        return body;
    }
}
