package com.openhazard.app.worker;
import java.util.Arrays;
import java.util.List;
import java.util.regex.Pattern;
import org.springframework.stereotype.Component;
import com.openhazard.app.dto.SafetyAdvisoryDTO;

@Component
public class AdvisoryResponseParser {

    private static final int MAX_HEADLINE_LENGTH = 180;
    private static final int MAX_ACTION_LENGTH = 240;

    private static final Pattern UNSAFE_CONTENT = Pattern.compile(
            "(?i)<[^>]*>|https?://|www\\.|\\bguaranteed\\b|\\b100% safe\\b"
    );

    public SafetyAdvisoryDTO parse(
            String locationName,
            String rawResponse) {

        if (rawResponse == null || rawResponse.isBlank()) {
            throw new IllegalArgumentException("Empty AI response");
        }

        String headline = null;
        String actionsRaw = null;

        for (String line : rawResponse.split("\\R")) {

            String trimmed = line.trim();

            if (trimmed.startsWith("HEADLINE:")) {
                headline = trimmed.substring("HEADLINE:".length()).trim();
            }

            if (trimmed.startsWith("ACTIONS:")) {
                actionsRaw = trimmed.substring("ACTIONS:".length()).trim();
            }
        }

        validateHeadline(headline);

        if (actionsRaw == null || actionsRaw.isBlank()) {
            throw new IllegalArgumentException("Missing AI actions");
        }

        List<String> actions = Arrays.stream(actionsRaw.split("\\|"))
                .map(String::trim)
                .filter(action -> !action.isBlank())
                .toList();

        if (actions.size() != 3) {
            throw new IllegalArgumentException(
                    "AI response must contain exactly three actions"
            );
        }

        actions.forEach(this::validateAction);

        return SafetyAdvisoryDTO.builder()
                .locationName(locationName)
                .summaryHeadline(headline)
                .keyActionSteps(actions)
                .build();
    }

    private void validateHeadline(String headline) {

        if (headline == null || headline.isBlank()) {
            throw new IllegalArgumentException("Invalid AI headline");
        }

        if (headline.length() > MAX_HEADLINE_LENGTH) {
            throw new IllegalArgumentException("AI headline is too long");
        }

        if (UNSAFE_CONTENT.matcher(headline).find()) {
            throw new IllegalArgumentException("Unsafe content in AI headline");
        }
    }

    private void validateAction(String action) {

        if (action == null || action.isBlank()) {
            throw new IllegalArgumentException("Invalid AI safety action");
        }

        if (action.length() > MAX_ACTION_LENGTH) {
            throw new IllegalArgumentException("AI action is too long");
        }

        if (UNSAFE_CONTENT.matcher(action).find()) {
            throw new IllegalArgumentException("Unsafe content in AI action");
        }
    }
}
