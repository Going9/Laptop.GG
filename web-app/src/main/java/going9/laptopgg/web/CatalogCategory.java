package going9.laptopgg.web;

import going9.laptopgg.recommendation.Assessment;
import going9.laptopgg.recommendation.Fit;
import going9.laptopgg.recommendation.LaptopOffer;
import going9.laptopgg.recommendation.Purpose;
import going9.laptopgg.recommendation.RecommendationEngine;

public enum CatalogCategory {
    ALL("전체", "newest"),
    DOCUMENT("문서·강의", "price"),
    CODING("코딩", "price"),
    PHOTO_DESIGN("사진·디자인", "price"),
    VIDEO_EDIT("영상 편집", "price"),
    LIGHT_GAME("롤·발로란트", "price"),
    HEAVY_GAME("고사양 게임", "price"),
    CAD_3D("CAD·3D", "price"),
    LIGHTWEIGHT("가벼운 노트북", "weight");

    private final String label;
    private final String defaultSort;

    CatalogCategory(String label, String defaultSort) {
        this.label = label;
        this.defaultSort = defaultSort;
    }

    public String label() {
        return label;
    }

    public String defaultSort() {
        return defaultSort;
    }

    public boolean matches(LaptopOffer offer, RecommendationEngine engine) {
        if (this == ALL) {
            return true;
        }
        if (this == LIGHTWEIGHT) {
            return offer.weightKg() != null && offer.weightKg() <= 1.3;
        }
        Assessment assessment = engine.assess(offer);
        return switch (this) {
            case DOCUMENT -> sufficient(assessment, Purpose.DOCUMENT)
                    && !meets(assessment, Purpose.HEAVY_GAME);
            case CODING -> sufficient(assessment, Purpose.CODING);
            case PHOTO_DESIGN -> sufficient(assessment, Purpose.PHOTO_DESIGN);
            case VIDEO_EDIT -> sufficient(assessment, Purpose.VIDEO_EDIT);
            case LIGHT_GAME -> sufficient(assessment, Purpose.LIGHT_GAME);
            case HEAVY_GAME -> sufficient(assessment, Purpose.HEAVY_GAME);
            case CAD_3D -> sufficient(assessment, Purpose.CAD_3D);
            case ALL, LIGHTWEIGHT -> true;
        };
    }

    static CatalogCategory fromName(String raw) {
        for (CatalogCategory value : values()) {
            if (value.name().equals(raw)) {
                return value;
            }
        }
        return null;
    }

    static CatalogCategory fromLegacy(String raw) {
        return switch (raw) {
            case "OFFICE_STUDY" -> DOCUMENT;
            case "PORTABLE_OFFICE" -> LIGHTWEIGHT;
            case "BATTERY_FIRST" -> ALL;
            case "CASUAL_GAME", "ONLINE_GAME" -> LIGHT_GAME;
            case "AAA_GAME" -> HEAVY_GAME;
            case "CREATOR" -> PHOTO_DESIGN;
            default -> null;
        };
    }

    private static boolean sufficient(Assessment assessment, Purpose purpose) {
        return assessment.fits().getOrDefault(purpose, Fit.UNKNOWN) == Fit.SUFFICIENT;
    }

    private static boolean meets(Assessment assessment, Purpose purpose) {
        Fit fit = assessment.fits().getOrDefault(purpose, Fit.UNKNOWN);
        return fit == Fit.POSSIBLE || fit == Fit.SUFFICIENT;
    }
}
