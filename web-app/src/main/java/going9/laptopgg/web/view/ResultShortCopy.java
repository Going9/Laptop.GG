package going9.laptopgg.web.view;

import going9.laptopgg.recommendation.Carry;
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
    private static final Pattern TRAILING_CAPACITY = Pattern.compile(
            "\\s*\\(\\s*(\\d+)\\s*GB\\s*/\\s*(\\d+)\\s*GB\\s*\\)\\s*$", Pattern.CASE_INSENSITIVE);
    private static final Pattern WINDOWS_11_TOKEN = Pattern.compile(
            "(?i)(?<![A-Za-z0-9])(?:WIN\\s*11|W11)(?![A-Za-z0-9])");
    private static final Pattern CARRY_WEIGHT_TARGET = Pattern.compile(
            "이동 기준\\s*([0-9]+(?:\\.[0-9]+)?)kg");

    private ResultShortCopy() {
    }

    static String caution(Note note, Integer ramGb, Integer storageGb, boolean hasWindowsLicense) {
        return switch (note.code()) {
            case "PRIMARY_FIT_POSSIBLE" -> "주 용도에 여유가 크지 않아요.";
            case "WINDOWS_PURCHASE_REQUIRED" -> hasWindowsLicense
                    ? "윈도우를 직접 설치해야 해요."
                    : "윈도우를 따로 사서 설치해야 해요.";
            case "RAM_UPGRADE_FIXED" -> "RAM을 나중에 못 늘려요.";
            case "RAM_LOW" -> ramGb == null ? note.text() : "RAM " + ramGb + "GB는 부족할 수 있어요.";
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

    static String reason(Note note, Carry carry) {
        return switch (note.code()) {
            case "MOBILITY_OK" -> (carry == Carry.DAILY ? "매일" : "가끔") + " 들고 다니기 좋아요.";
            case "RAM_OK" -> "여러 작업을 함께 하기 무난해요.";
            case "STORAGE_OK" -> "저장 공간이 넉넉해요.";
            case "COLOR_GAMUT_OK" -> "색역이 넓어 사진 작업에 좋아요.";
            case "BATTERY_OK" -> "배터리 용량이 넉넉해요.";
            default -> note.text();
        };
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
            case "storage" -> "저장 " + base + " → " + other + "GB";
            case "screenSize" -> "화면 " + base + " → " + other + "형";
            case "cpuTier" -> tierText("처리 속도", base, other, difference.direction(), "빨라요", "느려요", originalText);
            case "gpuTier" -> tierText("그래픽", base, other, difference.direction(), "높아요", "낮아요", originalText);
            case "os" -> osText(base, other, originalText);
            default -> originalText;
        };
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
        if (name == null) {
            return null;
        }
        String result = name.trim();
        Matcher capacity = TRAILING_CAPACITY.matcher(result);
        if (capacity.find() && ramGb != null && storageGb != null
                && Integer.parseInt(capacity.group(1)) == ramGb
                && Integer.parseInt(capacity.group(2)) == storageGb) {
            result = result.substring(0, capacity.start()).trim();
        }
        if (bodyLine != null && bodyLine.replaceAll("\\s+", "").contains("윈도우11")) {
            result = WINDOWS_11_TOKEN.matcher(result).replaceAll(" ");
        }
        return result.replaceAll("\\s+", " ").trim();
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

    static String capacityLine(Integer ramGb, Integer storageGb) {
        List<String> parts = new ArrayList<>();
        if (ramGb != null) {
            parts.add("RAM " + ramGb + "GB");
        }
        if (storageGb != null) {
            parts.add("SSD " + storageGb + "GB");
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
            case RAISE_WEIGHT -> relaxation.value() + "kg까지 보기";
            case DROP_RAM_UPGRADE -> "RAM 추가 조건 빼기";
            case LOWER_RAM -> "RAM " + relaxation.value() + "GB까지 보기";
            case LOWER_STORAGE -> "저장 " + relaxation.value() + "GB까지 보기";
            case WIDEN_SCREEN -> "화면 " + relaxation.value() + "형까지 보기";
            default -> Labels.relaxation(relaxation);
        };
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
