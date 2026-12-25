package going9.laptopgg.recommendation;

import java.util.EnumSet;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Set;

final class UnknownNotes {
    private UnknownNotes() {
    }

    static Map<String, Note> collectPickUnknowns(
            BuyerNeeds needs,
            LaptopOffer offer,
            Assessor.Profile profile,
            boolean windowsCostUnknown
    ) {
        Map<String, Note> unknown = new LinkedHashMap<>();
        Assessment assessment = profile.assessment();
        if (profile.os() == OsKind.UNKNOWN) {
            add(unknown, "OS_UNKNOWN", "운영체제가 확인되지 않았어요.");
        }
        Relevance relevance = relevance(needs, profile);
        if (relevance.needsCpu() && assessment.cpuTier() == null) {
            add(unknown, "CPU_UNKNOWN", "CPU가 무엇인지 확인되지 않았어요.");
        }
        if (relevance.needsGpu() && assessment.gpuTier() == null) {
            add(unknown, "GPU_UNKNOWN", "GPU가 무엇인지 확인되지 않았어요.");
        }
        if (offer.ramGb() == null) {
            add(unknown, "RAM_UNKNOWN", "RAM 용량이 확인되지 않았어요.");
        }
        if (relevance.needsStorage() && offer.storageGb() == null) {
            add(unknown, "STORAGE_UNKNOWN", "저장 공간이 확인되지 않았어요.");
        }
        boolean weightNeeded = needs.carry() != Carry.HOME
                || needs.required().maxWeightKg() != null || needs.preferred().maxWeightKg() != null;
        if (weightNeeded && offer.weightKg() == null) {
            add(unknown, "WEIGHT_UNKNOWN", "무게가 확인되지 않았어요.");
        }
        if (needs.carry() == Carry.DAILY && offer.batteryWh() == null) {
            add(unknown, "BATTERY_UNKNOWN", "배터리 용량이 확인되지 않았어요.");
        }
        if (relevance.needsColor() && !profile.gamut().hasCoverage()) {
            add(unknown, "COLOR_UNKNOWN", "색역 커버리지가 확인되지 않았어요.");
        }
        if (relevance.needsTgp() && profile.externalGpu() && offer.tgpWatt() == null) {
            add(unknown, "TGP_UNKNOWN", "외장 GPU의 소비전력이 확인되지 않았어요.");
        }
        boolean upgradeCondition = needs.required().ramUpgradeable() != null
                || needs.preferred().ramUpgradeable() != null;
        if (upgradeCondition && offer.ramUpgradeable() == null) {
            add(unknown, "RAM_UPGRADE_UNKNOWN", "RAM 증설 가능 여부가 확인되지 않았어요.");
        }
        boolean screenCondition = needs.required().minScreenInch() != null
                || needs.required().maxScreenInch() != null
                || needs.preferred().minScreenInch() != null
                || needs.preferred().maxScreenInch() != null;
        if (screenCondition && offer.screenInch() == null) {
            add(unknown, "SCREEN_UNKNOWN", "화면 크기가 확인되지 않았어요.");
        }
        if (needs.carryCharger()) {
            add(unknown, "CHARGER_WEIGHT_UNKNOWN", "충전기 무게가 확인되지 않아 총 무게에 포함하지 않았어요.");
        }
        if (windowsCostUnknown) {
            add(unknown, "WINDOWS_COST_UNKNOWN", "윈도우 구입비는 별도이며 확인되지 않아 총비용에 포함하지 않았어요.");
        }
        return unknown;
    }

    static Map<String, Note> collectCheckUnknowns(
            BuyerNeeds needs,
            LaptopOffer offer,
            Assessor.Profile profile,
            boolean priceMissing,
            boolean windowsCostUnknown
    ) {
        Map<String, Note> unknown = new LinkedHashMap<>();
        Assessment assessment = profile.assessment();
        Relevance relevance = relevance(needs, profile);
        if (offer.ramUpgradeable() == null) {
            add(unknown, "RAM_UPGRADE_UNKNOWN", "RAM 증설 가능 여부가 확인되지 않았어요.");
        }
        if (profile.os() == OsKind.UNKNOWN) {
            add(unknown, "OS_UNKNOWN", "운영체제가 확인되지 않았어요.");
        }
        if (offer.weightKg() == null) {
            add(unknown, "WEIGHT_UNKNOWN", "무게가 확인되지 않았어요.");
        }
        if (priceMissing) {
            add(unknown, "PRICE_UNKNOWN", "판매 가격이 확인되지 않았어요.");
        }
        if (relevance.needsCpu()
                && (offer.cpu() == null || offer.cpu().isBlank() || assessment.cpuTier() == null)) {
            add(unknown, "CPU_UNKNOWN", "CPU 정보를 확인하지 못했어요.");
        }
        if (relevance.needsGpu()
                && (offer.gpu() == null || offer.gpu().isBlank() || assessment.gpuTier() == null)) {
            add(unknown, "GPU_UNKNOWN", "GPU 정보를 확인하지 못했어요.");
        }
        if (offer.ramGb() == null) {
            add(unknown, "RAM_UNKNOWN", "RAM 용량이 확인되지 않았어요.");
        }
        if (relevance.needsStorage() && offer.storageGb() == null) {
            add(unknown, "STORAGE_UNKNOWN", "저장 공간이 확인되지 않았어요.");
        }
        if (offer.screenInch() == null) {
            add(unknown, "SCREEN_UNKNOWN", "화면 크기가 확인되지 않았어요.");
        }
        if (offer.batteryWh() == null) {
            add(unknown, "BATTERY_UNKNOWN", "배터리 용량이 확인되지 않았어요.");
        }
        if (offer.brightnessNit() == null) {
            add(unknown, "BRIGHTNESS_UNKNOWN", "화면 밝기가 확인되지 않았어요.");
        }
        if (relevance.needsColor() && !profile.gamut().hasCoverage()) {
            add(unknown, "COLOR_UNKNOWN", "색역 커버리지가 확인되지 않았어요.");
        }
        if (relevance.needsTgp() && profile.externalGpu() && offer.tgpWatt() == null) {
            add(unknown, "TGP_UNKNOWN", "외장 GPU의 TGP가 확인되지 않았어요.");
        }
        if (needs.carryCharger()) {
            add(unknown, "CHARGER_WEIGHT_UNKNOWN", "충전기 무게가 확인되지 않아 총 무게에 포함하지 않았어요.");
        }
        if (windowsCostUnknown) {
            add(unknown, "WINDOWS_COST_UNKNOWN", "윈도우 구입비는 별도이며 확인되지 않아 총비용에 포함하지 않았어요.");
        }
        if (assessment.fits().getOrDefault(needs.primaryPurpose(), Fit.UNKNOWN) == Fit.UNKNOWN) {
            add(unknown, "PRIMARY_FIT_UNKNOWN", "주 용도 판정에 필요한 정보가 부족해요.");
        }
        for (Purpose purpose : needs.secondaryPurposes()) {
            if (assessment.fits().getOrDefault(purpose, Fit.UNKNOWN) == Fit.UNKNOWN) {
                add(unknown, "PURPOSE_UNKNOWN", "부가 용도 판정에 필요한 정보가 부족해요.");
                break;
            }
        }
        return unknown;
    }

    private static Relevance relevance(BuyerNeeds needs, Assessor.Profile profile) {
        Set<Purpose> related = EnumSet.noneOf(Purpose.class);
        related.add(needs.primaryPurpose());
        related.addAll(needs.secondaryPurposes());
        boolean needsCpu = false;
        boolean needsGpu = false;
        boolean needsStorage = false;
        boolean needsColor = false;
        boolean needsTgp = false;
        for (Purpose purpose : related) {
            switch (purpose) {
                case DOCUMENT -> needsCpu = true;
                case CODING -> {
                    needsCpu = true;
                    needsStorage = true;
                }
                case PHOTO_DESIGN -> {
                    needsCpu = true;
                    needsStorage = true;
                    needsColor = true;
                }
                case VIDEO_EDIT -> {
                    needsCpu = true;
                    needsGpu = true;
                    needsStorage = needsStorage || !profile.mac();
                }
                case LIGHT_GAME -> {
                    needsCpu = true;
                    needsGpu = true;
                }
                case HEAVY_GAME -> {
                    needsCpu = true;
                    needsGpu = true;
                    needsTgp = true;
                }
                case CAD_3D -> {
                    needsCpu = true;
                    needsGpu = true;
                }
            }
        }
        return new Relevance(needsCpu, needsGpu, needsStorage, needsColor, needsTgp);
    }

    private record Relevance(
            boolean needsCpu,
            boolean needsGpu,
            boolean needsStorage,
            boolean needsColor,
            boolean needsTgp
    ) {
    }

    static String sellerQuestion(String code) {
        return switch (code) {
            case "PRICE_UNKNOWN" -> "이 상품의 판매 가격은 얼마인가요?";
            case "OS_UNKNOWN" -> "이 상품의 운영체제는 무엇인가요? 윈도우가 포함되어 있나요?";
            case "WEIGHT_UNKNOWN" -> "이 상품의 무게는 몇 kg인가요?";
            case "RAM_UNKNOWN" -> "이 상품의 RAM 용량은 몇 GB인가요?";
            case "RAM_UPGRADE_UNKNOWN" -> "이 상품은 RAM을 직접 추가할 수 있나요? 빈 슬롯이 몇 개인지 알려 주세요.";
            case "STORAGE_UNKNOWN" -> "이 상품의 저장 공간은 몇 GB인가요?";
            case "SCREEN_UNKNOWN" -> "이 상품의 화면 크기는 몇 형인가요?";
            case "CPU_UNKNOWN" -> "이 상품의 CPU 모델명을 알려 주세요.";
            case "GPU_UNKNOWN" -> "이 상품의 GPU 모델명을 알려 주세요.";
            case "COLOR_UNKNOWN" -> "이 상품 화면의 sRGB와 DCI-P3 색역 커버리지는 몇 %인가요?";
            case "BRIGHTNESS_UNKNOWN" -> "이 상품 화면의 밝기는 몇 니트인가요?";
            case "BATTERY_UNKNOWN" -> "이 상품의 배터리 용량은 몇 Wh인가요?";
            case "TGP_UNKNOWN" -> "외장 GPU의 TGP는 몇 W인가요?";
            case "CHARGER_WEIGHT_UNKNOWN" -> "충전기 무게는 몇 kg인가요?";
            case "WINDOWS_COST_UNKNOWN" -> "윈도우 정품 라이선스가 함께 제공되나요?";
            case "PRIMARY_FIT_UNKNOWN" -> "주 용도 판정에 필요한 CPU·GPU·RAM 사양을 알려 주세요.";
            case "PURPOSE_UNKNOWN" -> "부가 용도에 필요한 CPU·GPU·RAM 사양을 알려 주세요.";
            default -> "이 상품의 추가 정보를 알려 주세요.";
        };
    }

    private static void add(Map<String, Note> unknown, String code, String text) {
        unknown.putIfAbsent(code, new Note(code, text));
    }
}
