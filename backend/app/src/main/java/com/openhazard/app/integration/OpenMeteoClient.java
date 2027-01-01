package com.openhazard.app.integration;

import com.fasterxml.jackson.annotation.JsonProperty;
import com.openhazard.app.dto.OpenMeteoResponseDTO;
import com.openhazard.app.worker.EnvironmentalDataProvider;
import org.springframework.web.client.RestClientResponseException;
import org.springframework.web.client.RestClientException;
import lombok.Data;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestClient;

import java.math.BigDecimal;
import java.util.Optional;

@Component
@Slf4j
public class OpenMeteoClient implements EnvironmentalDataProvider {

    private final RestClient weatherClient;
    private final RestClient airQualityClient;
    private static final BigDecimal MIN_LAT = BigDecimal.valueOf(-90);
    private static final BigDecimal MAX_LAT = BigDecimal.valueOf(90);
    private static final BigDecimal MIN_LON = BigDecimal.valueOf(-180);
    private static final BigDecimal MAX_LON = BigDecimal.valueOf(180);

    public OpenMeteoClient(RestClient.Builder restClientBuilder) {
        this.weatherClient = restClientBuilder
                .baseUrl("https://api.open-meteo.com/v1")
                .build();

        this.airQualityClient = restClientBuilder
                .baseUrl("https://air-quality-api.open-meteo.com/v1")
                .build();
    }

    public Optional<OpenMeteoResponseDTO> fetchCurrentWeather(BigDecimal latitude, BigDecimal longitude) {
        OpenMeteoResponseDTO weatherResponse = null;
        if (latitude == null || longitude == null
                || latitude.compareTo(MIN_LAT) < 0 || latitude.compareTo(MAX_LAT) > 0
                || longitude.compareTo(MIN_LON) < 0 || longitude.compareTo(MAX_LON) > 0) {
            log.warn("Rejected invalid coordinates for Open-Meteo call: lat={}, lon={}", latitude, longitude);
            return Optional.empty();
        }

        try {
            // Fetch Weather Data (Temperature, Humidity, Precipitation)
            weatherResponse = weatherClient.get()
                    .uri(uriBuilder -> uriBuilder
                            .path("/forecast")
                            .queryParam("latitude", latitude)
                            .queryParam("longitude", longitude)
                            .queryParam("current", "temperature_2m,relative_humidity_2m,precipitation")
                            .queryParam("hourly", "temperature_2m,precipitation")
                            .queryParam("past_hours", 24)
                            .queryParam("forecast_hours", 0)
                            .queryParam("timezone", "Asia/Colombo")
                            .build())
                    .retrieve()
                    .body(OpenMeteoResponseDTO.class);

        } catch (RestClientResponseException ex) {

            log.warn(
                    "Weather API returned HTTP {} for coordinates ({}, {}).",
                    ex.getStatusCode().value(),
                    latitude,
                    longitude
            );

            return Optional.empty();

        } catch (RestClientException ex) {

            log.error(
                    "Weather API communication failure for coordinates ({}, {}).",
                    latitude,
                    longitude,
                    ex
            );

            return Optional.empty();
        }

        try {
            // Fetch Air Quality Data 
            AirQualityApiResponse airResponse = airQualityClient.get()
                    .uri(uriBuilder -> uriBuilder
                            .path("/air-quality")
                            .queryParam("latitude", latitude)
                            .queryParam("longitude", longitude)
                            .queryParam("current", "us_aqi,pm2_5")
                            .queryParam("timezone", "Asia/Colombo")
                            .build())
                    .retrieve()
                    .body(AirQualityApiResponse.class);

            // Merge Air Quality 
            if (weatherResponse != null && airResponse != null && airResponse.getCurrent() != null) {
                OpenMeteoResponseDTO.CurrentAirQuality airQuality = new OpenMeteoResponseDTO.CurrentAirQuality();
                airQuality.setUsAqi(airResponse.getCurrent().getUsAqi());
                airQuality.setPm25(airResponse.getCurrent().getPm25());

                weatherResponse.setCurrentAirQuality(airQuality);
            }
        } catch (RestClientResponseException ex) {

            log.warn(
                    "Air quality API returned HTTP {} for coordinates ({}, {}). Continuing with weather data.",
                    ex.getStatusCode().value(),
                    latitude,
                    longitude
            );

        } catch (RestClientException ex) {

            log.warn(
                    "Air quality API communication failure for coordinates ({}, {}). Continuing with weather data.",
                    latitude,
                    longitude,
                    ex
            );
        }

        return Optional.ofNullable(weatherResponse);
    }

    @Data
    public static class AirQualityApiResponse {
        private AirQualityCurrent current;

        @Data
        public static class AirQualityCurrent {
            @JsonProperty("us_aqi")
            private Integer usAqi;

            @JsonProperty("pm2_5")
            private Double pm25;
        }
    }
}