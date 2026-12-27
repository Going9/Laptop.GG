package going9.laptopgg.web.view;

import going9.laptopgg.recommendation.Carry;
import going9.laptopgg.recommendation.Exclusion;
import going9.laptopgg.recommendation.Fit;
import going9.laptopgg.recommendation.OsChoice;
import going9.laptopgg.recommendation.Purpose;

import java.util.Locale;

public final class Labels {
    private Labels() {
    }

    public static String purpose(Purpose purpose) {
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

    public static String needsPurpose(Purpose purpose) {
        return switch (purpose) {
            case DOCUMENT -> "문서·강의";
            case CODING -> "코딩";
            case PHOTO_DESIGN -> "사진·디자인";
            case VIDEO_EDIT -> "영상 편집";
            case LIGHT_GAME -> "롤·발로란트";
            case HEAVY_GAME -> "고사양 게임";
            case CAD_3D -> "CAD·3D";
        };
    }

    public static String carry(Carry carry) {
        return switch (carry) {
            case DAILY -> "매일 휴대";
            case SOMETIMES -> "가끔 휴대";
            case HOME -> "거의 집에서";
        };
    }

    public static String os(OsChoice choice) {
        return switch (choice) {
            case WINDOWS_PREINSTALLED -> "윈도우 포함";
            case WINDOWS_SELF_INSTALL -> "윈도우 직접 설치 가능";
            case MACOS -> "맥북도 괜찮아요";
        };
    }

    public static String wonShort(long amount) {
        if (amount > 0 && amount % 10_000 == 0) {
            return (amount / 10_000) + "만원";
        }
        return String.format(Locale.KOREA, "%,d원", amount);
    }

    public static String fit(Fit fit) {
        return switch (fit) {
            case UNKNOWN -> "확인 필요";
            case INSUFFICIENT -> "부족";
            case POSSIBLE -> "가능";
            case SUFFICIENT -> "충분";
        };
    }

    public static String exclusion(Exclusion exclusion) {
        return switch (exclusion) {
            case NOT_LINKED -> "판매 링크를 확인하지 못했어요";
            case OPTION_UNVERIFIED -> "판매 옵션을 확인하지 못했어요";
            case NOT_AVAILABLE -> "지금 판매하지 않아요";
            case STALE_PRICE -> "가격을 최근에 확인하지 못했어요";
            case SPEC_HELD -> "사양을 확인하는 중이에요";
            case REQUIRED_VIOLATED -> "꼭 필요한 조건에 맞지 않아요";
            case REQUIRED_UNKNOWN -> "꼭 필요한 사양을 확인하지 못했어요";
            case OS_MISMATCH -> "원하는 운영체제가 아니에요";
            case OVER_BUDGET -> "예산을 넘어요";
            case PURPOSE_INSUFFICIENT -> "고른 용도에 성능이 부족해요";
            case PURPOSE_UNKNOWN -> "고른 용도 성능을 확인하지 못했어요";
        };
    }

}
