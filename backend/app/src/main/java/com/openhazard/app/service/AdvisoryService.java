package com.openhazard.app.service;

import com.openhazard.app.dto.EnvironmentalRecordDTO;
import com.openhazard.app.dto.SafetyAdvisoryDTO;
import com.openhazard.app.worker.AdvisoryPromptBuilder;
import com.openhazard.app.worker.AdvisoryResponseParser;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.ai.chat.client.ChatClient;
import org.springframework.cache.annotation.Cacheable;
import org.springframework.stereotype.Service;
import java.util.List;

@Service
@RequiredArgsConstructor
@Slf4j
public class AdvisoryService {

    private final ChatClient.Builder chatClientBuilder;
    private final AdvisoryPromptBuilder promptBuilder;
    private final AdvisoryResponseParser responseParser;

    @Cacheable(
        value = "safety-advisories",
        key = """
            #locationName + ':' +
            #record.recordedAt + ':' +
            #record.temperatureCelsius + ':' +
            #record.humidityPercentage + ':' +
            #record.aqiValue + ':' +
            #record.rainfallMmPerHour + ':' +
            #record.riverLevelMeters + ':' +
            #record.heatRisk + ':' +
            #record.airQualityRisk + ':' +
            #record.floodRisk + ':' +
            #record.overallRisk
            """
    )
    public SafetyAdvisoryDTO generateAdvisory(
            String locationName,
            EnvironmentalRecordDTO record) {

        log.info("Generating GenAI safety advisory for location: {}", locationName);

        try {
            String prompt = promptBuilder.buildPrompt(locationName, record);

            ChatClient chatClient = chatClientBuilder.build();

            String response = chatClient.prompt()
                    .user(prompt)
                    .call()
                    .content();

            return responseParser.parse(locationName, response);

        } catch (Exception e) {

            log.error(
                    "Failed to generate GenAI advisory for {}. Using fallback. Cause: {}",
                    locationName,
                    e.getMessage(),
                    e
            );

            return fallbackAdvisory(locationName, record);
        }
    }

    private SafetyAdvisoryDTO fallbackAdvisory(
            String locationName,
            EnvironmentalRecordDTO record) {

        String riskLevel = record.getOverallRisk() != null
                ? record.getOverallRisk().toString()
                : "UNKNOWN";

        return SafetyAdvisoryDTO.builder()
                .locationName(locationName)
                .summaryHeadline(
                        "AI advisory is temporarily unavailable for "
                                + locationName
                                + ". Current recorded risk level: "
                                + riskLevel
                )
                .keyActionSteps(List.of(
                        "Follow official safety instructions from the Sri Lanka Disaster Management Centre.",
                        "Check local environmental conditions before making travel or safety decisions.",
                        "Do not rely on this unavailable AI advisory for emergency decisions."
                ))
                .build();
    }
}
