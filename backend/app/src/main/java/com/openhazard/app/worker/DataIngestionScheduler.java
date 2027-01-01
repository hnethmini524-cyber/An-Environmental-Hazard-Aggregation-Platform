package com.openhazard.app.worker;

import com.openhazard.app.entities.Location;
import com.openhazard.app.repository.LocationRepository;
import com.openhazard.app.service.EnvironmentalIngestionService;
import com.openhazard.app.service.EnvironmentalService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.scheduling.annotation.EnableScheduling;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;
import org.springframework.context.event.EventListener;
import org.springframework.boot.context.event.ApplicationReadyEvent;

import java.util.List;

@Component
@EnableScheduling
@RequiredArgsConstructor
@Slf4j
public class DataIngestionScheduler {

    private static final long INGESTION_INTERVAL_MS = 900_000L;

    private final LocationRepository locationRepository;
    private final EnvironmentalIngestionService ingestionService;

    // Wait 15 minutes after the previous cycle finishes.
    @Scheduled(fixedDelay = INGESTION_INTERVAL_MS)
    public void scheduleEnvironmentalDataIngestion() {

        log.info("Starting scheduled environmental data ingestion cycle...");

        List<Location> activeLocations =
                locationRepository.findByIsActiveTrueAndIsMonitoredTrue();

        if (activeLocations.isEmpty()) {
            log.info("No active monitored locations found. Skipping ingestion.");
            return;
        }

        int successfulAttempts = 0;
        int failedAttempts = 0;

        // Process locations sequentially to avoid overwhelming Open-Meteo.
        for (Location location : activeLocations) {
            try {
                log.info("Starting ingestion for location: {}", location.getName());

                ingestionService.fetchAndIngestLocationData(location);

                successfulAttempts++;

            } catch (Exception ex) {
                failedAttempts++;

                log.error(
                        "Ingestion failed for location: {}",
                        location.getName(),
                        ex
                );
            }
        }

        log.info(
                "Ingestion cycle completed. Total locations: {}, successful attempts: {}, failed attempts: {}",
                activeLocations.size(),
                successfulAttempts,
                failedAttempts
        );
    }
}