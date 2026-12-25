package going9.laptopgg.recommendation;

import java.util.Comparator;
import java.util.List;

final class NoteText {
    private NoteText() {
    }

    static String primarySufficient(Purpose purpose) {
        return switch (purpose) {
            case DOCUMENT -> "문서 작업과 강의 듣기에 충분해요.";
            case CODING -> "코딩하고 여러 프로그램을 함께 켜기에 충분해요.";
            case PHOTO_DESIGN -> "사진 보정과 디자인 작업을 하기에 충분해요.";
            case VIDEO_EDIT -> "영상 편집을 하기에 충분해요.";
            case LIGHT_GAME -> "롤·발로란트 같은 게임을 하기에 충분해요.";
            case HEAVY_GAME -> "고사양 게임을 하기에 충분해요.";
            case CAD_3D -> "CAD·3D 작업을 하기에 충분해요.";
        };
    }

    static String primaryPossibleCaution(Purpose purpose) {
        return switch (purpose) {
            case DOCUMENT -> "문서 작업과 강의 듣기에는 가능한 수준이지만 여유가 크지 않아요.";
            case CODING -> "코딩을 하기에는 가능한 수준이지만 여러 프로그램을 함께 쓰면 여유가 크지 않아요.";
            case PHOTO_DESIGN -> "사진 보정과 디자인 작업을 하기에는 가능한 수준이지만 여유가 크지 않아요.";
            case VIDEO_EDIT -> "영상 편집을 하기에는 가능한 수준이지만 여유가 크지 않아요.";
            case LIGHT_GAME -> "롤·발로란트 같은 게임을 하기에는 가능한 수준이지만 여유가 크지 않아요.";
            case HEAVY_GAME -> "고사양 게임을 하기에는 가능한 수준이지만 여유가 크지 않아요.";
            case CAD_3D -> "CAD·3D 작업을 하기에는 가능한 수준이지만 여유가 크지 않아요.";
        };
    }

    static String primaryInsufficientCaution(Purpose purpose) {
        return switch (purpose) {
            case DOCUMENT -> "문서 작업과 강의 듣기에는 성능이 부족해요.";
            case CODING -> "코딩을 하기에는 성능이 부족해요.";
            case PHOTO_DESIGN -> "사진 보정과 디자인 작업을 하기에는 성능이 부족해요.";
            case VIDEO_EDIT -> "영상 편집을 하기에는 성능이 부족해요.";
            case LIGHT_GAME -> "롤·발로란트 같은 게임을 하기에는 성능이 부족해요.";
            case HEAVY_GAME -> "고사양 게임을 하기에는 성능이 부족해요.";
            case CAD_3D -> "CAD·3D 작업을 하기에는 성능이 부족해요.";
        };
    }

    static String secondarySufficient(Purpose purpose) {
        return actionTopic(purpose) + "도 함께 하기에 충분해요.";
    }

    static String secondaryPossible(Purpose purpose) {
        return actionTopic(purpose) + "도 함께 할 수 있어요.";
    }

    static String secondaryInsufficient(Purpose purpose) {
        return actionTopic(purpose) + "도 함께 하기에는 성능이 부족해요.";
    }

    static String actionTopic(Purpose purpose) {
        return switch (purpose) {
            case DOCUMENT -> "문서 작업과 강의 듣기";
            case CODING -> "코딩";
            case PHOTO_DESIGN -> "사진 보정과 디자인 작업";
            case VIDEO_EDIT -> "영상 편집";
            case LIGHT_GAME -> "롤·발로란트 같은 게임";
            case HEAVY_GAME -> "고사양 게임";
            case CAD_3D -> "CAD·3D 작업";
        };
    }

    static String purposeLabel(Purpose purpose) {
        return switch (purpose) {
            case DOCUMENT -> "문서 작업";
            case CODING -> "코딩";
            case PHOTO_DESIGN -> "사진·디자인";
            case VIDEO_EDIT -> "영상 편집";
            case LIGHT_GAME -> "가벼운 게임";
            case HEAVY_GAME -> "고사양 게임";
            case CAD_3D -> "CAD·3D 작업";
        };
    }

    static List<Purpose> sortedSecondary(BuyerNeeds needs) {
        return needs.secondaryPurposes().stream()
                .sorted(Comparator.comparingInt(Enum::ordinal)).toList();
    }
}
