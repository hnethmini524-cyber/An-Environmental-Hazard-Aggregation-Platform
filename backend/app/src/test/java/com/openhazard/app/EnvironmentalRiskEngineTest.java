package com.openhazard.app;

import com.openhazard.app.service.EnvironmentalRiskEngine;
import static org.junit.jupiter.api.Assertions.*;
import org.junit.jupiter.api.Test;

class EnvironmentalRiskEngineTest {

    private final EnvironmentalRiskEngine engine =
            new EnvironmentalRiskEngine();

    @Test
    void shouldCalculateColomboHeatIndex() {

        Double result =
                engine.calculateHeatIndexCelsius(28.0, 84.0);

        assertNotNull(result);
        assertEquals(33, Math.round(result));
    }

    @Test
    void shouldCalculateMuggyColomboHeatIndex() {

        Double result =
                engine.calculateHeatIndexCelsius(32.0, 70.0);

        assertNotNull(result);
        assertEquals(40, Math.round(result));
    }

    @Test
    void shouldCalculateLatestColomboHeatIndex() {

        Double result =
                engine.calculateHeatIndexCelsius(27.6, 86.0);

        assertNotNull(result);
        assertEquals(32, Math.round(result));
    }

    @Test
    void shouldReturnNullWhenTemperatureIsMissing() {

        assertNull(
                engine.calculateHeatIndexCelsius(null, 84.0)
        );
    }

    @Test
    void shouldReturnNullWhenHumidityIsMissing() {

        assertNull(
                engine.calculateHeatIndexCelsius(28.0, null)
        );
    }

    @Test
    void shouldReturnNullForInvalidHumidity() {

        assertNull(
                engine.calculateHeatIndexCelsius(28.0, 110.0)
        );
    }

    @Test
    void shouldReturnNullForInvalidTemperature() {

        assertNull(
                engine.calculateHeatIndexCelsius(70.0, 80.0)
        );
    }
}

