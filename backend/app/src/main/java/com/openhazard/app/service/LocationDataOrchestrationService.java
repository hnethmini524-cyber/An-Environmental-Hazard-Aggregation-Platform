package com.openhazard.app.service;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import lombok.RequiredArgsConstructor;

import com.openhazard.app.dto.LocationDetailDTO;
import com.openhazard.app.entities.Location;
import com.openhazard.app.exception.ResourceNotFoundException;
import com.openhazard.app.repository.EnvironmentalRecordRepository;
import com.openhazard.app.repository.LocationRepository;

@Service
@RequiredArgsConstructor
public class LocationDataOrchestrationService {

    private final LocationRepository locationRepository;
    private final EnvironmentalRecordRepository recordRepository;
    private final EnvironmentalIngestionService ingestionService;
    private final EnvironmentalService environmentalService;

    public LocationDetailDTO getLocationDetails(String locationName) {

        Location location = locationRepository
                .findByNameIgnoreCase(locationName)
                .orElseThrow(() ->
                        new ResourceNotFoundException(
                                "Location not found: " + locationName
                        )
                );

        boolean hasRecords = recordRepository
                .findTopByLocationIdOrderByRecordedAtDesc(location.getId())
                .isPresent();

        if (!hasRecords) {
            ingestionService.fetchAndIngestLocationData(location);
        }

        return environmentalService.getLocationDetails(location);
    }
}