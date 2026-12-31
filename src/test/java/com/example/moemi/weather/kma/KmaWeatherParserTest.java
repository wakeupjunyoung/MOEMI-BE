package com.example.moemi.weather.kma;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.nio.charset.StandardCharsets;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.Optional;

import org.junit.jupiter.api.Test;

import com.example.moemi.weather.WeatherFetchException;

class KmaWeatherParserTest {

    private static final LocalDateTime BASE = LocalDateTime.of(2026, 12, 31, 14, 0);

    @Test
    void readsHourlyForecastAndDailyExtremes() {
        String json = ok("""
                {"category":"TMP","fcstDate":"20261231","fcstTime":"1500","fcstValue":"3"},
                {"category":"SKY","fcstDate":"20261231","fcstTime":"1500","fcstValue":"3"},
                {"category":"PTY","fcstDate":"20261231","fcstTime":"1500","fcstValue":"0"},
                {"category":"POP","fcstDate":"20261231","fcstTime":"1500","fcstValue":"20"},
                {"category":"PCP","fcstDate":"20261231","fcstTime":"1500","fcstValue":"강수없음"},
                {"category":"TMX","fcstDate":"20261231","fcstTime":"1500","fcstValue":"4.0"},
                {"category":"TMP","fcstDate":"20261231","fcstTime":"1600","fcstValue":"2"},
                {"category":"PTY","fcstDate":"20261231","fcstTime":"1600","fcstValue":"3"},
                {"category":"TMN","fcstDate":"20270101","fcstTime":"0600","fcstValue":"-5.0"}
                """);

        Forecast forecast = KmaWeatherParser.parseForecast(BASE, bytes(json)).orElseThrow();

        assertThat(forecast.baseTime()).isEqualTo(BASE);
        assertThat(forecast.hours()).containsExactly(
                new Forecast.Hour(BASE.plusHours(1), 3.0, 3, 0, 20),
                new Forecast.Hour(BASE.plusHours(2), 2.0, null, 3, null));
        assertThat(forecast.maxByDate()).containsEntry(LocalDate.of(2026, 12, 31), 4.0);
        assertThat(forecast.minByDate()).containsEntry(LocalDate.of(2027, 1, 1), -5.0);
    }

    @Test
    void readsObservationAndDropsMissingValues() {
        String json = ok("""
                {"baseDate":"20261231","baseTime":"1400","category":"T1H","obsrValue":"2.5"},
                {"baseDate":"20261231","baseTime":"1400","category":"REH","obsrValue":"60"},
                {"baseDate":"20261231","baseTime":"1400","category":"WSD","obsrValue":"-999"},
                {"baseDate":"20261231","baseTime":"1400","category":"PTY","obsrValue":"0"}
                """);

        Observation observation = KmaWeatherParser.parseObservation(bytes(json)).orElseThrow();

        assertThat(observation).isEqualTo(new Observation(BASE, 2.5, 60, null, 0));
    }

    @Test
    void noDataMeansNotPublishedYet() {
        String json = """
                {"response":{"header":{"resultCode":"03","resultMsg":"NO_DATA"}}}""";

        assertThat(KmaWeatherParser.parseForecast(BASE, bytes(json))).isEqualTo(Optional.empty());
        assertThat(KmaWeatherParser.parseObservation(bytes(json))).isEqualTo(Optional.empty());
    }

    @Test
    void rejectsErrorsAndNonJsonBodies() {
        String error = """
                {"response":{"header":{"resultCode":"30","resultMsg":"SERVICE_KEY_IS_NOT_REGISTERED_ERROR"}}}""";

        assertThatThrownBy(() -> KmaWeatherParser.parseForecast(BASE, bytes(error)))
                .isInstanceOf(WeatherFetchException.class)
                .hasMessageContaining("resultCode=30");
        assertThatThrownBy(() -> KmaWeatherParser.parseObservation(bytes("<OpenAPI_ServiceResponse/>")))
                .isInstanceOf(WeatherFetchException.class);
    }

    private static String ok(String items) {
        return """
                {"response":{"header":{"resultCode":"00","resultMsg":"NORMAL_SERVICE"},
                "body":{"items":{"item":[%s]}}}}""".formatted(items);
    }

    private static byte[] bytes(String json) {
        return json.getBytes(StandardCharsets.UTF_8);
    }
}
