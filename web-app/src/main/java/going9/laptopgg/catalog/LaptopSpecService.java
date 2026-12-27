package going9.laptopgg.catalog;

import going9.laptopgg.recommendation.Assessment;
import going9.laptopgg.recommendation.RecommendationEngine;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.math.BigInteger;
import java.net.URI;
import java.time.Instant;
import java.time.OffsetDateTime;
import java.time.format.DateTimeParseException;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.NoSuchElementException;
import java.util.Set;
import java.util.function.Consumer;
import java.util.function.Function;

@Service
@Transactional
public class LaptopSpecService {
    private static final Set<String> SOURCE_TYPES = Set.of("MANUFACTURER", "RETAILER", "REVIEW");

    private final LaptopRepository laptops;
    private final LaptopSpecEvidenceRepository evidence;
    private final RecommendationEngine engine;

    public LaptopSpecService(LaptopRepository laptops, LaptopSpecEvidenceRepository evidence,
                             RecommendationEngine engine) {
        this.laptops = laptops;
        this.evidence = evidence;
        this.engine = engine;
    }

    @Transactional(readOnly = true)
    public LaptopSpecsView get(Long id) {
        return view(existing(id));
    }

    public LaptopSpecsView update(Long id, Map<String, Object> payload) {
        if (payload == null) {
            throw new IllegalArgumentException("변경할 사양을 입력해 주세요.");
        }
        Laptop laptop = laptops.findForCatalogUpdate(id)
                .orElseThrow(() -> new NoSuchElementException("상품을 찾을 수 없습니다."));
        Set<String> clearedFields = new HashSet<>();

        updateField(payload, clearedFields, "cpuManufacturer",
                raw -> stringValue(raw, "CPU 제조사", 255), laptop::setCpuManufacturer);
        updateField(payload, clearedFields, "cpu",
                raw -> stringValue(raw, "CPU", 255), laptop::setCpu);
        updateField(payload, clearedFields, "graphicsType",
                raw -> stringValue(raw, "그래픽", 255), laptop::setGraphicsType);
        updateField(payload, clearedFields, "weight",
                raw -> doubleValue(raw, "무게", 0.1, 20.0), laptop::setWeight);
        updateField(payload, clearedFields, "recommendationReason",
                raw -> stringValue(raw, "추천 이유", 1000), laptop::setRecommendationReason);
        updateField(payload, clearedFields, "resolution",
                raw -> stringValue(raw, "해상도", 255), laptop::setResolution);
        updateField(payload, clearedFields, "brightness",
                raw -> integerValue(raw, "밝기", 150, 2000), laptop::setBrightness);
        updateField(payload, clearedFields, "refreshRate",
                raw -> integerValue(raw, "화면 주사율", 1, 1000), laptop::setRefreshRate);
        updateField(payload, clearedFields, "ramType",
                raw -> stringValue(raw, "RAM 종류", 255), laptop::setRamType);
        updateField(payload, clearedFields, "ramReplaceable",
                raw -> booleanValue(raw, "RAM 교체 가능 여부"), laptop::setIsRamReplaceable);
        updateField(payload, clearedFields, "tgp",
                raw -> integerValue(raw, "TGP", 0, 1000), laptop::setTgp);
        updateField(payload, clearedFields, "thunderboltCount",
                raw -> integerValue(raw, "썬더볼트 포트 수", 0, 20), laptop::setThunderboltCount);
        updateField(payload, clearedFields, "usbCCount",
                raw -> integerValue(raw, "USB-C 포트 수", 0, 20), laptop::setUsbCCount);
        updateField(payload, clearedFields, "usbACount",
                raw -> integerValue(raw, "USB-A 포트 수", 0, 20), laptop::setUsbACount);
        updateField(payload, clearedFields, "sdCard",
                raw -> stringValue(raw, "SD 카드 슬롯", 255), laptop::setSdCard);
        updateField(payload, clearedFields, "supportsPdCharging",
                raw -> booleanValue(raw, "USB-C 충전 지원 여부"), laptop::setIsSupportsPdCharging);
        updateField(payload, clearedFields, "batteryCapacity",
                raw -> doubleValue(raw, "배터리 용량", 20.0, 100.0), laptop::setBatteryCapacity);
        updateField(payload, clearedFields, "storageSlotCount",
                raw -> integerValue(raw, "저장 슬롯 수(기본 SSD 자리 포함)", 0, 20), laptop::setStorageSlotCount);
        updateField(payload, clearedFields, "modelFamily",
                raw -> stringValue(raw, "모델 계열", 128), laptop::setModelFamily);

        Assessment assessment = engine.assess(LaptopOfferMapper.toOffer(laptop));
        if (!assessment.specIssues().isEmpty()) {
            throw new IllegalArgumentException("사양 이상이 있어 저장할 수 없어요. " + String.join(" ", assessment.specIssues()));
        }

        boolean evidenceProvided = payload.containsKey("evidence");
        List<EvidenceInput> inputs = evidenceProvided ? parseEvidence(payload.get("evidence"), clearedFields) : null;
        laptop.setOfferStatus(laptop.getOfferStatus() == null
                ? going9.laptopgg.recommendation.OfferStatus.AVAILABLE : laptop.getOfferStatus());
        laptops.saveAndFlush(laptop);

        if (evidenceProvided) {
            mergeEvidence(laptop.getId(), inputs, clearedFields);
        } else if (!clearedFields.isEmpty()) {
            List<LaptopSpecEvidence> existing = evidence.findByLaptopIdOrderByFieldAsc(laptop.getId());
            for (LaptopSpecEvidence row : existing) {
                if (clearedFields.contains(row.getField())) {
                    evidence.delete(row);
                }
            }
        }
        return view(laptop);
    }

    private <T> void updateField(Map<String, Object> payload, Set<String> clearedFields, String field,
                                 Function<Object, T> parser, Consumer<T> setter) {
        if (!payload.containsKey(field)) {
            return;
        }
        T value = parser.apply(payload.get(field));
        setter.accept(value);
        if (value == null) {
            clearedFields.add(field);
        }
    }

    private void mergeEvidence(Long laptopId, List<EvidenceInput> inputs, Set<String> clearedFields) {
        List<LaptopSpecEvidence> existing = evidence.findByLaptopIdOrderByFieldAsc(laptopId);
        Map<String, LaptopSpecEvidence> byField = new HashMap<>();
        for (LaptopSpecEvidence row : existing) {
            if (clearedFields.contains(row.getField())) {
                evidence.delete(row);
            } else {
                byField.put(row.getField(), row);
            }
        }
        for (EvidenceInput input : inputs) {
            LaptopSpecEvidence row = byField.get(input.field());
            if (row == null) {
                row = new LaptopSpecEvidence(laptopId, input.field(), input.value(), input.sourceType(),
                        input.sourceUrl(), input.verifiedAt());
            } else {
                row.setValue(input.value());
                row.setSourceType(input.sourceType());
                row.setSourceUrl(input.sourceUrl());
                row.setVerifiedAt(input.verifiedAt());
            }
            evidence.save(row);
        }
        evidence.flush();
    }

    private List<EvidenceInput> parseEvidence(Object raw, Set<String> clearedFields) {
        if (raw == null) {
            return List.of();
        }
        if (!(raw instanceof List<?> list)) {
            throw new IllegalArgumentException("evidence는 목록으로 입력해 주세요.");
        }
        Map<String, EvidenceInput> unique = new LinkedHashMap<>();
        for (Object item : list) {
            if (!(item instanceof Map<?, ?> map)) {
                throw new IllegalArgumentException("evidence 항목 형식을 확인해 주세요.");
            }
            String field = stringValue(map.get("field"), "근거 항목", 40);
            if (field == null) {
                throw new IllegalArgumentException("근거 항목(field)을 입력해 주세요.");
            }
            if (clearedFields.contains(field)) {
                continue;
            }
            if (unique.containsKey(field)) {
                throw new IllegalArgumentException("같은 항목의 근거를 중복으로 보낼 수 없어요: " + field);
            }
            String value = stringValue(map.get("value"), "근거 값", 255);
            String sourceType = stringValue(map.get("sourceType"), "근거 종류", 16);
            if (sourceType == null || !SOURCE_TYPES.contains(sourceType)) {
                throw new IllegalArgumentException("근거 종류는 MANUFACTURER, RETAILER, REVIEW 중 하나여야 해요.");
            }
            String sourceUrl = sourceUrl(map.get("sourceUrl"));
            Instant verifiedAt = instant(map.get("verifiedAt"));
            unique.put(field, new EvidenceInput(field, value, sourceType, sourceUrl, verifiedAt));
        }
        return new ArrayList<>(unique.values());
    }

    private static String stringValue(Object raw, String label, int maxLength) {
        if (raw == null) {
            return null;
        }
        if (!(raw instanceof String text)) {
            throw new IllegalArgumentException(label + "은(는) 문자열로 입력해 주세요.");
        }
        InputText.requireNoControl(text, label);
        String trimmed = text.trim();
        if (trimmed.isEmpty()) {
            return null;
        }
        if (trimmed.length() > maxLength) {
            throw new IllegalArgumentException(label + "은(는) " + maxLength + "자 이하로 입력해 주세요.");
        }
        return trimmed;
    }

    private static Integer integerValue(Object raw, String label, int min, int max) {
        if (raw == null) {
            return null;
        }
        if (!(raw instanceof Number number)) {
            throw new IllegalArgumentException(label + "은(는) 정수로 입력해 주세요.");
        }
        BigDecimal value = toBigDecimal(number);
        if (value == null || value.stripTrailingZeros().scale() > 0) {
            throw new IllegalArgumentException(label + "은(는) 정수로 입력해 주세요.");
        }
        if (value.compareTo(BigDecimal.valueOf(min)) < 0
                || value.compareTo(BigDecimal.valueOf(max)) > 0) {
            throw new IllegalArgumentException(label + "은(는) " + min + "~" + max + " 범위로 입력해 주세요.");
        }
        try {
            return value.intValueExact();
        } catch (ArithmeticException ex) {
            throw new IllegalArgumentException(label + "은(는) " + min + "~" + max + " 범위로 입력해 주세요.");
        }
    }

    private static BigDecimal toBigDecimal(Number number) {
        if (number instanceof BigDecimal decimal) {
            return decimal;
        }
        if (number instanceof BigInteger integer) {
            return new BigDecimal(integer);
        }
        if (number instanceof Byte || number instanceof Short
                || number instanceof Integer || number instanceof Long) {
            return BigDecimal.valueOf(number.longValue());
        }
        double value = number.doubleValue();
        if (!Double.isFinite(value)) {
            return null;
        }
        try {
            return new BigDecimal(number.toString());
        } catch (NumberFormatException ex) {
            return BigDecimal.valueOf(value);
        }
    }

    private static Double doubleValue(Object raw, String label, double min, double max) {
        if (raw == null) {
            return null;
        }
        if (!(raw instanceof Number number)) {
            throw new IllegalArgumentException(label + "은(는) 숫자로 입력해 주세요.");
        }
        double value = number.doubleValue();
        if (!Double.isFinite(value) || value < min || value > max) {
            throw new IllegalArgumentException(label + "은(는) " + min + "~" + max + " 범위로 입력해 주세요.");
        }
        return value;
    }

    private static Boolean booleanValue(Object raw, String label) {
        if (raw == null) {
            return null;
        }
        if (!(raw instanceof Boolean value)) {
            throw new IllegalArgumentException(label + "은(는) true 또는 false로 입력해 주세요.");
        }
        return value;
    }

    private static String sourceUrl(Object raw) {
        if (!(raw instanceof String text)) {
            throw new IllegalArgumentException("근거 출처 URL을 입력해 주세요.");
        }
        InputText.requireNoControl(text, "근거 출처 URL");
        String trimmed = text.trim();
        if (trimmed.isEmpty() || trimmed.length() > 2048) {
            throw new IllegalArgumentException("근거 출처 URL은 2048자 이하 HTTPS 주소여야 해요.");
        }
        try {
            URI uri = new URI(trimmed);
            if (!"https".equalsIgnoreCase(uri.getScheme()) || uri.getHost() == null
                    || uri.getRawUserInfo() != null) {
                throw new IllegalArgumentException("근거 출처 URL은 HTTPS 주소여야 해요.");
            }
        } catch (Exception ex) {
            throw new IllegalArgumentException("근거 출처 URL은 HTTPS 주소여야 해요.");
        }
        return trimmed;
    }

    private static Instant instant(Object raw) {
        if (!(raw instanceof String text) || text.isBlank()) {
            throw new IllegalArgumentException("근거 확인 시점(verifiedAt)을 입력해 주세요.");
        }
        String value = text.trim();
        try {
            return Instant.parse(value);
        } catch (DateTimeParseException ex) {
            try {
                return OffsetDateTime.parse(value).toInstant();
            } catch (DateTimeParseException ignored) {
                try {
                    return java.time.LocalDateTime.parse(value).toInstant(java.time.ZoneOffset.UTC);
                } catch (DateTimeParseException ignoredAgain) {
                    throw new IllegalArgumentException("근거 확인 시점(verifiedAt)은 ISO-8601 시각으로 입력해 주세요.");
                }
            }
        }
    }

    private Laptop existing(Long id) {
        return laptops.findById(id)
                .orElseThrow(() -> new NoSuchElementException("상품을 찾을 수 없습니다."));
    }

    private LaptopSpecsView view(Laptop laptop) {
        List<LaptopSpecsView.SpecEvidenceView> evidenceRows = evidence.findByLaptopIdOrderByFieldAsc(laptop.getId())
                .stream()
                .map(row -> new LaptopSpecsView.SpecEvidenceView(
                        row.getField(), row.getValue(), row.getSourceType(), row.getSourceUrl(),
                        row.getVerifiedAt()))
                .toList();
        return new LaptopSpecsView(
                laptop.getId(),
                laptop.getCpuManufacturer(),
                laptop.getCpu(),
                laptop.getResolution(),
                laptop.getBrightness(),
                laptop.getRefreshRate(),
                laptop.getRamType(),
                laptop.getIsRamReplaceable(),
                laptop.getTgp(),
                laptop.getGraphicsType(),
                laptop.getThunderboltCount(),
                laptop.getUsbCCount(),
                laptop.getUsbACount(),
                laptop.getSdCard(),
                laptop.getIsSupportsPdCharging(),
                laptop.getBatteryCapacity(),
                laptop.getWeight(),
                laptop.getStorageSlotCount(),
                laptop.getModelFamily(),
                laptop.getRecommendationReason(),
                laptop.getOfferStatus() == null ? going9.laptopgg.recommendation.OfferStatus.AVAILABLE
                        : laptop.getOfferStatus(),
                laptop.getOfferStatusNote(),
                laptop.getOfferStatusAt(),
                evidenceRows);
    }

    private record EvidenceInput(String field, String value, String sourceType, String sourceUrl,
                                 Instant verifiedAt) {
    }
}
