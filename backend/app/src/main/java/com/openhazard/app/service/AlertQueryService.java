package com.openhazard.app.service;
import java.util.List;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import lombok.RequiredArgsConstructor;

import com.openhazard.app.dto.AlertDTO;
import com.openhazard.app.mapper.AlertMapper;
import com.openhazard.app.repository.AlertRepository;

@Service
@RequiredArgsConstructor
public class AlertQueryService {

    private final AlertRepository alertRepository;
    private final AlertMapper alertMapper;

    @Transactional(readOnly = true)
    public List<AlertDTO> getRecentAlerts() {

        return alertRepository.findTop50ByOrderByCreatedAtDesc()
                .stream()
                .map(alertMapper::toDTO)
                .toList();
    }
}