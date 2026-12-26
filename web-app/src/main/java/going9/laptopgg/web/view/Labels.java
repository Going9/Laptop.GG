package going9.laptopgg.web.view;

import going9.laptopgg.recommendation.Carry;
import going9.laptopgg.recommendation.Exclusion;
import going9.laptopgg.recommendation.Fit;
import going9.laptopgg.recommendation.OsChoice;
import going9.laptopgg.recommendation.PurchaseCheck;
import going9.laptopgg.recommendation.Purpose;
import going9.laptopgg.recommendation.Relaxation;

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

    public static String relaxation(Relaxation relaxation) {
        return relaxation(relaxation, false, null);
    }

    public static String relaxation(
            Relaxation relaxation, boolean hasWindowsLicense, Integer windowsLicenseWon) {
        String value = relaxation.value();
        return switch (relaxation.kind()) {
            case RAISE_BUDGET -> "예산을 " + won(value) + "까지 올리기";
            case ALLOW_SELF_INSTALL_AND_RAISE_BUDGET ->
                    selfInstallAndRaiseBudget(value, hasWindowsLicense, windowsLicenseWon);
            case ALLOW_SELF_INSTALL -> "윈도우 직접 설치도 허용하기";
            case ALLOW_MACOS -> "macOS도 허용하기";
            case RAISE_WEIGHT -> "최대 무게를 " + value + "kg까지 늘리기";
            case DROP_RAM_UPGRADE -> "RAM 증설 가능 조건 빼기";
            case LOWER_RAM -> "최소 RAM을 " + value + "GB로 낮추기";
            case LOWER_STORAGE -> "최소 저장 공간을 " + value + "GB로 낮추기";
            case WIDEN_SCREEN -> "화면 크기 조건을 " + value + "형까지 넓히기";
            case HEAVIER -> "더 무거운 상품도 허용하기";
            case SECONDARY_PURPOSE -> "부가 용도 " + purposeOrRaw(value) + " 빼기";
            case PREFERRED_CONDITION -> "선호 조건 " + value + " 양보하기";
        };
    }

    private static String selfInstallAndRaiseBudget(
            String raw, boolean hasWindowsLicense, Integer windowsLicenseWon) {
        String amount = wonFull(raw);
        if (!hasWindowsLicense && windowsLicenseWon != null) {
            return "윈도우를 직접 설치하면 윈도우 구입비를 더해 " + amount + "부터 있어요.";
        }
        String base = "윈도우를 직접 설치하면 " + amount + "부터 있어요.";
        return hasWindowsLicense ? base : base + " 윈도우 구입비는 별도예요.";
    }

    private static String wonFull(String raw) {
        try {
            return String.format(Locale.KOREA, "%,d원", Long.parseLong(raw));
        } catch (NumberFormatException ex) {
            return raw + "원";
        }
    }

    public static String verdict(PurchaseCheck.Verdict verdict) {
        return switch (verdict) {
            case BUY -> "사도 괜찮아요";
            case CONDITIONAL -> "조건부로 괜찮아요";
            case OTHER_OPTION -> "다른 옵션이 나아요";
            case INSUFFICIENT_INFO -> "정보가 부족해 판단을 미룰게요";
        };
    }

    public static String sourceType(String sourceType) {
        return switch (sourceType == null ? "" : sourceType) {
            case "MANUFACTURER" -> "제조사";
            case "RETAILER" -> "판매처";
            case "REVIEW" -> "리뷰";
            default -> sourceType == null ? "" : sourceType;
        };
    }

    public static String field(String field) {
        return switch (field == null ? "" : field) {
            case "cpuManufacturer" -> "CPU 제조사";
            case "cpu" -> "CPU";
            case "graphicsType" -> "그래픽";
            case "weight" -> "무게";
            case "resolution" -> "해상도";
            case "brightness" -> "밝기";
            case "refreshRate" -> "화면 주사율";
            case "ramType" -> "RAM 종류";
            case "ramReplaceable" -> "RAM 교체";
            case "tgp" -> "GPU 전력";
            case "thunderboltCount" -> "썬더볼트 포트";
            case "usbCCount" -> "USB-C 포트";
            case "usbACount" -> "USB-A 포트";
            case "sdCard" -> "SD 카드 슬롯";
            case "supportsPdCharging" -> "USB-C 충전";
            case "batteryCapacity" -> "배터리 용량";
            case "storageSlotCount" -> "저장 슬롯";
            case "modelFamily" -> "모델 계열";
            default -> field == null ? "" : field;
        };
    }


    public static String evidenceValue(String field, String raw) {
        if (raw == null) {
            return "";
        }
        String value = raw.trim();
        if (value.isEmpty()) {
            return value;
        }
        String key = field == null ? "" : field;
        String lower = value.toLowerCase(Locale.ROOT);
        boolean yes = lower.equals("true") || lower.equals("1") || lower.equals("yes")
                || lower.equals("on") || lower.equals("y");
        boolean no = lower.equals("false") || lower.equals("0") || lower.equals("no")
                || lower.equals("off") || lower.equals("n");
        return switch (key) {
            case "ramReplaceable" -> yes ? "가능" : no ? "불가" : value;
            case "supportsPdCharging" -> yes ? "지원" : no ? "미지원" : value;
            case "tgp" -> lower.equals("0") || lower.equals("0.0") ? "내장 그래픽"
                    : appendUnit(value, "W");
            case "brightness" -> appendUnit(value, "니트");
            case "refreshRate" -> appendUnit(value, "Hz");
            case "batteryCapacity" -> appendUnit(value, "Wh");
            case "weight" -> appendUnit(value, "kg");
            case "storageCapacity", "ramSize" -> appendUnit(value, "GB");
            case "screenSize" -> appendUnit(value, "형");
            case "thunderboltCount", "usbCCount", "usbACount", "storageSlotCount" -> appendUnit(value, "개");
            default -> yes ? "예" : no ? "아니요" : value;
        };
    }

    private static String appendUnit(String value, String unit) {
        if (value.endsWith(unit) || value.toLowerCase(Locale.ROOT).endsWith(unit.toLowerCase(Locale.ROOT))) {
            return value;
        }
        return value + unit;
    }

    private static String purposeOrRaw(String value) {
        try {
            return purpose(Purpose.valueOf(value));
        } catch (RuntimeException ex) {
            return value;
        }
    }

    private static String won(String raw) {
        try {
            long value = Long.parseLong(raw);
            if (value % 10_000 == 0) {
                return (value / 10_000) + "만원";
            }
            return String.format("%,d원", value);
        } catch (NumberFormatException ex) {
            return raw + "원";
        }
    }
}
