package com.openhazard.app.service;

import com.openhazard.app.dto.AlertDTO;
import com.openhazard.app.dto.NormalizedEnvironmentData;
import com.openhazard.app.dto.RiskAssessmentResult;
import com.openhazard.app.entities.Alert;
import com.openhazard.app.entities.Location;
import com.openhazard.app.enums.HazardType;
import com.openhazard.app.enums.RiskLevel;
import com.openhazard.app.mapper.AlertMapper;
import com.openhazard.app.repository.AlertRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.Locale;

import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.support.TransactionSynchronization;
import org.springframework.transaction.support.TransactionSynchronizationManager;


@Service
@RequiredArgsConstructor
@Slf4j
public class AlertEvaluationService {

    private final AlertRepository alertRepository;
    private final SseAlertService sseAlertService;
    private final AlertMapper alertMapper;
    private final EnvironmentalRiskEngine environmentalRiskEngine;

    @Transactional
    public void processHazardAlerts(
            Location location,
            NormalizedEnvironmentData data,
            RiskAssessmentResult riskResult) {

        if (location == null || data == null || riskResult == null) {
            log.warn("Skipping alert evaluation because required input is missing.");
            return;
        }

        // Evaluate each hazard independently.
        if (isElevated(riskResult.getHeatRisk())) {
            String message = buildHeatMessage(location, data);

            triggerAlert(
                    location,
                    HazardType.HEAT,
                    riskResult.getHeatRisk(),
                    message
            );
        }

        if (isElevated(riskResult.getAirQualityRisk())) {
            String message = buildAirQualityMessage(location, data);

            triggerAlert(
                    location,
                    HazardType.AIR_QUALITY,
                    riskResult.getAirQualityRisk(),
                    message
            );
        }

        if (isElevated(riskResult.getFloodRisk())) {
            String message = buildFloodMessage(location, data);

            triggerAlert(
                    location,
                    HazardType.FLOOD,
                    riskResult.getFloodRisk(),
                    message
            );
        }

        // Preserve the existing overall critical-risk alert.
        if (riskResult.getOverallRisk() == RiskLevel.CRITICAL) {
            String message = buildOverallMessage(location, data);

            triggerAlert(
                    location,
                    HazardType.OVERALL,
                    riskResult.getOverallRisk(),
                    message
            );
        }
    }

    private boolean isElevated(RiskLevel level) {
        return level == RiskLevel.HIGH || level == RiskLevel.CRITICAL;
    }

    private String buildHeatMessage(
            Location location,
            NormalizedEnvironmentData data) {

        StringBuilder message = new StringBuilder(
                "Elevated heat risk in " + location.getName() + "."
        );

        appendMeasurement(
                message,
                "Temperature",
                data.getTemperatureCelsius(),
                "°C"
        );

        appendMeasurement(
                message,
                "Humidity",
                data.getHumidityPercentage(),
                "%"
        );

        // Reuse the same heat-index calculation as the risk engine.
        Double heatIndexCelsius =
                environmentalRiskEngine.calculateHeatIndexCelsius(
                        data.getTemperatureCelsius(),
                        data.getHumidityPercentage()
                );

        if (heatIndexCelsius != null) {
            message.append(" Estimated feels-like temperature: ")
                    .append(Math.round(heatIndexCelsius))
                    .append("°C.");
        }

        return message.toString();
    }

    private String buildAirQualityMessage(
            Location location,
            NormalizedEnvironmentData data) {

        StringBuilder message = new StringBuilder(
                "Elevated air quality risk in " + location.getName() + "."
        );

        if (data.getAqiValue() != null) {
            message.append(" US AQI: ")
                    .append(data.getAqiValue())
                    .append(".");
        }

        return message.toString();
    }

    private String buildFloodMessage(
            Location location,
            NormalizedEnvironmentData data) {

        StringBuilder message = new StringBuilder(
                "Elevated flood risk in " + location.getName() + "."
        );

        appendMeasurement(
                message,
                "Rainfall",
                data.getRainfallMmPerHour(),
                "mm/hr"
        );

        appendMeasurement(
                message,
                "River level",
                data.getRiverLevelMeters(),
                "m"
        );

        return message.toString();
    }

    private String buildOverallMessage(
            Location location,
            NormalizedEnvironmentData data) {

        StringBuilder message = new StringBuilder(
                "Critical combined environmental risk in "
                        + location.getName() + "."
        );

        appendMeasurement(
                message,
                "Temperature",
                data.getTemperatureCelsius(),
                "°C"
        );

        appendMeasurement(
                message,
                "Humidity",
                data.getHumidityPercentage(),
                "%"
        );

        if (data.getAqiValue() != null) {
            message.append(" AQI: ")
                    .append(data.getAqiValue())
                    .append(".");
        }

        appendMeasurement(
                message,
                "Rainfall",
                data.getRainfallMmPerHour(),
                "mm/hr"
        );

        appendMeasurement(
                message,
                "River level",
                data.getRiverLevelMeters(),
                "m"
        );

        return message.toString();
    }

    private void appendMeasurement(
            StringBuilder message,
            String label,
            Double value,
            String unit) {

        if (value != null) {
            message.append(" ")
                    .append(label)
                    .append(": ")
                    .append(String.format(Locale.ROOT, "%.1f", value))
                    .append(unit)
                    .append(".");
        }
    }

    private void triggerAlert(
            Location location,
            HazardType hazardType,
            RiskLevel severity,
            String message) {

        Instant oneHourAgo = Instant.now().minus(1, ChronoUnit.HOURS);

        if (alertRepository.existsByLocationIdAndHazardTypeAndCreatedAtAfter(
                location.getId(),
                hazardType,
                oneHourAgo)) {
            return;
        }

        Alert alert = alertRepository.save(
                Alert.builder()
                        .location(location)
                        .hazardType(hazardType)
                        .severity(severity)
                        .message(message)
                        .build()
        );

        AlertDTO alertDTO = alertMapper.toDTO(alert);

        // Broadcast only after the database transaction commits.
        if (TransactionSynchronizationManager.isActualTransactionActive()
                && TransactionSynchronizationManager.isSynchronizationActive()) {

            TransactionSynchronizationManager.registerSynchronization(
                    new TransactionSynchronization() {
                        @Override
                        public void afterCommit() {
                            sseAlertService.broadcastAlert(alertDTO);
                        }
                    }
            );

        } else {
            // Defensive fallback if this method is ever called without a transaction.
            sseAlertService.broadcastAlert(alertDTO);
        }
    }
}
