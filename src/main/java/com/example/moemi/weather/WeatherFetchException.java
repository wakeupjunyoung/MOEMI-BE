package com.example.moemi.weather;

/**
 * KMA could not be reached or answered with an error. The message must not contain the service key.
 */
public class WeatherFetchException extends RuntimeException {

    public WeatherFetchException(String message) {
        super(message);
    }
}
