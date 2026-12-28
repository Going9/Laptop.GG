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
        boolean weightNeeded = needs.carry() != Carry.HOME || hasCondition(needs, Condition.WEIGHT);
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
        boolean upgradeCondition = hasCondition(needs, Condition.RAM_UPGRADE);
        if (upgradeCondition && offer.ramUpgradeable() == null) {
            add(unknown, "RAM_UPGRADE_UNKNOWN", "RAM 증설 가능 여부가 확인되지 않았어요.");
        }
        boolean screenCondition = hasCondition(needs, Condition.SCREEN_MIN)
                || hasCondition(needs, Condition.SCREEN_MAX);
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

    private static boolean hasCondition(BuyerNeeds needs, Condition condition) {
        return needs.required().contains(condition)
                || needs.preferred().contains(condition)
                || needs.categoryPreferred().contains(condition);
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

    private static void add(Map<String, Note> unknown, String code, String text) {
        unknown.putIfAbsent(code, new Note(code, text));
    }
}
