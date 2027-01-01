package com.openhazard.app.service;

import java.time.Instant;
import java.util.Optional;

import org.springframework.cache.annotation.CacheEvict;
import org.springframework.stereotype.Service;

import com.openhazard.app.dto.NormalizedEnvironmentData;
import com.openhazard.app.dto.OpenMeteoResponseDTO;
import com.openhazard.app.dto.RiskAssessmentResult;
import com.openhazard.app.entities.EnvironmentalRecord;
import com.openhazard.app.entities.Location;
import com.openhazard.app.integration.OpenMeteoClient;
import com.openhazard.app.repository.EnvironmentalRecordRepository;
import com.openhazard.app.worker.EnvironmentalDataProvider;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.transaction.annotation.Transactional;

@Service
@RequiredArgsConstructor
@Slf4j
public class EnvironmentalIngestionService {

    private final EnvironmentalRecordRepository recordRepository;
    private final EnvironmentalDataProvider dataProvider;
    private final OpenMeteoNormalizer normalizer;
    private final EnvironmentalRiskEngine riskEngine;
    private final AlertEvaluationService alertEvaluationService;

    @Transactional
    @CacheEvict(value = "locations-overview", allEntries = true)
    public EnvironmentalRecord fetchAndIngestLocationData(Location location) {

        log.info("Ingesting environmental data for location: {}", location.getName());

        Optional<OpenMeteoResponseDTO> rawMeteo =
        		dataProvider.fetchCurrentWeather(
                        location.getLatitude(),
                        location.getLongitude()
                );

        if (rawMeteo.isEmpty()) {
            log.warn(
                    "No environmental data received for location: {}. Skipping ingestion.",
                    location.getName()
            );
            return null;
        }

        NormalizedEnvironmentData normalized =
                normalizer.normalize(rawMeteo.get());

        if (!hasAvailableMeasurements(normalized)) {
            log.warn(
                    "No valid environmental measurements received for location: {}. Skipping ingestion.",
                    location.getName()
            );
            return null;
        }

        RiskAssessmentResult riskResult = riskEngine.evaluate(normalized);

        EnvironmentalRecord record = EnvironmentalRecord.builder()
                .location(location)
                .temperatureCelsius(normalized.getTemperatureCelsius())
                .humidityPercentage(normalized.getHumidityPercentage())
                .aqiValue(normalized.getAqiValue())
                .rainfallMmPerHour(normalized.getRainfallMmPerHour())
                .riverLevelMeters(normalized.getRiverLevelMeters())
                .heatRisk(riskResult.getHeatRisk())
                .airQualityRisk(riskResult.getAirQualityRisk())
                .floodRisk(riskResult.getFloodRisk())
                .overallRisk(riskResult.getOverallRisk())
                .recordedAt(
                        normalized.getTimestamp() != null
                                ? normalized.getTimestamp()
                                : Instant.now()
                )
                .build();

        EnvironmentalRecord savedRecord = recordRepository.save(record);

        alertEvaluationService.processHazardAlerts(
                location,
                normalized,
                riskResult
        );

        return savedRecord;
    }

    private boolean hasAvailableMeasurements(NormalizedEnvironmentData data) {

        return data.getTemperatureCelsius() != null
                || data.getHumidityPercentage() != null
                || data.getAqiValue() != null
                || data.getRainfallMmPerHour() != null
                || data.getRiverLevelMeters() != null;
    }
}