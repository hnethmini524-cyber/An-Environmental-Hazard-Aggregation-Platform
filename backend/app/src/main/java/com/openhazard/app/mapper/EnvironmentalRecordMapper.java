package com.openhazard.app.mapper;

import java.time.LocalDateTime;
import java.time.ZoneId;
import java.util.ArrayList;
import java.util.List;

import org.springframework.stereotype.Component;

import com.openhazard.app.dto.EnvironmentalRecordDTO;
import com.openhazard.app.dto.OpenMeteoResponseDTO;
import com.openhazard.app.entities.EnvironmentalRecord;
import com.openhazard.app.dto.NormalizedEnvironmentData;
import com.openhazard.app.dto.RiskAssessmentResult;
import com.openhazard.app.enums.RiskLevel;

@Component
public class EnvironmentalRecordMapper {

    private static final ZoneId SRI_LANKA_ZONE =
            ZoneId.of("Asia/Colombo");

    public EnvironmentalRecordDTO toDTO(EnvironmentalRecord record) {

        return EnvironmentalRecordDTO.builder()
                .temperatureCelsius(record.getTemperatureCelsius())
                .humidityPercentage(record.getHumidityPercentage())
                .aqiValue(record.getAqiValue())
                .rainfallMmPerHour(record.getRainfallMmPerHour())
                .riverLevelMeters(record.getRiverLevelMeters())
                .heatRisk(record.getHeatRisk())
                .airQualityRisk(record.getAirQualityRisk())
                .floodRisk(record.getFloodRisk())
                .overallRisk(record.getOverallRisk())
                .recordedAt(record.getRecordedAt())
                .build();
    }

    public EnvironmentalRecordDTO toDTO(
            NormalizedEnvironmentData data,
            RiskAssessmentResult risk
    ) {

        return EnvironmentalRecordDTO.builder()
                .temperatureCelsius(data.getTemperatureCelsius())
                .humidityPercentage(data.getHumidityPercentage())
                .aqiValue(data.getAqiValue())
                .rainfallMmPerHour(data.getRainfallMmPerHour())
                .riverLevelMeters(data.getRiverLevelMeters())
                .heatRisk(risk.getHeatRisk())
                .airQualityRisk(risk.getAirQualityRisk())
                .floodRisk(risk.getFloodRisk())
                .overallRisk(risk.getOverallRisk())
                .recordedAt(data.getTimestamp())
                .build();
    }

    public List<EnvironmentalRecordDTO> toHourlyHistory(
            OpenMeteoResponseDTO response
    ) {

        List<EnvironmentalRecordDTO> history = new ArrayList<>();

        OpenMeteoResponseDTO.HourlyWeather hourly = response.getHourly();

        if (hourly == null
                || hourly.getTime() == null
                || hourly.getTemperature2m() == null) {
            return history;
        }

        int count = Math.min(
                hourly.getTime().size(),
                hourly.getTemperature2m().size()
        );

        for (int i = 0; i < count; i++) {

            LocalDateTime localTime =
                    LocalDateTime.parse(hourly.getTime().get(i));

            Double rainfall =
                    hourly.getPrecipitation() != null
                            && i < hourly.getPrecipitation().size()
                            ? hourly.getPrecipitation().get(i)
                            : null;

            history.add(EnvironmentalRecordDTO.builder()
                    .recordedAt(localTime.atZone(SRI_LANKA_ZONE).toInstant())
                    .temperatureCelsius(hourly.getTemperature2m().get(i))
                    .rainfallMmPerHour(rainfall)
                    .build());
        }

        return history;
    }

    public EnvironmentalRecordDTO unavailableRecord() {

        return EnvironmentalRecordDTO.builder()
                .heatRisk(RiskLevel.UNKNOWN)
                .airQualityRisk(RiskLevel.UNKNOWN)
                .floodRisk(RiskLevel.UNKNOWN)
                .overallRisk(RiskLevel.UNKNOWN)
                .build();
    }
}