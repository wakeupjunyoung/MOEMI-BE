package com.example.moemi.weather.kma;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;

/**
 * One short-term forecast announcement (단기예보) of one grid cell.
 *
 * @param baseTime   when KMA announced it
 * @param hours      hourly values in time order
 * @param minByDate  the day's lowest temperature (TMN) per date, for the dates the announcement covers
 * @param maxByDate  the day's highest temperature (TMX) per date
 */
public record Forecast(LocalDateTime baseTime, List<Hour> hours, Map<LocalDate, Double> minByDate,
        Map<LocalDate, Double> maxByDate) {

    /**
     * @param temperature degrees Celsius (TMP)
     * @param sky         sky code (SKY)
     * @param pty         precipitation type code (PTY)
     * @param pop         probability of precipitation in percent (POP)
     */
    public record Hour(LocalDateTime time, Double temperature, Integer sky, Integer pty, Integer pop) {
    }
}
