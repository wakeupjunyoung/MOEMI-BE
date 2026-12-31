package com.example.moemi.weather.kma;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Test;

class KmaGridTest {

    @Test
    void convertsLatitudeLongitudeToKmaGrid() {
        // Reference cells from KMA's grid table.
        assertThat(KmaGrid.of(37.5665, 126.9780)).isEqualTo(new KmaGrid(60, 127)); // Seoul City Hall
        assertThat(KmaGrid.of(35.1595, 126.8526)).isEqualTo(new KmaGrid(58, 74)); // Gwangju City Hall
    }
}
