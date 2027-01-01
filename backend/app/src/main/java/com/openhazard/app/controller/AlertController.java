package com.openhazard.app.controller;

import com.openhazard.app.dto.AlertDTO;
import com.openhazard.app.entities.Alert;
import com.openhazard.app.repository.AlertRepository;
import com.openhazard.app.service.AlertQueryService;
import com.openhazard.app.service.SseAlertService;

import lombok.RequiredArgsConstructor;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.servlet.mvc.method.annotation.SseEmitter;

import java.util.List;

@RestController
@RequestMapping("/api/v1/alerts")
@RequiredArgsConstructor
public class AlertController {

    private final SseAlertService sseAlertService;
    private final AlertQueryService alertQueryService;

    @GetMapping(value = "/stream", produces = MediaType.TEXT_EVENT_STREAM_VALUE)
    public SseEmitter subscribeToAlerts() {
        return sseAlertService.subscribe();
    }

    @GetMapping
    public ResponseEntity<List<AlertDTO>> getRecentAlerts() {
        return ResponseEntity.ok(alertQueryService.getRecentAlerts());
    }
}