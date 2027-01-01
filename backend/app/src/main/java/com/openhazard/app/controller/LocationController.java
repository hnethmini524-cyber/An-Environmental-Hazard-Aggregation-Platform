package com.openhazard.app.controller;

import jakarta.validation.constraints.DecimalMax;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.*;

import com.openhazard.app.dto.LocationDetailDTO;
import com.openhazard.app.dto.LocationOverviewDTO;
import com.openhazard.app.service.EnvironmentalService;
import com.openhazard.app.service.LocationDataOrchestrationService;

import java.math.BigDecimal;
import java.util.List;

@RestController
@RequestMapping("/api/v1/locations")
@RequiredArgsConstructor
@Validated
public class LocationController {

    private static final String LOCATION_NAME_REGEX = "^[\\p{L}0-9 ,.'-]+$";

    private final EnvironmentalService environmentalService;
    private final LocationDataOrchestrationService locationDataOrchestrationService;

    @GetMapping
    public List<LocationOverviewDTO> getAllLocationsOverview() {
        return environmentalService.getAllLocationsOverview().getLocations();
    }

    @GetMapping("/{name}")
    public ResponseEntity<LocationDetailDTO> getLocationDetails(
            @PathVariable
            @NotBlank(message = "Location name is required")
            @Size(min = 2, max = 80,
                    message = "Location name must be between 2 and 80 characters")
            @Pattern(regexp = LOCATION_NAME_REGEX,
                    message = "Location name contains invalid characters")
            String name) {

        return ResponseEntity.ok(
                locationDataOrchestrationService.getLocationDetails(name.trim())
        );
    }

    @GetMapping("/explore")
    public ResponseEntity<LocationDetailDTO> exploreLocation(
            @RequestParam
            @NotBlank(message = "Location name is required")
            @Size(min = 2, max = 80, message = "Location name must be between 2 and 80 characters")
            @Pattern(regexp = LOCATION_NAME_REGEX, message = "Location name contains invalid characters")
            String name,
            @RequestParam
            @DecimalMin(value = "-90.0", message = "Latitude must be >= -90")
            @DecimalMax(value = "90.0", message = "Latitude must be <= 90")
            BigDecimal latitude,
            @RequestParam
            @DecimalMin(value = "-180.0", message = "Longitude must be >= -180")
            @DecimalMax(value = "180.0", message = "Longitude must be <= 180")
            BigDecimal longitude) {

        return ResponseEntity.ok(
                environmentalService.exploreLocationOnDemand(name.trim(), latitude, longitude)
        );
    }
}