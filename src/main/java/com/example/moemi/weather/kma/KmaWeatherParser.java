package com.example.moemi.weather.kma;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.time.format.DateTimeFormatter;
import java.time.format.DateTimeParseException;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.TreeMap;

import com.example.moemi.weather.WeatherFetchException;

import tools.jackson.core.JacksonException;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

/**
 * Parses VilageFcstInfoService_2.0 JSON responses:
 * {@code {"response":{"header":{"resultCode":"00"},"body":{"items":{"item":[{"category":"TMP","fcstDate":"20261231","fcstTime":"1500","fcstValue":"3"}]}}}}}.
 * Observations carry {@code baseDate}/{@code baseTime}/{@code obsrValue} instead of the fcst fields.
 */
final class KmaWeatherParser {

    static final DateTimeFormatter DATE = DateTimeFormatter.ofPattern("yyyyMMdd");
    static final DateTimeFormatter TIME = DateTimeFormatter.ofPattern("HHmm");

    private static final String NORMAL = "00";
    private static final String NO_DATA = "03";

    private KmaWeatherParser() {
    }

    /** @return the observation, or empty when KMA has none for the requested time (yet) */
    static Optional<Observation> parseObservation(byte[] body) {
        Optional<List<JsonNode>> items = items("getUltraSrtNcst", body);
        if (items.isEmpty() || items.get().isEmpty()) {
            return Optional.empty();
        }
        Map<String, String> values = new HashMap<>();
        LocalDateTime observedAt = null;
        for (JsonNode item : items.get()) {
            values.put(item.path("category").asString(""), item.path("obsrValue").asString(""));
            if (observedAt == null) {
                observedAt = dateTime(item.path("baseDate").asString(""), item.path("baseTime").asString(""));
            }
        }
        return Optional.of(new Observation(observedAt, decimal(values.get("T1H")), integer(values.get("REH")),
                decimal(values.get("WSD")), integer(values.get("PTY"))));
    }

    /** @return the forecast, or empty when the requested announcement is not published (yet) */
    static Optional<Forecast> parseForecast(LocalDateTime baseTime, byte[] body) {
        Optional<List<JsonNode>> items = items("getVilageFcst", body);
        if (items.isEmpty() || items.get().isEmpty()) {
            return Optional.empty();
        }
        Map<LocalDateTime, Map<String, String>> byTime = new TreeMap<>();
        Map<LocalDate, Double> min = new TreeMap<>();
        Map<LocalDate, Double> max = new TreeMap<>();
        for (JsonNode item : items.get()) {
            String category = item.path("category").asString("");
            String value = item.path("fcstValue").asString("");
            LocalDateTime time = dateTime(item.path("fcstDate").asString(""), item.path("fcstTime").asString(""));
            switch (category) {
                case "TMN" -> putIfPresent(min, time.toLocalDate(), decimal(value));
                case "TMX" -> putIfPresent(max, time.toLocalDate(), decimal(value));
                default -> byTime.computeIfAbsent(time, t -> new HashMap<>()).put(category, value);
            }
        }
        List<Forecast.Hour> hours = new ArrayList<>();
        byTime.forEach((time, values) -> hours.add(new Forecast.Hour(time, decimal(values.get("TMP")),
                integer(values.get("SKY")), integer(values.get("PTY")), integer(values.get("POP")))));
        return Optional.of(new Forecast(baseTime, hours, min, max));
    }

    private static Optional<List<JsonNode>> items(String operation, byte[] body) {
        JsonNode root;
        try {
            root = JsonMapper.shared().readTree(body);
        } catch (JacksonException e) {
            // data.go.kr answers key and quota errors as XML even when JSON is asked for.
            throw new WeatherFetchException("KMA " + operation + " response is not JSON");
        }
        JsonNode header = root.path("response").path("header");
        String resultCode = header.path("resultCode").asString("");
        if (NO_DATA.equals(resultCode)) {
            return Optional.empty();
        }
        if (!NORMAL.equals(resultCode)) {
            throw new WeatherFetchException(
                    "KMA " + operation + " resultCode=" + resultCode + " " + header.path("resultMsg").asString(""));
        }
        JsonNode item = root.path("response").path("body").path("items").path("item");
        List<JsonNode> items = new ArrayList<>();
        if (item.isArray()) {
            item.forEach(items::add);
        } else if (item.isObject()) {
            items.add(item);
        }
        return Optional.of(items);
    }

    private static LocalDateTime dateTime(String date, String time) {
        try {
            return LocalDate.parse(date, DATE).atTime(LocalTime.parse(time, TIME));
        } catch (DateTimeParseException e) {
            throw new WeatherFetchException("KMA response has an invalid time: " + date + " " + time);
        }
    }

    private static <K> void putIfPresent(Map<K, Double> map, K key, Double value) {
        if (value != null) {
            map.put(key, value);
        }
    }

    /** Missing values come as KMA's "missing" markers (e.g. -999, 900 and above) or empty strings. */
    private static Double decimal(String raw) {
        if (raw == null || raw.isBlank()) {
            return null;
        }
        try {
            double value = Double.parseDouble(raw.trim());
            return value <= -900 || value >= 900 ? null : value;
        } catch (NumberFormatException e) {
            return null;
        }
    }

    private static Integer integer(String raw) {
        Double value = decimal(raw);
        return value == null ? null : (int) Math.round(value);
    }
}
