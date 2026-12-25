package going9.laptopgg.catalog;

import going9.laptopgg.pricing.LaptopOfferPriceHistory;
import going9.laptopgg.pricing.LaptopOfferPriceHistoryRepository;
import going9.laptopgg.recommendation.AffiliateLinks;
import going9.laptopgg.recommendation.Assessment;
import going9.laptopgg.recommendation.EnginePolicy;
import going9.laptopgg.recommendation.LaptopOffer;
import going9.laptopgg.recommendation.RecommendationEngine;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

@Service
@Transactional(readOnly = true)
public class LaptopQualityService {
    public static final String SPEC_ISSUE = "SPEC_ISSUE";
    public static final String UNKNOWN_CHIP = "UNKNOWN_CHIP";
    public static final String STALE_PRICE = "STALE_PRICE";
    public static final String OPTION_UNVERIFIED = "OPTION_UNVERIFIED";
    public static final String OFFER_STATUS = "OFFER_STATUS";
    public static final String NAME_SPEC_MISMATCH = "NAME_SPEC_MISMATCH";
    public static final String PRICE_VOLATILITY = "PRICE_VOLATILITY";
    public static final String MISSING_REQUIRED_SPEC = "MISSING_REQUIRED_SPEC";
    public static final String MISSING_EVIDENCE = "MISSING_EVIDENCE";

    private static final List<String> CODES = List.of(
            SPEC_ISSUE, UNKNOWN_CHIP, STALE_PRICE, OPTION_UNVERIFIED, OFFER_STATUS,
            NAME_SPEC_MISMATCH, PRICE_VOLATILITY, MISSING_REQUIRED_SPEC, MISSING_EVIDENCE);
    private static final Pattern NAME_SPECS = Pattern.compile(
            "\\(\\s*(\\d+)\\s*GB\\s*/\\s*(\\d+)\\s*GB\\s*\\)", Pattern.CASE_INSENSITIVE);

    private final LaptopRepository laptops;
    private final LaptopSpecEvidenceRepository evidence;
    private final LaptopOfferPriceHistoryRepository prices;
    private final RecommendationEngine engine;
    private final EnginePolicy policy;
    private final Clock clock;

    public LaptopQualityService(LaptopRepository laptops, LaptopSpecEvidenceRepository evidence,
                                LaptopOfferPriceHistoryRepository prices, RecommendationEngine engine,
                                EnginePolicy policy, Clock clock) {
        this.laptops = laptops;
        this.evidence = evidence;
        this.prices = prices;
        this.engine = engine;
        this.policy = policy;
        this.clock = clock;
    }

    public LaptopQualityReport report() {
        Instant now = clock.instant();
        List<Laptop> rows = laptops.findPublishedForEngine();
        List<Long> ids = rows.stream().map(Laptop::getId).toList();
        Map<Long, Map<String, LaptopSpecEvidence>> evidenceByLaptop = new HashMap<>();
        if (!ids.isEmpty()) {
            for (LaptopSpecEvidence row : evidence.findByLaptopIdInOrderByLaptopIdAscFieldAsc(ids)) {
                evidenceByLaptop.computeIfAbsent(row.getLaptopId(), key -> new HashMap<>())
                        .put(row.getField(), row);
            }
        }
        Map<Long, List<LaptopOfferPriceHistory>> historyByLaptop = new HashMap<>();
        Instant since = now.minus(Duration.ofHours(24));
        if (!ids.isEmpty()) {
            for (LaptopOfferPriceHistory row : prices
                    .findByLaptopIdInAndCapturedAtGreaterThanEqualOrderByLaptopIdAscCapturedAtAscIdAsc(ids, since)) {
                Long laptopId = row.getLaptop().getId();
                historyByLaptop.computeIfAbsent(laptopId, key -> new ArrayList<>()).add(row);
            }
        }
        Map<String, Integer> counts = new LinkedHashMap<>();
        for (String code : CODES) {
            counts.put(code, 0);
        }
        List<LaptopQualityReport.QualityIssue> issues = new ArrayList<>();
        for (Laptop laptop : rows) {
            LaptopOffer offer = LaptopOfferMapper.toOffer(laptop);
            Assessment assessment = engine.assess(offer);
            Map<String, LaptopSpecEvidence> evidenced = evidenceByLaptop.getOrDefault(laptop.getId(), Map.of());

            if (!assessment.specIssues().isEmpty()) {
                add(issues, counts, SPEC_ISSUE, laptop, String.join(" ", assessment.specIssues()));
            }
            List<String> unknownChips = new ArrayList<>();
            if (hasText(laptop.getCpu()) && assessment.cpuTier() == null) {
                unknownChips.add("CPU " + laptop.getCpu());
            }
            if (hasText(laptop.getGraphicsType()) && assessment.gpuTier() == null) {
                unknownChips.add("GPU " + laptop.getGraphicsType());
            }
            if (!unknownChips.isEmpty()) {
                add(issues, counts, UNKNOWN_CHIP, laptop,
                        "칩 등급을 인식하지 못했어요: " + String.join(", ", unknownChips));
            }
            if (!isPriceFresh(offer, now)) {
                add(issues, counts, STALE_PRICE, laptop,
                        "가격 확인 시점이 " + policy.priceMaxAge().toHours() + "시간을 넘었거나 가격이 비어 있어요.");
            }
            if (!AffiliateLinks.identifiesOption(offer.sourceProductUrl())) {
                add(issues, counts, OPTION_UNVERIFIED, laptop,
                        "원본 상품 주소에서 판매 옵션(itemId, vendorItemId)을 확인할 수 없어요.");
            }
            if (offer.offerStatus() != going9.laptopgg.recommendation.OfferStatus.AVAILABLE) {
                String note = laptop.getOfferStatusNote() == null || laptop.getOfferStatusNote().isBlank()
                        ? "" : " (" + laptop.getOfferStatusNote() + ")";
                add(issues, counts, OFFER_STATUS, laptop,
                        "판매 상태가 " + offer.offerStatus().name() + note + "예요.");
            }
            String nameMismatch = nameSpecMismatch(laptop);
            if (nameMismatch != null) {
                add(issues, counts, NAME_SPEC_MISMATCH, laptop, nameMismatch);
            }
            String volatility = priceVolatility(laptop, historyByLaptop.getOrDefault(laptop.getId(), List.of()));
            if (volatility != null) {
                add(issues, counts, PRICE_VOLATILITY, laptop, volatility);
            }
            String missing = missingRequiredSpecs(laptop);
            if (missing != null) {
                add(issues, counts, MISSING_REQUIRED_SPEC, laptop, missing);
            }
            String missingEvidence = missingEvidence(laptop, evidenced);
            if (missingEvidence != null) {
                add(issues, counts, MISSING_EVIDENCE, laptop, missingEvidence);
            }
        }
        return new LaptopQualityReport(List.copyOf(issues), counts, issues.size());
    }

    private static void add(List<LaptopQualityReport.QualityIssue> issues, Map<String, Integer> counts,
                            String code, Laptop laptop, String description) {
        issues.add(new LaptopQualityReport.QualityIssue(code, laptop.getId(), laptop.getName(), description));
        counts.merge(code, 1, Integer::sum);
    }

    private boolean isPriceFresh(LaptopOffer offer, Instant now) {
        if (offer.priceWon() == null || offer.priceWon() <= 0 || offer.priceCheckedAt() == null) {
            return false;
        }
        if (offer.priceCheckedAt().isAfter(now)) {
            return false;
        }
        return Duration.between(offer.priceCheckedAt(), now).compareTo(policy.priceMaxAge()) <= 0;
    }

    private static String nameSpecMismatch(Laptop laptop) {
        if (laptop.getName() == null) {
            return null;
        }
        Matcher matcher = NAME_SPECS.matcher(laptop.getName());
        if (!matcher.find()) {
            return null;
        }
        int namedRam;
        int namedStorage;
        try {
            namedRam = Integer.parseInt(matcher.group(1));
            namedStorage = Integer.parseInt(matcher.group(2));
        } catch (NumberFormatException ex) {
            return null;
        }
        boolean ramDiffers = !Integer.valueOf(namedRam).equals(laptop.getRamSize());
        boolean storageDiffers = !Integer.valueOf(namedStorage).equals(laptop.getStorageCapacity());
        if (!ramDiffers && !storageDiffers) {
            return null;
        }
        return "상품명 표기(" + namedRam + "GB/" + namedStorage + "GB)와 저장값(RAM "
                + laptop.getRamSize() + "GB, 저장 공간 " + laptop.getStorageCapacity() + "GB)이 달라요.";
    }

    private static String priceVolatility(Laptop laptop, List<LaptopOfferPriceHistory> history) {
        Integer current = laptop.getPrice();
        if (current == null || current <= 0) {
            return null;
        }
        int min = current;
        int max = current;
        for (LaptopOfferPriceHistory row : history) {
            min = Math.min(min, row.getPrice());
            max = Math.max(max, row.getPrice());
        }
        if (min <= 0 || max == min) {
            return null;
        }
        if ((long) (max - min) * 100 >= (long) min * 25) {
            return "24시간 안에 가격이 " + min + "원에서 " + max + "원으로 25% 이상 변동했어요.";
        }
        return null;
    }

    private static String missingRequiredSpecs(Laptop laptop) {
        List<String> missing = new ArrayList<>();
        if (!hasText(laptop.getCpu())) missing.add("CPU");
        if (!hasText(laptop.getGraphicsType())) missing.add("GPU");
        if (laptop.getRamSize() == null) missing.add("RAM");
        if (laptop.getStorageCapacity() == null) missing.add("저장 공간");
        if (laptop.getScreenSize() == null) missing.add("화면 크기");
        if (laptop.getWeight() == null) missing.add("무게");
        if (!hasText(laptop.getOs())) missing.add("운영체제");
        if (missing.isEmpty()) {
            return null;
        }
        return "필수 사양이 비어 있어요: " + String.join(", ", missing);
    }

    private static String missingEvidence(Laptop laptop, Map<String, LaptopSpecEvidence> evidenced) {
        List<String> missing = new ArrayList<>();
        checkEvidence(missing, evidenced, "cpuManufacturer", laptop.getCpuManufacturer());
        checkEvidence(missing, evidenced, "resolution", laptop.getResolution());
        checkEvidence(missing, evidenced, "brightness", laptop.getBrightness());
        checkEvidence(missing, evidenced, "refreshRate", laptop.getRefreshRate());
        checkEvidence(missing, evidenced, "ramType", laptop.getRamType());
        checkEvidence(missing, evidenced, "ramReplaceable", laptop.getIsRamReplaceable());
        checkEvidence(missing, evidenced, "tgp", laptop.getTgp());
        checkEvidence(missing, evidenced, "thunderboltCount", laptop.getThunderboltCount());
        checkEvidence(missing, evidenced, "usbCCount", laptop.getUsbCCount());
        checkEvidence(missing, evidenced, "usbACount", laptop.getUsbACount());
        checkEvidence(missing, evidenced, "sdCard", laptop.getSdCard());
        checkEvidence(missing, evidenced, "supportsPdCharging", laptop.getIsSupportsPdCharging());
        checkEvidence(missing, evidenced, "batteryCapacity", laptop.getBatteryCapacity());
        checkEvidence(missing, evidenced, "storageSlotCount", laptop.getStorageSlotCount());
        checkEvidence(missing, evidenced, "modelFamily", laptop.getModelFamily());
        if (missing.isEmpty()) {
            return null;
        }
        return "근거 출처가 없는 사양이 있어요: " + String.join(", ", missing);
    }

    private static void checkEvidence(List<String> missing, Map<String, LaptopSpecEvidence> evidenced,
                                      String field, Object value) {
        if (value != null && !(value instanceof String text && text.isBlank()) && !evidenced.containsKey(field)) {
            missing.add(field);
        }
    }

    private static boolean hasText(String value) {
        return value != null && !value.isBlank();
    }
}
