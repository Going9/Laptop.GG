package going9.laptopgg.recommendation;

import java.util.List;
import java.util.regex.Pattern;

/** Fixed graphics power table used only by the match score. RTX 5060 at 115W is 100. */
final class GpuPower {
    private static final List<Entry> TABLE = List.of(
            entry("5090", 200, 175),
            entry("4090", 180, 175),
            entry("5080", 170, 175),
            entry("PRO\\s*5000", 175, 135),
            entry("5000\\s*ADA", 150, 140),
            entry("4080", 155, 175),
            entry("PRO\\s*4000", 150, 135),
            entry("5070\\s*TI", 145, 140),
            entry("4000\\s*ADA", 120, 130),
            entry("PRO\\s*3000", 118, 115),
            entry("3500\\s*ADA", 108, 115),
            entry("5070", 115, 115),
            entry("3080\\s*TI", 105, 175),
            entry("A5500", 105, 150),
            entry("4070", 102, 115),
            entry("3080", 100, 150),
            entry("PRO\\s*2000", 92, 75),
            entry("5060", 100, 115),
            entry("3000\\s*ADA", 88, 100),
            entry("3070", 90, 125),
            entry("4060", 88, 115),
            entry("2000\\s*ADA", 76, 100),
            entry("PRO\\s*1000", 70, 75),
            entry("5050", 78, 115),
            entry("4050", 70, 115),
            entry("3060", 68, 115),
            entry("A3000", 60, 90),
            entry("1000\\s*ADA", 55, 90),
            entry("PRO\\s*500", 48, 60),
            entry("3050", 42, 80),
            entry("2050", 32, 60),
            entry("500\\s*ADA", 45, 60),
            entry("8060S", 74, 0),
            entry("8050S", 60, 0),
            entry("B390", 42, 0),
            entry("B370", 34, 0),
            entry("890M", 28, 0),
            entry("880M", 26, 0),
            entry("140V|140T", 26, 0),
            entry("130V|130T|[78]\\s*코어", 22, 0),
            entry("780M", 23, 0),
            entry("860M", 22, 0),
            entry("680M", 20, 0),
            entry("760M", 19, 0),
            entry("840M", 15, 0),
            entry("660M", 15, 0),
            entry("740M", 13, 0),
            entry("IRIS", 13, 0),
            entry("ADRENO", 14, 0),
            entry("820M", 9, 0),
            entry("610M", 4, 0),
            entry("INTEL\\s*GRAPHICS", 10, 0),
            entry("RADEON", 10, 0),
            entry("ARC", 16, 0),
            entry("UHD", 6, 0)
    );

    private GpuPower() {
    }

    static double power(LaptopOffer offer, Assessor.Profile profile) {
        String gpu = Chips.normalize(offer.gpu());
        String cpu = Chips.normalizeCpu(offer.cpu());
        if (profile.mac()) {
            if (cpu.contains("MAX")) {
                return 120;
            }
            if (cpu.contains("PRO") && !cpu.contains("A18")) {
                return 72;
            }
            return cpu.contains("A18") ? 18 : 32;
        }
        for (Entry entry : TABLE) {
            if (entry.pattern().matcher(gpu).find()) {
                double value = entry.power();
                if (entry.referenceWatt() > 0) {
                    double watt = offer.tgpWatt() == null || offer.tgpWatt() == 0
                            ? entry.referenceWatt() * 0.7 : offer.tgpWatt();
                    value *= Math.pow(Math.max(0.25, Math.min(1.15, watt / entry.referenceWatt())), 0.45);
                }
                return value;
            }
        }
        Integer tier = profile.assessment().gpuTier();
        return tier == null ? 8 : tier * 20 + 8;
    }

    private static Entry entry(String regex, int power, int referenceWatt) {
        return new Entry(Pattern.compile(regex), power, referenceWatt);
    }

    private record Entry(Pattern pattern, int power, int referenceWatt) {
    }
}
