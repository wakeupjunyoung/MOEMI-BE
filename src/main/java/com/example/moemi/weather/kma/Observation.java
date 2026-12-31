package com.example.moemi.weather.kma;

import java.time.LocalDateTime;

/**
 * Current observation (초단기실황) of one grid cell. Any value KMA left out is {@code null}.
 *
 * @param temperature degrees Celsius (T1H)
 * @param humidity    percent (REH)
 * @param windSpeed   m/s (WSD)
 * @param pty         precipitation type code (PTY)
 */
public record Observation(LocalDateTime observedAt, Double temperature, Integer humidity, Double windSpeed, Integer pty) {
}
