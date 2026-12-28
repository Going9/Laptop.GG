package going9.laptopgg.web;

import going9.laptopgg.insight.Conditions;
import going9.laptopgg.insight.EventRateLimiter;
import going9.laptopgg.insight.InsightEvent;
import going9.laptopgg.insight.InsightRecorder;
import going9.laptopgg.recommendation.Carry;
import going9.laptopgg.recommendation.OsChoice;
import going9.laptopgg.recommendation.Purpose;
import jakarta.servlet.http.HttpServletRequest;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RestController;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

import java.io.IOException;
import java.io.InputStream;
import java.util.LinkedHashSet;
import java.util.Set;

@RestController
public class InsightController {
    private static final int MAX_BODY_BYTES = 2048;
    private static final Set<String> ALLOWED_EVENTS = Set.of("BUY_CLICK", "ADJUST_CLICK");
    private static final Set<String> ALLOWED_SLOTS = Set.of("A", "B", "detail", "compare", "question", "check", "catalog");
    private static final JsonMapper MAPPER = JsonMapper.builder().build();

    private final InsightRecorder recorder;
    private final EventRateLimiter rateLimiter;

    public InsightController(InsightRecorder recorder, EventRateLimiter rateLimiter) {
        this.recorder = recorder;
        this.rateLimiter = rateLimiter;
    }

    @PostMapping("/api/events")
    public ResponseEntity<Void> collect(HttpServletRequest request) {
        String fetchSite = request.getHeader("Sec-Fetch-Site");
        if (fetchSite != null && "cross-site".equalsIgnoreCase(fetchSite.trim())) {
            return status(HttpStatus.FORBIDDEN);
        }

        String clientKey = ClientKeys.of(request);
        if (!rateLimiter.tryAcquire(clientKey)) {
            return status(HttpStatus.TOO_MANY_REQUESTS);
        }

        if (request.getContentLengthLong() > MAX_BODY_BYTES) {
            return status(HttpStatus.BAD_REQUEST);
        }
        byte[] body;
        try (InputStream input = request.getInputStream()) {
            body = input.readNBytes(MAX_BODY_BYTES + 1);
        } catch (IOException ex) {
            return status(HttpStatus.BAD_REQUEST);
        }
        if (body.length > MAX_BODY_BYTES) {
            return status(HttpStatus.BAD_REQUEST);
        }

        JsonNode root;
        try {
            root = MAPPER.readTree(body);
        } catch (RuntimeException ex) {
            return status(HttpStatus.BAD_REQUEST);
        }
        if (root == null || !root.isObject()) {
            return status(HttpStatus.BAD_REQUEST);
        }

        String eventName = requiredString(root, "event");
        if (eventName == null || !ALLOWED_EVENTS.contains(eventName)) {
            return status(HttpStatus.BAD_REQUEST);
        }
        String slot = requiredString(root, "slot");
        if (slot == null || !ALLOWED_SLOTS.contains(slot)) {
            return status(HttpStatus.BAD_REQUEST);
        }

        Long laptopId = null;
        JsonNode idNode = root.get("laptopId");
        if (idNode != null && !idNode.isNull()) {
            if (!idNode.isIntegralNumber() || !idNode.canConvertToLong()) {
                return status(HttpStatus.BAD_REQUEST);
            }
            long requestedId = idNode.asLong();
            if (requestedId <= 0) {
                return ResponseEntity.noContent().build();
            }
            if (!recorder.laptopExists(requestedId)) {
                return ResponseEntity.noContent().build();
            }
            laptopId = requestedId;
        }

        Purpose purpose = null;
        JsonNode purposeNode = root.get("purpose");
        if (purposeNode != null && !purposeNode.isNull()) {
            if (!purposeNode.isString()) {
                return status(HttpStatus.BAD_REQUEST);
            }
            try {
                purpose = Purpose.valueOf(purposeNode.asString());
            } catch (IllegalArgumentException ex) {
                return status(HttpStatus.BAD_REQUEST);
            }
        }

        Integer budget = null;
        JsonNode budgetNode = root.get("budget");
        if (budgetNode != null && !budgetNode.isNull()) {
            if (!budgetNode.isIntegralNumber() || !budgetNode.canConvertToInt()) {
                return status(HttpStatus.BAD_REQUEST);
            }
            budget = budgetNode.asInt();
            if (budget < 0) {
                return status(HttpStatus.BAD_REQUEST);
            }
        }

        Carry carry = null;
        JsonNode carryNode = root.get("carry");
        if (carryNode != null && !carryNode.isNull()) {
            if (!carryNode.isString()) {
                return status(HttpStatus.BAD_REQUEST);
            }
            try {
                carry = Carry.valueOf(carryNode.asString());
            } catch (IllegalArgumentException ex) {
                return status(HttpStatus.BAD_REQUEST);
            }
        }

        Set<OsChoice> os = new LinkedHashSet<>();
        JsonNode osNode = root.get("os");
        if (osNode != null && !osNode.isNull()) {
            if (!osNode.isArray()) {
                return status(HttpStatus.BAD_REQUEST);
            }
            for (JsonNode choiceNode : osNode) {
                if (!choiceNode.isString()) {
                    return status(HttpStatus.BAD_REQUEST);
                }
                try {
                    os.add(OsChoice.valueOf(choiceNode.asString()));
                } catch (IllegalArgumentException ex) {
                    return status(HttpStatus.BAD_REQUEST);
                }
            }
        }

        recorder.record(InsightEvent.valueOf(eventName), slot, laptopId,
                new Conditions(purpose, budget, carry, os));
        return ResponseEntity.noContent().build();
    }

    private static String requiredString(JsonNode root, String field) {
        JsonNode node = root.get(field);
        if (node == null || node.isNull() || !node.isString()) {
            return null;
        }
        return node.asString();
    }

    private static ResponseEntity<Void> status(HttpStatus status) {
        return ResponseEntity.status(status).build();
    }
}
