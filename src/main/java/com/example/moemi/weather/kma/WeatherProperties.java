package com.example.moemi.weather.kma;

import java.time.Duration;

import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.boot.context.properties.bind.DefaultValue;

/**
 * Settings for KMA's short-term forecast service (기상청_단기예보 조회서비스) on data.go.kr.
 * The same data.go.kr key as the life index works once this service is also approved for it.
 *
 * @param serviceKey the "Decoding" service key issued by data.go.kr
 * @param cacheTtl   how long a region's weather is reused before calling KMA again
 */
@ConfigurationProperties("moemi.weather")
public record WeatherProperties(
        String serviceKey,
        @DefaultValue("https://apis.data.go.kr/1360000/VilageFcstInfoService_2.0") String baseUrl,
        @DefaultValue("10m") Duration cacheTtl,
        @DefaultValue("5s") Duration timeout) {

    public boolean hasServiceKey() {
        return serviceKey != null && !serviceKey.isBlank();
    }
}
