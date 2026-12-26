package going9.laptopgg.recommendation;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;

final class NoteFactory {
    private static final double EPS = 1e-9;

    private NoteFactory() {
    }

    static Pick createPick(BuyerNeeds needs, Candidate candidate, List<Difference> differences) {
        LaptopOffer offer = candidate.offer();
        Assessor.Profile profile = candidate.profile();
        Assessment assessment = profile.assessment();
        Fit primaryFit = candidate.primaryFit();
        Map<String, Note> unknownMap = UnknownNotes.collectPickUnknowns(
                needs, offer, profile, candidate.windowsCostUnknown());
        List<Note> reasons = buildReasons(needs, offer, profile, primaryFit);
        List<Note> cautions = buildCautions(needs, candidate, profile);
        return new Pick(
                offer,
                candidate.totalCostWon(),
                candidate.windowsCostUnknown(),
                primaryFit,
                assessment.fits(),
                reasons.size() <= 4 ? List.copyOf(reasons) : List.copyOf(reasons.subList(0, 4)),
                cautions.size() <= 5 ? List.copyOf(cautions) : List.copyOf(cautions.subList(0, 5)),
                List.copyOf(unknownMap.values()),
                differences);
    }

    private static List<Note> buildReasons(
            BuyerNeeds needs,
            LaptopOffer offer,
            Assessor.Profile profile,
            Fit primaryFit
    ) {
        List<Note> reasons = new ArrayList<>();
        Assessment assessment = profile.assessment();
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
        Double carryLimit = Preferences.mobilityAdvantageLimit(needs.carry());
        if (carryLimit != null && offer.weightKg() != null
                && offer.weightKg() <= carryLimit + EPS) {
            String frequency = needs.carry() == Carry.DAILY ? "매일" : "가끔";
            reasons.add(new Note("MOBILITY_OK", "무게가 " + Numbers.compact(offer.weightKg())
                    + "kg이라 " + frequency + " 들고 다니기 부담이 적어요."));
        }
        if (profile.os() == OsKind.WINDOWS) {
            reasons.add(new Note("OS_INCLUDED", "윈도우가 포함되어 있어 바로 사용할 수 있어요."));
        } else if (profile.os() == OsKind.MACOS) {
            reasons.add(new Note("OS_INCLUDED", "macOS가 포함되어 있어 바로 사용할 수 있어요."));
        }
        if (offer.ramGb() != null && offer.ramGb() >= 16) {
            reasons.add(new Note("RAM_OK", "RAM이 " + offer.ramGb()
                    + "GB라 여러 프로그램을 함께 켜기에 무난해요."));
        }
        if (offer.storageGb() != null && offer.storageGb() >= 512) {
            reasons.add(new Note("STORAGE_OK", "저장 공간이 " + offer.storageGb()
                    + "GB라 파일을 넉넉히 보관할 수 있어요."));
        }
        if (hasColorPurpose(needs) && profile.gamut().meetsPhotoSufficiency()) {
            reasons.add(new Note("COLOR_GAMUT_OK", "색역이 넓어 사진 보정과 디자인 작업에 유리해요."));
        }
        if (offer.batteryWh() != null && offer.batteryWh() >= 60.0) {
            reasons.add(new Note("BATTERY_OK", "배터리 용량이 " + Numbers.compact(offer.batteryWh())
                    + "Wh라 오래 사용하기 좋아요."));
        }
        return reasons;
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
