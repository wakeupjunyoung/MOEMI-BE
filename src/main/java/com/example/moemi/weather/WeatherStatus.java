package com.example.moemi.weather;

/**
 * OK: fresh data. STALE: KMA failed and the last successful data is shown. FAILED: nothing to show.
 */
public enum WeatherStatus {
    OK,
    STALE,
    FAILED
}
