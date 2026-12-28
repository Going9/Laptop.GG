package going9.laptopgg.web.view;

import going9.laptopgg.recommendation.Condition;
import going9.laptopgg.recommendation.Difference;
import going9.laptopgg.recommendation.Note;
import going9.laptopgg.recommendation.Purpose;
import going9.laptopgg.recommendation.Relaxation;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

final class ResultShortCopy {
    private static final Pattern CARRY_WEIGHT_TARGET = Pattern.compile(
            "이동 기준\\s*([0-9]+(?:\\.[0-9]+)?)kg");

    private ResultShortCopy() {
    }

    static String caution(Note note, Integer ramGb, Boolean ramUpgradeable, Integer storageGb, boolean hasWindowsLicense) {
        return switch (note.code()) {
            case "PRIMARY_FIT_POSSIBLE" -> "주 용도에 여유가 크지 않아요.";
            case "WINDOWS_PURCHASE_REQUIRED" -> hasWindowsLicense
                    ? "윈도우를 직접 설치해야 해요."
                    : "윈도우를 따로 사서 설치해야 해요.";
            case "RAM_UPGRADE_FIXED" -> "RAM을 나중에 못 늘려요.";
            case "RAM_LOW" -> ramGb == null ? note.text()
                    : "RAM " + ramGb + "GB"
                            + (Boolean.TRUE.equals(ramUpgradeable)
                                    ? "가 부족하면 늘릴 수 있어요."
                                    : "는 부족할 수 있어요.");
            case "STORAGE_LOW" -> storageGb == null
                    ? note.text()
                    : "저장 " + storageGb + "GB는 부족할 수 있어요.";
            case "BRIGHTNESS_LOW" -> "밝은 곳에선 어두울 수 있어요.";
            case "SRGB_LOW" -> "사진 색을 맞추는 데는 안 맞아요.";
            case "WEIGHT_HEAVY" -> "들고 다니기 무거울 수 있어요.";
            case "CARRY_WEIGHT" -> carryWeight(note.text());
            case "SNAPDRAGON_COMPAT" -> "일부 프로그램이 안 될 수 있어요.";
            case "MAC_COMPAT" -> "윈도우 전용 앱은 바로 못 써요.";
            default -> note.text();
        };
    }

    private static String carryWeight(String original) {
        String text = original == null ? "" : original;
        Matcher matcher = CARRY_WEIGHT_TARGET.matcher(text);
        return matcher.find() ? "이동 기준 " + matcher.group(1) + "kg을 넘어요." : original;
    }

    static String unknownLabel(Note note) {
        return switch (note.code()) {
            case "COLOR_UNKNOWN" -> "화면 색 범위";
            case "BATTERY_UNKNOWN" -> "배터리 용량";
            case "TGP_UNKNOWN" -> "그래픽 소비전력";
            case "RAM_UPGRADE_UNKNOWN" -> "RAM 추가 가능 여부";
            case "WINDOWS_COST_UNKNOWN" -> "윈도우 구입비";
            case "CHARGER_WEIGHT_UNKNOWN" -> "충전기 무게";
            case "WEIGHT_UNKNOWN" -> "무게";
            case "OS_UNKNOWN" -> "운영체제";
            case "CPU_UNKNOWN" -> "CPU";
            case "GPU_UNKNOWN" -> "GPU";
            case "RAM_UNKNOWN" -> "RAM 용량";
            case "STORAGE_UNKNOWN" -> "저장 공간";
            case "SCREEN_UNKNOWN" -> "화면 크기";
            case "PRIMARY_FIT_UNKNOWN" -> "주 용도 판정";
            case "PURPOSE_UNKNOWN" -> "함께 쓰는 용도 판정";
            default -> note.text();
        };
    }

    static String unknownSentence(List<String> labels) {
        if (labels == null || labels.isEmpty()) {
            return "";
        }
        String last = labels.get(labels.size() - 1);
        return String.join(", ", labels) + topicParticle(last) + " 확인하지 못했어요.";
    }

    private static String topicParticle(String label) {
        if (label == null || label.isBlank()) {
            return "는";
        }
        char last = label.trim().charAt(label.trim().length() - 1);
        if (last >= 0xAC00 && last <= 0xD7A3) {
            return (last - 0xAC00) % 28 == 0 ? "는" : "은";
        }
        return "는";
    }

    static String reason(Note note) {
        return note.text();
    }

    static String difference(Difference difference, String originalText) {
        String base = difference.baseValue();
        String other = difference.otherValue();
        if (base == null || other == null || base.isBlank() || other.isBlank()) {
            return originalText;
        }
        String field = difference.field() == null ? "" : difference.field();
        return switch (field) {
            case "weight" -> "무게 " + base + " → " + other + "kg";
            case "battery" -> "배터리 " + base + " → " + other + "Wh";
            case "ram" -> "RAM " + base + " → " + other + "GB";
            case "storage" -> "저장 " + storageLabel(base, false) + " → " + storageLabel(other, true);
            case "screenSize" -> "화면 " + base + " → " + other + "형";
            case "cpuTier" -> tierText("처리 속도", base, other, difference.direction(), "빨라요", "느려요", originalText);
            case "gpuTier" -> tierText("그래픽", base, other, difference.direction(), "높아요", "낮아요", originalText);
            case "os" -> osText(base, other, originalText);
            default -> originalText;
        };
    }

    private static String storageLabel(String raw, boolean withUnit) {
        try {
            int gb = Integer.parseInt(raw.trim());
            if (gb >= 1024 && gb % 1024 == 0) {
                return (gb / 1024) + "TB";
            }
            return withUnit ? gb + "GB" : gb + "";
        } catch (NumberFormatException ex) {
            return withUnit ? raw + "GB" : raw;
        }
    }

    private static String tierText(String label, String base, String other,
                                   Difference.Direction direction, String better, String worse,
                                   String fallback) {
        Integer before = parseInt(base);
        Integer after = parseInt(other);
        if (before == null || after == null) {
            return fallback;
        }
        int steps = Math.abs(after - before);
        String degree = steps >= 2 ? "크게" : "한 단계";
        return switch (direction) {
            case BETTER -> label + " " + degree + " " + better;
            case WORSE -> label + " " + degree + " " + worse;
            case NEUTRAL -> fallback;
        };
    }

    private static String osText(String base, String other, String fallback) {
        if (!"포함".equals(base) && !"미포함".equals(base)) {
            return fallback;
        }
        if (!"포함".equals(other) && !"미포함".equals(other)) {
            return fallback;
        }
        return "포함".equals(other) ? "운영체제 포함" : "운영체제 미포함";
    }

    private static Integer parseInt(String value) {
        try {
            return Integer.valueOf(value.trim());
        } catch (NumberFormatException ex) {
            return null;
        }
    }

    static String displayName(String name, Integer ramGb, Integer storageGb, String bodyLine) {
        return going9.laptopgg.catalog.LaptopDisplayTextPolicy.displayName(name, ramGb, storageGb, bodyLine);
    }

    static String performanceLine(String cpuLabel, String gpu) {
        List<String> parts = new ArrayList<>();
        String cpu = cpuLabel == null ? "" : cpuLabel.trim();
        cpu = cpu.replaceFirst("(?i)^(?:intel|인텔)\\s+", "");
        if (!cpu.isBlank()) {
            parts.add(cpu);
        }
        if (gpu != null && !gpu.isBlank()) {
            parts.add(gpu.trim());
        }
        return parts.isEmpty() ? null : String.join(" · ", parts);
    }

    static String bodyLine(Integer screenInch, Double weightKg, String os) {
        List<String> parts = new ArrayList<>();
        if (screenInch != null) {
            parts.add(screenInch + "형");
        }
        if (weightKg != null) {
            parts.add(compact(weightKg) + "kg");
        }
        if (os != null && !os.isBlank()) {
            parts.add(os.trim());
        }
        return parts.isEmpty() ? null : String.join(" · ", parts);
    }

    static String relaxationLabel(Relaxation relaxation) {
        return switch (relaxation.kind()) {
            case ALLOW_SELF_INSTALL -> "윈도우 직접 설치하기";
            case SECONDARY_PURPOSE -> {
                Purpose purpose = parsePurpose(relaxation.value());
                yield (purpose == null ? relaxation.value() : Labels.needsPurpose(purpose)) + " 빼기";
            }
            case RAISE_BUDGET -> "예산 올리기";
            case ALLOW_SELF_INSTALL_AND_RAISE_BUDGET -> "직접 설치하고 예산 올리기";
            case ALLOW_MACOS -> "맥북도 보기";
            case CONDITION -> conditionRelaxationLabel(relaxation);
            case HEAVIER -> "더 무거운 상품도 허용하기";
            case PREFERRED_CONDITION -> "선호 조건 " + relaxation.value() + " 양보하기";
        };
    }

    static String relaxationBadge(Relaxation relaxation) {
        return switch (relaxation.kind()) {
            case RAISE_BUDGET -> "예산 " + wonText(relaxation.value()) + "이면";
            case ALLOW_SELF_INSTALL -> "윈도우를 직접 설치하면";
            case ALLOW_SELF_INSTALL_AND_RAISE_BUDGET ->
                    "직접 설치하고 예산 " + wonText(relaxation.value()) + "이면";
            case ALLOW_MACOS -> "맥북도 괜찮다면";
            case SECONDARY_PURPOSE -> {
                Purpose purpose = parsePurpose(relaxation.value());
                String label = purpose == null ? relaxation.value() : Labels.needsPurpose(purpose);
                yield label + objectParticle(label) + " 빼면";
            }
            case CONDITION -> conditionRelaxationBadge(relaxation);
            case HEAVIER -> "무게 기준을 넓히면";
            case PREFERRED_CONDITION -> "선호 조건을 양보하면";
        };
    }


    private static String conditionRelaxationLabel(Relaxation relaxation) {
        Condition condition = relaxation.condition();
        String value = relaxation.value();
        if (condition == null) {
            return "조건 완화";
        }
        return switch (condition) {
            case WEIGHT -> value + "kg까지 보기";
            case RAM -> "RAM " + value + "GB까지 보기";
            case STORAGE -> "저장 " + value + "GB까지 보기";
            case SCREEN_MIN, SCREEN_MAX -> "화면 " + value + "형까지 보기";
            case RAM_UPGRADE -> "RAM 추가 조건 빼기";
            default -> condition.label() + " " + value + "까지 보기";
        };
    }

    private static String conditionRelaxationBadge(Relaxation relaxation) {
        Condition condition = relaxation.condition();
        String value = relaxation.value();
        if (condition == null) {
            return "조건을 바꾸면";
        }
        return switch (condition) {
            case WEIGHT -> "무게 " + value + "kg까지 보면";
            case RAM -> "RAM " + value + "GB까지 보면";
            case STORAGE -> "저장 공간 " + value + "GB까지 보면";
            case SCREEN_MIN, SCREEN_MAX -> "화면 " + value + "형까지 보면";
            case RAM_UPGRADE -> "RAM 추가 조건을 빼면";
            default -> condition.label() + " " + value + "까지 보면";
        };
    }

    private static String wonText(String raw) {
        try {
            return String.format(Locale.KOREA, "%,d원", Long.parseLong(raw.trim()));
        } catch (RuntimeException ex) {
            return raw + "원";
        }
    }

    private static String objectParticle(String label) {
        if (label == null || label.isBlank()) {
            return "를";
        }
        char last = label.trim().charAt(label.trim().length() - 1);
        if (last >= 0xAC00 && last <= 0xD7A3) {
            return (last - 0xAC00) % 28 == 0 ? "를" : "을";
        }
        return "를";
    }

    static String relaxationAmount(Relaxation relaxation, boolean hasWindowsLicense, Integer windowsLicenseWon) {
        String amount = String.format(Locale.KOREA, "%,d원", relaxation.exampleTotalCostWon());
        boolean selfInstall = relaxation.kind() == Relaxation.Kind.ALLOW_SELF_INSTALL
                || relaxation.kind() == Relaxation.Kind.ALLOW_SELF_INSTALL_AND_RAISE_BUDGET;
        if (selfInstall && !hasWindowsLicense && windowsLicenseWon == null) {
            return amount + " + 윈도우 구입비";
        }
        return amount;
    }

    private static Purpose parsePurpose(String value) {
        if (value == null) {
            return null;
        }
        try {
            return Purpose.valueOf(value.trim().toUpperCase(Locale.ROOT));
        } catch (IllegalArgumentException ex) {
            return null;
        }
    }

    private static String compact(double value) {
        return BigDecimal.valueOf(value).stripTrailingZeros().toPlainString();
    }
}
