package going9.laptopgg.recommendation;

import java.util.ArrayList;
import java.util.List;
import java.util.Objects;

final class Differences {
    private static final double EPS = 1e-9;

    private Differences() {
    }

    static List<Difference> compare(LaptopOffer base, LaptopOffer other) {
        List<Difference> result = new ArrayList<>();
        comparePrice(result, base, other);
        compareWeight(result, base, other);
        compareRam(result, base, other);
        compareStorage(result, base, other);
        Assessor.Profile baseProfile = Assessor.profile(base);
        Assessor.Profile otherProfile = Assessor.profile(other);
        compareCpuTier(result, base, other, baseProfile.assessment().cpuTier(),
                otherProfile.assessment().cpuTier());
        compareGpuTier(result, base, other, baseProfile.assessment().gpuTier(),
                otherProfile.assessment().gpuTier());
        compareScreen(result, base, other);
        compareBattery(result, base, other);
        compareOs(result, baseProfile.os(), otherProfile.os());
        return List.copyOf(result);
    }

    private static void comparePrice(List<Difference> out, LaptopOffer base, LaptopOffer other) {
        Integer a = base.priceWon();
        Integer b = other.priceWon();
        if (a == null || b == null) {
            out.add(missing("price", a, b, "가격"));
            return;
        }
        if (a.equals(b)) {
            return;
        }
        long delta = (long) b - a;
        Difference.Direction direction = delta < 0 ? Difference.Direction.BETTER : Difference.Direction.WORSE;
        String text = delta > 0
                ? "가격이 " + Numbers.won(delta) + " 비싸요."
                : "가격이 " + Numbers.won(-delta) + " 저렴해요.";
        out.add(new Difference("price", a.toString(), b.toString(), direction, text));
    }

    private static void compareWeight(List<Difference> out, LaptopOffer base, LaptopOffer other) {
        Double a = base.weightKg();
        Double b = other.weightKg();
        if (a == null || b == null) {
            out.add(missing("weight", a, b, "무게"));
            return;
        }
        long grams = Math.round((a - b) * 1000.0);
        if (grams == 0) {
            return;
        }
        long abs = Math.abs(grams);
        Difference.Direction direction = grams > 0 ? Difference.Direction.BETTER : Difference.Direction.WORSE;
        String text = grams > 0
                ? "본체가 " + abs + "g 가벼워요."
                : "본체가 " + abs + "g 무거워요.";
        out.add(new Difference("weight", Numbers.compact(a), Numbers.compact(b), direction, text));
    }

    private static void compareRam(List<Difference> out, LaptopOffer base, LaptopOffer other) {
        Integer a = base.ramGb();
        Integer b = other.ramGb();
        if (a == null || b == null) {
            out.add(missing("ram", a, b, "RAM"));
            return;
        }
        if (a.equals(b)) {
            return;
        }
        Difference.Direction direction = b > a ? Difference.Direction.BETTER : Difference.Direction.WORSE;
        String text = b > a
                ? "RAM이 " + a + "GB에서 " + b + "GB로 늘어요."
                : "RAM이 " + a + "GB에서 " + b + "GB로 줄어요.";
        out.add(new Difference("ram", a.toString(), b.toString(), direction, text));
    }

    private static void compareStorage(List<Difference> out, LaptopOffer base, LaptopOffer other) {
        Integer a = base.storageGb();
        Integer b = other.storageGb();
        if (a == null || b == null) {
            out.add(missing("storage", a, b, "저장 공간"));
            return;
        }
        if (a.equals(b)) {
            return;
        }
        Difference.Direction direction = b > a ? Difference.Direction.BETTER : Difference.Direction.WORSE;
        String text = b > a
                ? "저장 공간이 " + a + "GB에서 " + b + "GB로 늘어요."
                : "저장 공간이 " + a + "GB에서 " + b + "GB로 줄어요.";
        out.add(new Difference("storage", a.toString(), b.toString(), direction, text));
    }

    private static void compareCpuTier(
            List<Difference> out,
            LaptopOffer base,
            LaptopOffer other,
            Integer a,
            Integer b
    ) {
        if (a == null || b == null) {
            out.add(missing("cpuTier", a, b, "CPU 등급"));
            return;
        }
        if (a.equals(b)) {
            return;
        }
        Difference.Direction direction = b > a ? Difference.Direction.BETTER : Difference.Direction.WORSE;
        int steps = Math.abs(b - a);
        String change;
        if (steps == 1) {
            change = b > a ? "한 단계 빨라요" : "한 단계 느려요";
        } else {
            change = b > a ? "크게 빨라요" : "크게 느려요";
        }
        String text = "처리 속도가 " + change + partNames(base.cpu(), other.cpu()) + ".";
        out.add(new Difference("cpuTier", a.toString(), b.toString(), direction, text));
    }

    private static void compareGpuTier(
            List<Difference> out,
            LaptopOffer base,
            LaptopOffer other,
            Integer a,
            Integer b
    ) {
        if (a == null || b == null) {
            out.add(missing("gpuTier", a, b, "GPU 등급"));
            return;
        }
        if (a.equals(b)) {
            return;
        }
        Difference.Direction direction = b > a ? Difference.Direction.BETTER : Difference.Direction.WORSE;
        int steps = Math.abs(b - a);
        String change;
        if (steps == 1) {
            change = b > a ? "한 단계 높아요" : "한 단계 낮아요";
        } else {
            change = b > a ? "크게 높아요" : "크게 낮아요";
        }
        String text = "그래픽 성능이 " + change + partNames(base.gpu(), other.gpu()) + ".";
        out.add(new Difference("gpuTier", a.toString(), b.toString(), direction, text));
    }

    private static String partNames(String base, String other) {
        if (base == null || base.isBlank() || other == null || other.isBlank()) {
            return "";
        }
        return "(" + base.trim() + " → " + other.trim() + ")";
    }

    private static void compareScreen(List<Difference> out, LaptopOffer base, LaptopOffer other) {
        Integer a = base.screenInch();
        Integer b = other.screenInch();
        if (a == null || b == null) {
            out.add(missing("screenSize", a, b, "화면 크기"));
            return;
        }
        if (a.equals(b)) {
            return;
        }
        String text = b > a
                ? "화면이 " + a + "형에서 " + b + "형으로 커져요."
                : "화면이 " + a + "형에서 " + b + "형으로 작아져요.";
        out.add(new Difference("screenSize", a.toString(), b.toString(), Difference.Direction.NEUTRAL, text));
    }

    private static void compareBattery(List<Difference> out, LaptopOffer base, LaptopOffer other) {
        Double a = base.batteryWh();
        Double b = other.batteryWh();
        if (a == null || b == null) {
            out.add(missing("battery", a, b, "배터리 용량"));
            return;
        }
        if (Math.abs(a - b) <= EPS) {
            return;
        }
        Difference.Direction direction = b > a ? Difference.Direction.BETTER : Difference.Direction.WORSE;
        String text = (b > a ? "배터리 용량이 " : "배터리 용량이 ")
                + Numbers.compact(a) + "Wh에서 " + Numbers.compact(b) + "Wh로 "
                + (b > a ? "늘어요." : "줄어요.");
        out.add(new Difference("battery", Numbers.compact(a), Numbers.compact(b), direction, text));
    }

    private static void compareOs(List<Difference> out, OsKind a, OsKind b) {
        if (a == OsKind.UNKNOWN || b == OsKind.UNKNOWN) {
            out.add(new Difference("os", osValue(a), osValue(b), Difference.Direction.NEUTRAL,
                    "운영체제 포함 여부가 확인되지 않아 비교할 수 없어요."));
            return;
        }
        boolean ai = a.included();
        boolean bi = b.included();
        if (ai == bi) {
            return;
        }
        Difference.Direction direction = bi ? Difference.Direction.BETTER : Difference.Direction.WORSE;
        String text = bi ? "운영체제가 포함돼요." : "운영체제가 포함되지 않아요.";
        out.add(new Difference("os", ai ? "포함" : "미포함", bi ? "포함" : "미포함", direction, text));
    }

    private static String osValue(OsKind kind) {
        if (kind == OsKind.UNKNOWN) {
            return null;
        }
        return kind.included() ? "포함" : "미포함";
    }

    private static Difference missing(String field, Object base, Object other, String label) {
        return new Difference(field,
                base == null ? null : numberText(base),
                other == null ? null : numberText(other),
                Difference.Direction.NEUTRAL,
                label + " 정보가 확인되지 않아 비교할 수 없어요.");
    }

    private static String numberText(Object value) {
        if (value instanceof Double d) {
            return Numbers.compact(d);
        }
        return Objects.toString(value);
    }
}
