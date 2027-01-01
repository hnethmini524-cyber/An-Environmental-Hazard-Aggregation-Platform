package com.openhazard.app.mapper;

import org.springframework.stereotype.Component;

import com.openhazard.app.dto.AlertDTO;
import com.openhazard.app.entities.Alert;

@Component
public class AlertMapper {

    public AlertDTO toDTO(Alert alert) {

        return AlertDTO.builder()
                .id(alert.getId())
                .locationName(alert.getLocation().getName())
                .hazardType(alert.getHazardType())
                .severity(alert.getSeverity())
                .message(alert.getMessage())
                .createdAt(alert.getCreatedAt())
                .build();
    }
}