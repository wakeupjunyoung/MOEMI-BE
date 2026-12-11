package com.example.moemi.common.web;

import java.util.regex.Pattern;

/**
 * Identifies the app installation that owns per-user data, sent as the {@value #HEADER} header.
 * Stands in for a user account until a login feature exists, so it must not be guessable: the app
 * generates a random UUID once per installation and sends it on every request.
 */
public record DeviceId(String value) {

    public static final String HEADER = "X-Device-Id";
    public static final int MIN_LENGTH = 16;
    public static final int MAX_LENGTH = 64;
    /** Letters, digits, '-' and '_', e.g. a UUID such as {@code 3f2b8c1e-9d4a-4f6b-8a1e-2c7d5e9f0a13}. */
    public static final Pattern FORMAT = Pattern.compile("^[A-Za-z0-9_-]{" + MIN_LENGTH + "," + MAX_LENGTH + "}$");
}
