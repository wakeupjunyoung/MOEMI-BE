package com.example.moemi.weather;

import lombok.Getter;
import lombok.RequiredArgsConstructor;

/**
 * Weather shown on the home card, combined from KMA's sky state (SKY) and precipitation type (PTY).
 */
@Getter
@RequiredArgsConstructor
public enum WeatherCondition {
    CLEAR("맑음"),
    PARTLY_CLOUDY("구름많음"),
    CLOUDY("흐림"),
    RAIN("비"),
    SLEET("비/눈"),
    SNOW("눈"),
    SHOWER("소나기");

    private final String label;

    /**
     * @param sky KMA SKY code (1 clear, 3 mostly cloudy, 4 overcast), or {@code null} if unknown
     * @param pty KMA PTY code (0 none, 1 rain, 2 rain/snow, 3 snow, 4 shower; observations also use
     *            5 drizzle, 6 drizzle/snow flurries, 7 snow flurries), or {@code null} if unknown
     * @return the condition, or {@code null} when neither code says anything
     */
    public static WeatherCondition of(Integer sky, Integer pty) {
        if (pty != null) {
            switch (pty) {
                case 1, 5 -> {
                    return RAIN;
                }
                case 2, 6 -> {
                    return SLEET;
                }
                case 3, 7 -> {
                    return SNOW;
                }
                case 4 -> {
                    return SHOWER;
                }
                default -> {
                    // 0: no precipitation, decided by the sky below
                }
            }
        }
        if (sky == null) {
            return null;
        }
        return switch (sky) {
            case 1 -> CLEAR;
            case 3 -> PARTLY_CLOUDY;
            case 4 -> CLOUDY;
            default -> null;
        };
    }
}
