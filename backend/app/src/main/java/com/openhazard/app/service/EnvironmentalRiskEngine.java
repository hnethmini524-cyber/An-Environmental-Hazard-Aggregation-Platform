package com.openhazard.app.service;

import com.openhazard.app.dto.NormalizedEnvironmentData;
import com.openhazard.app.dto.RiskAssessmentResult;
import com.openhazard.app.enums.RiskLevel;
import org.springframework.stereotype.Component;


@Component
public class EnvironmentalRiskEngine {

    // Sri Lankan heat-index advisory bands.
    // Mapped to the application's existing RiskLevel enum.
    private static final double HEAT_CAUTION_C = 27.0;
    private static final double HEAT_HIGH_CAUTION_C = 33.0;
    private static final double HEAT_DANGER_C = 42.0;

    // NWS Rothfusz regression threshold.
    private static final double HEAT_INDEX_THRESHOLD_F = 80.0;

    // US AQI thresholds (Open-Meteo us_aqi).
    private static final int AQI_MODERATE = 101;
    private static final int AQI_HIGH = 151;
    private static final int AQI_CRITICAL = 201;
    private static final int AQI_MAX = 500;

    /**
     * Evaluates environmental measurements and produces risk levels.
     *
     * Flood risk is currently inactive and excluded from overall risk.
     * Its calculation method is retained for future implementation.
     */
    public RiskAssessmentResult evaluate(NormalizedEnvironmentData data) {

        if (data == null) {
            return unknownAssessment();
        }

        RiskLevel heatRisk = calculateHeatRisk(
                data.getTemperatureCelsius(),
                data.getHumidityPercentage()
        );

        RiskLevel airQualityRisk = calculateAirQualityRisk(
                data.getAqiValue()
        );

        // Flood assessment is intentionally inactive for now.
        RiskLevel floodRisk = RiskLevel.UNKNOWN;

        // Overall risk considers only active assessments.
        RiskLevel overallRisk = RiskLevel.max(
                heatRisk,
                airQualityRisk
        );

        return RiskAssessmentResult.builder()
                .heatRisk(heatRisk)
                .airQualityRisk(airQualityRisk)
                .floodRisk(floodRisk)
                .overallRisk(overallRisk)
                .build();
    }

    /**
     * Calculates heat risk using temperature and relative humidity.
     */
    private RiskLevel calculateHeatRisk(
            Double temperatureCelsius,
            Double humidityPercentage) {

        Double heatIndexCelsius = calculateHeatIndexCelsius(
                temperatureCelsius,
                humidityPercentage
        );

        if (heatIndexCelsius == null) {
            return RiskLevel.UNKNOWN;
        }

        // Match the advisory calculator's whole-degree classification.
        long roundedHeatIndex = Math.round(heatIndexCelsius);

        if (roundedHeatIndex >= HEAT_DANGER_C) {
            return RiskLevel.CRITICAL;
        }

        if (roundedHeatIndex >= HEAT_HIGH_CAUTION_C) {
            return RiskLevel.HIGH;
        }

        if (roundedHeatIndex >= HEAT_CAUTION_C) {
            return RiskLevel.MODERATE;
        }

        return RiskLevel.LOW;
    }

    /**
     * Calculates the estimated heat index in Celsius.
     *
     * Public so other application services can reuse the same
     * calculation without duplicating the formula.
     *
     * Returns null when the supplied measurements are unavailable
     * or invalid.
     */
    public Double calculateHeatIndexCelsius(
            Double temperatureCelsius,
            Double humidityPercentage) {

        if (temperatureCelsius == null || humidityPercentage == null) {
            return null;
        }

        if (!Double.isFinite(temperatureCelsius)
                || temperatureCelsius < -50.0
                || temperatureCelsius > 60.0) {
            return null;
        }

        if (!Double.isFinite(humidityPercentage)
                || humidityPercentage < 0.0
                || humidityPercentage > 100.0) {
            return null;
        }

        double temperatureF = celsiusToFahrenheit(temperatureCelsius);
        double relativeHumidity = humidityPercentage;

        // Preliminary Steadman calculation.
        double preliminaryHeatIndex =
                0.5 * (temperatureF + 61.0
                        + ((temperatureF - 68.0) * 1.2)
                        + (relativeHumidity * 0.094));

        double averageHeatIndex =
                (preliminaryHeatIndex + temperatureF) / 2.0;

        // When the average is below 80°F, use the average itself.
        if (averageHeatIndex < HEAT_INDEX_THRESHOLD_F) {
            return fahrenheitToCelsius(averageHeatIndex);
        }

        // NWS Rothfusz regression.
        double heatIndexF =
                -42.379
                + (2.04901523 * temperatureF)
                + (10.14333127 * relativeHumidity)
                - (0.22475541 * temperatureF * relativeHumidity)
                - (0.00683783 * temperatureF * temperatureF)
                - (0.05481717 * relativeHumidity * relativeHumidity)
                + (0.00122874 * temperatureF * temperatureF * relativeHumidity)
                + (0.00085282 * temperatureF * relativeHumidity * relativeHumidity)
                - (0.00000199 * temperatureF * temperatureF
                        * relativeHumidity * relativeHumidity);

        // Low-humidity adjustment.
        if (relativeHumidity < 13.0
                && temperatureF >= 80.0
                && temperatureF <= 112.0) {

            double adjustment =
                    ((13.0 - relativeHumidity) / 4.0)
                    * Math.sqrt(
                            (17.0 - Math.abs(temperatureF - 95.0)) / 17.0
                    );

            heatIndexF -= adjustment;
        }

        // High-humidity adjustment.
        else if (relativeHumidity > 85.0
                && temperatureF >= 80.0
                && temperatureF <= 87.0) {

            double adjustment =
                    ((relativeHumidity - 85.0) / 10.0)
                    * ((87.0 - temperatureF) / 5.0);

            heatIndexF += adjustment;
        }

        if (!Double.isFinite(heatIndexF)) {
            return null;
        }

        double heatIndexCelsius = fahrenheitToCelsius(heatIndexF);

        return Double.isFinite(heatIndexCelsius)
                ? heatIndexCelsius
                : null;
    }

    /**
     * Evaluates air-quality risk using US AQI values.
     */
    private RiskLevel calculateAirQualityRisk(Integer aqi) {

        if (aqi == null || aqi < 0 || aqi > AQI_MAX) {
            return RiskLevel.UNKNOWN;
        }

        if (aqi >= AQI_CRITICAL) {
            return RiskLevel.CRITICAL;
        }

        if (aqi >= AQI_HIGH) {
            return RiskLevel.HIGH;
        }

        if (aqi >= AQI_MODERATE) {
            return RiskLevel.MODERATE;
        }

        return RiskLevel.LOW;
    }

    /**
     * Retained for future flood-risk implementation.
     * Currently not called by evaluate().
     */
    @SuppressWarnings("unused")
    private RiskLevel calculateFloodRisk(
            Double rainfallMmPerHour,
            Double riverLevelMeters) {

        if (rainfallMmPerHour == null && riverLevelMeters == null) {
            return RiskLevel.UNKNOWN;
        }

        RiskLevel rainfallRisk = RiskLevel.UNKNOWN;
        RiskLevel riverRisk = RiskLevel.UNKNOWN;

        if (rainfallMmPerHour != null
                && Double.isFinite(rainfallMmPerHour)
                && rainfallMmPerHour >= 0.0) {

            if (rainfallMmPerHour >= 50.0) {
                rainfallRisk = RiskLevel.CRITICAL;
            } else if (rainfallMmPerHour >= 25.0) {
                rainfallRisk = RiskLevel.HIGH;
            } else if (rainfallMmPerHour >= 10.0) {
                rainfallRisk = RiskLevel.MODERATE;
            } else {
                rainfallRisk = RiskLevel.LOW;
            }
        }

        if (riverLevelMeters != null
                && Double.isFinite(riverLevelMeters)
                && riverLevelMeters >= 0.0) {

            if (riverLevelMeters >= 6.0) {
                riverRisk = RiskLevel.CRITICAL;
            } else if (riverLevelMeters >= 4.0) {
                riverRisk = RiskLevel.HIGH;
            } else if (riverLevelMeters >= 2.5) {
                riverRisk = RiskLevel.MODERATE;
            } else {
                riverRisk = RiskLevel.LOW;
            }
        }

        return RiskLevel.max(rainfallRisk, riverRisk);
    }

    /**
     * Returns an assessment where all risk categories are unknown.
     */
    private RiskAssessmentResult unknownAssessment() {

        return RiskAssessmentResult.builder()
                .heatRisk(RiskLevel.UNKNOWN)
                .airQualityRisk(RiskLevel.UNKNOWN)
                .floodRisk(RiskLevel.UNKNOWN)
                .overallRisk(RiskLevel.UNKNOWN)
                .build();
    }

    private double celsiusToFahrenheit(double celsius) {
        return (celsius * 9.0 / 5.0) + 32.0;
    }

    private double fahrenheitToCelsius(double fahrenheit) {
        return (fahrenheit - 32.0) * 5.0 / 9.0;
    }
}
