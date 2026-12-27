package going9.laptopgg.recommendation;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

final class NoteFactory {
    private static final double EPS = 1e-9;
    private static final Pattern RESOLUTION_PAIR = Pattern.compile("(\\d{3,4})\\s*[xX×]\\s*(\\d{3,4})");
    private static final Pattern SHORT_GPU = Pattern.compile(
            "(?i)(?<![A-Z0-9])(RTX|GTX)(?![A-Z])\\s*(PRO\\s+|A\\s*)?(\\d{3,4})(?:\\s*(Ti|SUPER))?\\b");

    private NoteFactory() {
    }

    static Pick createPick(BuyerNeeds needs, Candidate candidate, List<Difference> differences) {
        LaptopOffer offer = candidate.offer();
        Assessor.Profile profile = candidate.profile();
        Assessment assessment = profile.assessment();
        Fit primaryFit = candidate.primaryFit();
        Map<String, Note> unknownMap = UnknownNotes.collectPickUnknowns(
                needs, offer, profile, candidate.windowsCostUnknown());
        List<Note> reasons = buildReasons(needs, candidate);
        List<Note> cautions = buildCautions(needs, candidate, profile);
        double score = Math.round(candidate.matchScore().score() * 10.0) / 10.0;
        return new Pick(
                offer,
                candidate.totalCostWon(),
                candidate.windowsCostUnknown(),
                primaryFit,
                assessment.fits(),
                List.copyOf(reasons),
                cautions.size() <= 5 ? List.copyOf(cautions) : List.copyOf(cautions.subList(0, 5)),
                List.copyOf(unknownMap.values()),
                differences,
                score);
    }

    private static List<Note> buildReasons(BuyerNeeds needs, Candidate candidate) {
        LaptopOffer offer = candidate.offer();
        Assessor.Profile profile = candidate.profile();
        Assessment assessment = profile.assessment();
        Fit primaryFit = candidate.primaryFit();
        List<Note> reasons = new ArrayList<>();
        if (primaryFit == Fit.SUFFICIENT) {
            reasons.add(new Note("PRIMARY_FIT_OK", NoteText.primarySufficient(needs.primaryPurpose())));
        }
        for (Purpose purpose : NoteText.sortedSecondary(needs)) {
            Fit fit = assessment.fits().getOrDefault(purpose, Fit.UNKNOWN);
            if (fit == Fit.SUFFICIENT) {
                reasons.add(new Note("SECONDARY_FIT_OK", NoteText.secondarySufficient(purpose)));
            } else if (fit == Fit.POSSIBLE) {
                reasons.add(new Note("SECONDARY_FIT_OK", NoteText.secondaryPossible(purpose)));
            }
        }
        if (profile.os() == OsKind.WINDOWS) {
            reasons.add(new Note("OS_INCLUDED", "윈도우가 포함되어 있어 바로 사용할 수 있어요."));
        } else if (profile.os() == OsKind.MACOS) {
            reasons.add(new Note("OS_INCLUDED", "macOS가 포함되어 있어 바로 사용할 수 있어요."));
        }
        List<ReasonOption> options = reasonOptions(needs, candidate);
        options.stream()
                .sorted(Comparator.comparingDouble((ReasonOption option) -> -option.weight() * option.value()))
                .limit(3)
                .map(option -> new Note(option.code(), option.text()))
                .forEach(reasons::add);
        return reasons;
    }

    private static List<ReasonOption> reasonOptions(BuyerNeeds needs, Candidate candidate) {
        LaptopOffer offer = candidate.offer();
        Assessor.Profile profile = candidate.profile();
        MatchScore match = candidate.matchScore();
        List<ReasonOption> options = new ArrayList<>();
        if (graphicsPurpose(needs.primaryPurpose()) && candidate.primaryFit() == Fit.SUFFICIENT
                && offer.gpu() != null && !offer.gpu().isBlank()
                && match.features()[MatchScore.PERF] >= MatchScore.GOOD_FEATURE) {
            options.add(new ReasonOption("GPU_OK", match.features()[MatchScore.PERF],
                    match.weights()[MatchScore.PERF], graphicsReason(offer, needs.primaryPurpose())));
        }
        if (needs.carry() != Carry.HOME && offer.weightKg() != null
                && match.features()[MatchScore.WEIGHT] >= MatchScore.GOOD_FEATURE) {
            String frequency = needs.carry() == Carry.DAILY ? "매일" : "가끔";
            options.add(new ReasonOption("MOBILITY_OK", match.features()[MatchScore.WEIGHT],
                    match.weights()[MatchScore.WEIGHT], Numbers.compact(offer.weightKg())
                    + "kg이라 " + frequency + " 들고 다니기 가벼워요."));
        }
        String resolution = resolutionText(offer.resolution());
        if (offer.brightnessNit() != null && resolution != null && offer.brightnessNit() >= 400
                && match.features()[MatchScore.DISPLAY] >= MatchScore.GOOD_FEATURE) {
            options.add(new ReasonOption("DISPLAY_OK", match.features()[MatchScore.DISPLAY],
                    match.weights()[MatchScore.DISPLAY],
                    "화면이 밝고 또렷해요(" + offer.brightnessNit() + "니트, " + resolution + ")."));
        }
        if (hasColorPurpose(needs) && profile.gamut().meetsPhotoSufficiency()
                && match.color() >= MatchScore.GOOD_FEATURE) {
            options.add(new ReasonOption("COLOR_GAMUT_OK", match.color(),
                    match.weights()[MatchScore.DISPLAY],
                    "색 표현이 넓어 사진·영상 작업에 좋아요."));
        }
        if (needs.carry() != Carry.HOME && offer.batteryWh() != null
                && match.features()[MatchScore.BATTERY] >= MatchScore.GOOD_FEATURE) {
            options.add(new ReasonOption("BATTERY_OK", match.features()[MatchScore.BATTERY],
                    match.weights()[MatchScore.BATTERY],
                    "배터리 용량이 넉넉해요(" + Numbers.compact(offer.batteryWh()) + "Wh)."));
        }
        if (offer.ramGb() != null && offer.ramGb() >= 24
                && match.features()[MatchScore.RAM] >= MatchScore.GOOD_FEATURE) {
            options.add(new ReasonOption("RAM_OK", match.features()[MatchScore.RAM],
                    match.weights()[MatchScore.RAM],
                    "RAM " + offer.ramGb() + "GB라 여러 작업을 함께 해도 넉넉해요."));
        }
        if (offer.storageGb() != null && offer.storageGb() >= 1000
                && match.features()[MatchScore.STORAGE] >= MatchScore.GOOD_FEATURE) {
            options.add(new ReasonOption("STORAGE_OK", match.features()[MatchScore.STORAGE],
                    match.weights()[MatchScore.STORAGE],
                    "저장 공간이 " + storageText(offer.storageGb()) + "라 넉넉해요."));
        }
        if (candidate.totalCostWon() <= needs.budgetWon() * 4L / 5
                && candidate.totalCostWon() <= needs.budgetWon()) {
            long saved = needs.budgetWon() - candidate.totalCostWon();
            long floored = saved / 10_000 * 10_000;
            options.add(new ReasonOption("PRICE_OK", match.features()[MatchScore.PRICE],
                    match.weights()[MatchScore.PRICE],
                    "예산보다 " + Numbers.won(floored) + " 덜 들어요."));
        }
        return options;
    }

    private static boolean graphicsPurpose(Purpose purpose) {
        return purpose == Purpose.LIGHT_GAME || purpose == Purpose.HEAVY_GAME
                || purpose == Purpose.VIDEO_EDIT || purpose == Purpose.CAD_3D;
    }

    private static String graphicsReason(LaptopOffer offer, Purpose purpose) {
        String topic = switch (purpose) {
            case LIGHT_GAME, HEAVY_GAME -> "게임";
            case VIDEO_EDIT -> "영상 편집";
            case CAD_3D -> "CAD·3D 작업";
            default -> "작업";
        };
        String name = shortGpuName(offer.gpu());
        if (name == null) {
            return "그래픽이 좋아 " + topic + "에 여유가 있어요.";
        }
        String detail = offer.tgpWatt() != null && offer.tgpWatt() > 0
                ? name + ", " + offer.tgpWatt() + "W" : name;
        return "그래픽이 좋아 " + topic + "에 여유가 있어요(" + detail + ").";
    }

    private static String shortGpuName(String gpu) {
        if (gpu == null) {
            return null;
        }
        Matcher matcher = SHORT_GPU.matcher(gpu);
        if (!matcher.find()) {
            return null;
        }
        StringBuilder name = new StringBuilder(matcher.group(1).toUpperCase(Locale.ROOT));
        String qualifier = matcher.group(2);
        if (qualifier != null && !qualifier.isBlank()) {
            name.append(' ').append(qualifier.trim().toUpperCase(Locale.ROOT));
        }
        name.append(' ').append(matcher.group(3));
        String suffix = matcher.group(4);
        if (suffix != null && !suffix.isEmpty()) {
            name.append(' ').append("SUPER".equalsIgnoreCase(suffix) ? "Super" : "Ti");
        }
        return name.toString();
    }

    private static String resolutionText(String resolution) {
        if (resolution == null || resolution.isBlank()) {
            return null;
        }
        Matcher matcher = RESOLUTION_PAIR.matcher(resolution.trim());
        return matcher.find()
                ? matcher.group(1) + "×" + matcher.group(2)
                : resolution.trim();
    }

    private static String storageText(int storageGb) {
        if (storageGb >= 1000) {
            if (storageGb % 1024 == 0) {
                return storageGb / 1024 + "TB";
            }
            if (storageGb % 1000 == 0) {
                return storageGb / 1000 + "TB";
            }
            return Numbers.compact(storageGb / 1000.0) + "TB";
        }
        return storageGb + "GB";
    }

    private record ReasonOption(String code, double value, double weight, String text) {
    }

    private static boolean hasColorPurpose(BuyerNeeds needs) {
        if (needs.primaryPurpose() == Purpose.PHOTO_DESIGN || needs.primaryPurpose() == Purpose.VIDEO_EDIT) {
            return true;
        }
        for (Purpose purpose : needs.secondaryPurposes()) {
            if (purpose == Purpose.PHOTO_DESIGN || purpose == Purpose.VIDEO_EDIT) {
                return true;
            }
        }
        return false;
    }

    static List<Note> generalCautions(LaptopOffer offer) {
        Assessor.Profile profile = Assessor.profile(offer);
        List<Note> cautions = new ArrayList<>();
        if (profile.os() == OsKind.NONE) {
            cautions.add(new Note("WINDOWS_PURCHASE_REQUIRED",
                    "윈도우가 포함되지 않아 별도로 구매해 설치해야 해요."));
        }
        if (offer.ramGb() != null && offer.ramGb() <= 8) {
            cautions.add(new Note("RAM_LOW", "RAM이 " + offer.ramGb()
                    + "GB라 여러 프로그램을 함께 켜면 부족할 수 있어요."));
        }
        if (Boolean.FALSE.equals(offer.ramUpgradeable())) {
            cautions.add(new Note("RAM_UPGRADE_FIXED", "RAM을 나중에 늘릴 수 없어요."));
        }
        if (offer.storageGb() != null && offer.storageGb() <= 256) {
            cautions.add(new Note("STORAGE_LOW", "저장 공간이 " + offer.storageGb()
                    + "GB라 사진·게임이 많으면 부족할 수 있어요."));
        }
        if (offer.brightnessNit() != null && offer.brightnessNit() < 300) {
            cautions.add(new Note("BRIGHTNESS_LOW", "밝은 곳에서는 화면이 어둡게 보일 수 있어요."));
        }
        if (profile.gamut().srgbPercent() != null && profile.gamut().srgbPercent() < 95.0 - EPS) {
            cautions.add(new Note("SRGB_LOW",
                    "색 표현 범위가 좁아 사진 색을 맞추는 작업에는 맞지 않아요."));
        }
        if (offer.weightKg() != null && Preferences.isHeavyWeight(offer.weightKg())) {
            cautions.add(new Note("WEIGHT_HEAVY", "무게가 " + Numbers.compact(offer.weightKg())
                    + "kg이라 들고 다니기 부담스러울 수 있어요."));
        }
        if (profile.snapdragon()) {
            cautions.add(new Note("SNAPDRAGON_COMPAT",
                    "일부 보안 프로그램·프린터·게임이 동작하지 않을 수 있어 쓰는 프로그램을 먼저 확인하세요."));
        }
        if (profile.mac()) {
            cautions.add(new Note("MAC_COMPAT", "윈도우 전용 프로그램은 바로 쓸 수 없어요."));
        }
        return cautions.size() <= 6 ? List.copyOf(cautions) : List.copyOf(cautions.subList(0, 6));
    }

    private static List<Note> buildCautions(
            BuyerNeeds needs,
            Candidate candidate,
            Assessor.Profile profile
    ) {
        LaptopOffer offer = candidate.offer();
        Assessment assessment = profile.assessment();
        List<Note> cautions = new ArrayList<>();
        Fit primaryFit = candidate.primaryFit();
        if (primaryFit == Fit.POSSIBLE) {
            cautions.add(new Note("PRIMARY_FIT_POSSIBLE",
                    NoteText.primaryPossibleCaution(needs.primaryPurpose())));
        } else if (primaryFit == Fit.INSUFFICIENT) {
            cautions.add(new Note("PRIMARY_FIT_INSUFFICIENT",
                    NoteText.primaryInsufficientCaution(needs.primaryPurpose())));
        }
        for (Purpose purpose : NoteText.sortedSecondary(needs)) {
            if (assessment.fits().getOrDefault(purpose, Fit.UNKNOWN) == Fit.INSUFFICIENT) {
                cautions.add(new Note("SECONDARY_FIT_INSUFFICIENT", NoteText.secondaryInsufficient(purpose)));
            }
        }
        if (profile.snapdragon()) {
            cautions.add(new Note("SNAPDRAGON_COMPAT",
                    "일부 보안 프로그램·프린터·게임이 동작하지 않을 수 있어 쓰는 프로그램을 먼저 확인하세요."));
        }
        if (profile.mac()) {
            cautions.add(new Note("MAC_COMPAT", "윈도우 전용 프로그램은 바로 쓸 수 없어요."));
        }
        if (profile.os() == OsKind.NONE) {
            String text = needs.hasWindowsLicense()
                    ? "윈도우가 포함되지 않아 직접 설치해야 해요."
                    : "윈도우가 포함되지 않아 별도로 구매해 설치해야 해요.";
            cautions.add(new Note("WINDOWS_PURCHASE_REQUIRED", text));
        }
        if (Boolean.FALSE.equals(offer.ramUpgradeable())) {
            cautions.add(new Note("RAM_UPGRADE_FIXED", "RAM을 나중에 늘릴 수 없어요."));
        }
        if (offer.ramGb() != null && offer.ramGb() <= 8) {
            cautions.add(new Note("RAM_LOW", "RAM이 " + offer.ramGb()
                    + "GB라 여러 프로그램을 함께 켜면 부족할 수 있어요."));
        }
        if (offer.storageGb() != null && offer.storageGb() <= 256) {
            cautions.add(new Note("STORAGE_LOW", "저장 공간이 " + offer.storageGb()
                    + "GB라 사진·게임이 많으면 부족할 수 있어요."));
        }
        if (needs.carry() != Carry.HOME && offer.weightKg() != null
                && Preferences.isHeavyWeight(offer.weightKg())) {
            cautions.add(new Note("WEIGHT_HEAVY", "무게가 " + Numbers.compact(offer.weightKg())
                    + "kg이라 들고 다니기 부담스러울 수 있어요."));
        }
        for (Preferences.Item item : candidate.preferences()) {
            if (!item.satisfied() && item.actual() != null) {
                Note warning = preferenceWarning(item);
                if (warning != null) {
                    cautions.add(warning);
                }
            }
        }
        if (offer.brightnessNit() != null && offer.brightnessNit() < 300) {
            cautions.add(new Note("BRIGHTNESS_LOW", "밝은 곳에서는 화면이 어둡게 보일 수 있어요."));
        }
        if (profile.gamut().srgbPercent() != null && profile.gamut().srgbPercent() < 95.0 - EPS) {
            cautions.add(new Note("SRGB_LOW",
                    "색 표현 범위가 좁아 사진 색을 맞추는 작업에는 맞지 않아요."));
        }
        if (candidate.totalCostWon() > needs.budgetWon()) {
            cautions.add(new Note("OVER_BUDGET", "총구매 비용이 " + Numbers.won(candidate.totalCostWon())
                    + "으로 예산 " + Numbers.won(needs.budgetWon()) + "을 넘어요."));
        }
        for (String issue : assessment.specIssues()) {
            cautions.add(new Note("SPEC_ISSUE", issue));
        }
        return cautions;
    }

    static Note preferenceWarning(Preferences.Item item) {
        String target = item.target();
        String actual = item.actual();
        return switch (item.key()) {
            case "carryWeight" -> new Note("CARRY_WEIGHT", "무게가 " + actual
                    + "kg이라 이동 기준 " + target + "kg을 넘어요.");
            case "preferred:maxWeightKg" -> new Note("PREFERRED_WEIGHT", "무게가 " + actual
                    + "kg이라 선호 기준 " + target + "kg을 넘어요.");
            case "preferred:minRamGb" -> new Note("PREFERRED_RAM", "RAM이 " + actual
                    + "GB라 선호 기준 " + target + "GB보다 적어요.");
            case "preferred:ramUpgradeable" -> new Note("PREFERRED_RAM_UPGRADE",
                    "RAM 증설 가능 여부가 선호 조건과 달라요.");
            case "preferred:minStorageGb" -> new Note("PREFERRED_STORAGE", "저장 공간이 " + actual
                    + "GB라 선호 기준 " + target + "GB보다 적어요.");
            case "preferred:minScreenInch" -> new Note("PREFERRED_SCREEN_MIN", "화면이 " + actual
                    + "형이라 선호 최소 " + target + "형보다 작아요.");
            case "preferred:maxScreenInch" -> new Note("PREFERRED_SCREEN_MAX", "화면이 " + actual
                    + "형이라 선호 최대 " + target + "형보다 커요.");
            default -> null;
        };
    }
}
