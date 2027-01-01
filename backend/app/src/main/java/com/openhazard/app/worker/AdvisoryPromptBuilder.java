package com.openhazard.app.worker;

import org.springframework.stereotype.Component;

import com.openhazard.app.dto.EnvironmentalRecordDTO;

@Component
public class AdvisoryPromptBuilder {

    public String buildPrompt(
            String locationName,
            EnvironmentalRecordDTO record) {

        return String.format("""
                You are an emergency environmental hazard response AI for Sri Lanka.

                Analyze the following weather and risk metrics for location '%s':

                - Temperature: %s °C
                - Humidity: %s %%
                - Air Quality (AQI): %s
                - Rainfall: %s mm/hr
                - Overall Risk Level: %s
                - Heat Risk: %s
                - Air Quality Risk: %s
                - Flood Risk: %s

                SAFETY CONSTRAINTS:

                - Use only the environmental measurements and risk levels provided.
                - Never invent measurements, locations, river names, official warnings,
                  evacuation orders, or government announcements.
                - Do not claim that an area is safe when data is missing.
                - Do not issue evacuation instructions unless an official evacuation
                  order has been provided in the input.
                - Recommend following official Sri Lankan authorities, including the
                  Disaster Management Centre, for emergency instructions.
                - If a measurement is unavailable, do not infer its value.
                - Do not provide medical diagnoses or unsupported predictions.
                - Keep the headline under 180 characters.
                - Provide exactly three concise action steps.
                - Keep each action step under 240 characters.
                - Do not include HTML, Markdown formatting, URLs, or additional sections.

                Provide concise, actionable public safety guidance.

                Format your response STRICTLY as follows:

                HEADLINE: [One sentence summary]

                ACTIONS: [3 bullet points separated by pipe '|' symbol]

                Example output format:

                HEADLINE: Severe rainfall in Ratnapura increases immediate localized flash flood risks.

                ACTIONS: Avoid crossing low-lying river paths near Kalu Ganga.|Prepare emergency power supplies and move valuable items to higher ground.|Stay tuned to local disaster management alerts for evacuation notices.
                """,

                locationName,
                valueOrNA(record.getTemperatureCelsius()),
                valueOrNA(record.getHumidityPercentage()),
                valueOrNA(record.getAqiValue()),
                valueOrNA(record.getRainfallMmPerHour()),
                valueOrNA(record.getOverallRisk()),
                valueOrNA(record.getHeatRisk()),
                valueOrNA(record.getAirQualityRisk()),
                valueOrNA(record.getFloodRisk())
        );
    }

    private String valueOrNA(Object value) {
        return value != null ? value.toString() : "N/A";
    }
}
