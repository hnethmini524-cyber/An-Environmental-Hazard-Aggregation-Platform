package com.openhazard.app.service;

import com.openhazard.app.dto.*;
import com.openhazard.app.entities.EnvironmentalRecord;
import com.openhazard.app.entities.Location;
import com.openhazard.app.enums.RiskLevel;
import com.openhazard.app.mapper.EnvironmentalRecordMapper;
import com.openhazard.app.repository.EnvironmentalRecordRepository;
import com.openhazard.app.repository.LocationRepository;
import com.openhazard.app.worker.EnvironmentalDataProvider;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.cache.annotation.Cacheable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import java.math.BigDecimal;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.*;
import java.util.function.Function;
import java.util.stream.Collectors;

@Service
@RequiredArgsConstructor
@Slf4j
public class EnvironmentalService {

    private final LocationRepository locationRepository;
    private final EnvironmentalRecordRepository recordRepository;
    private final AdvisoryService advisoryService;
    private final EnvironmentalRecordMapper recordMapper;
    private final OpenMeteoNormalizer normalizer;
    private final EnvironmentalRiskEngine riskEngine;
    private final EnvironmentalDataProvider dataProvider;

    @Cacheable(value = "locations-overview")
    @Transactional(readOnly = true)
    public LocationOverviewListResponse getAllLocationsOverview() {
        List<Location> monitoredLocations = locationRepository.findByIsActiveTrueAndIsMonitoredTrue();
        List<Long> locationIds = monitoredLocations.stream().map(Location::getId).toList();

        // Optimized single DB call for all latest records (Solves N+1 Query Problem)
        Map<Long, EnvironmentalRecord> latestRecordMap =
                locationIds.isEmpty()
                        ? Map.of()
                        : recordRepository.findLatestRecordsForLocations(locationIds)
                                .stream()
                                .collect(Collectors.toMap(
                                        r -> r.getLocation().getId(),
                                        Function.identity()
                                ));

        List<LocationOverviewDTO> dtos = monitoredLocations.stream().map(location -> {
            EnvironmentalRecord latest = latestRecordMap.get(location.getId());

            return LocationOverviewDTO.builder()
                    .id(location.getId())
                    .name(location.getName())
                    .district(location.getDistrict())
                    .latitude(location.getLatitude())
                    .longitude(location.getLongitude())
                    .overallRisk(latest != null ? latest.getOverallRisk() : RiskLevel.UNKNOWN)
                    .heatRisk(latest != null ? latest.getHeatRisk() : RiskLevel.UNKNOWN)
                    .airQualityRisk(latest != null ? latest.getAirQualityRisk() : RiskLevel.UNKNOWN)
                    .floodRisk(latest != null ? latest.getFloodRisk() : RiskLevel.UNKNOWN)
                    .updatedAt(latest != null ? latest.getRecordedAt() : null)
                    .build();
        }).toList();

        return new LocationOverviewListResponse(dtos);
    }

    public LocationDetailDTO exploreLocationOnDemand(String name, BigDecimal latitude, BigDecimal longitude) {
        Optional<OpenMeteoResponseDTO> rawMeteo = dataProvider.fetchCurrentWeather(latitude, longitude);
        NormalizedEnvironmentData normalized = rawMeteo
                .map(normalizer::normalize)
                .orElseGet(() -> NormalizedEnvironmentData.builder().timestamp(Instant.now()).build());

        RiskAssessmentResult riskResult = riskEngine.evaluate(normalized);

        EnvironmentalRecordDTO currentRecord = recordMapper.toDTO(normalized, riskResult);
        SafetyAdvisoryDTO aiAdvisory = advisoryService.generateAdvisory(name, currentRecord);

        List<EnvironmentalRecordDTO> history = rawMeteo
                .map(recordMapper::toHourlyHistory)
                .filter(list -> !list.isEmpty())
                .orElseGet(() -> List.of(currentRecord));

        return LocationDetailDTO.builder()
                .name(name)
                .district("Explored Area")
                .latitude(latitude)
                .longitude(longitude)
                .currentRecord(currentRecord)
                .history(history)
                .aiAdvisory(aiAdvisory)
                .build();
    }

    @Transactional(readOnly = true)
    public LocationDetailDTO getLocationDetails(Location location) {

        EnvironmentalRecord latest = recordRepository
                .findTopByLocationIdOrderByRecordedAtDesc(location.getId())
                .orElse(null);

        Instant last24Hours = Instant.now().minus(24, ChronoUnit.HOURS);

        List<EnvironmentalRecord> history =
                recordRepository.findHistoricalTrends(location.getId(), last24Hours);

        EnvironmentalRecordDTO recordDTO = latest != null
                ? recordMapper.toDTO(latest)
                : recordMapper.unavailableRecord();

        SafetyAdvisoryDTO aiAdvisory =
                advisoryService.generateAdvisory(location.getName(), recordDTO);

        return LocationDetailDTO.builder()
                .id(location.getId())
                .name(location.getName())
                .district(location.getDistrict())
                .latitude(location.getLatitude())
                .longitude(location.getLongitude())
                .currentRecord(recordDTO)
                .history(history.stream().map(recordMapper::toDTO).toList())
                .aiAdvisory(aiAdvisory)
                .build();
    }
}