package com.openhazard.app.worker;

import java.math.BigDecimal;
import java.util.Optional;

import com.openhazard.app.dto.OpenMeteoResponseDTO;

public interface EnvironmentalDataProvider {

    Optional<OpenMeteoResponseDTO> fetchCurrentWeather(
            BigDecimal latitude,
            BigDecimal longitude
    );
}
