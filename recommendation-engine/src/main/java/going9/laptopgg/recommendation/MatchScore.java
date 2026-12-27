package going9.laptopgg.recommendation;

import java.util.Locale;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * How well one offer matches one buyer. Features are 0..1 values, weights come from the buyer's
 * needs, and the score is their weighted average plus the preference penalty.
 */
record MatchScore(
        double score,
        double[] features,
        double[] weights,
        double gpu,
        double color
) {
    static final int PERF = 0;
    static final int DISPLAY = 1;
    static final int BATTERY = 2;
    static final int WEIGHT = 3;
    static final int SCREEN = 4;
    static final int STORAGE = 5;
    static final int RAM = 6;
    static final int PRICE = 7;
    static final int OS = 8;
    static final int UPGRADE = 9;
    static final int REFRESH = 10;
    static final int COMPAT = 11;
    static final int PREFERENCE = 12;

    static final double GOOD_FEATURE = 0.75;

    private static final double DOCUMENT_PERF_WEIGHT = 15;
    private static final double CODING_PERF_WEIGHT = 27;
    private static final double PHOTO_DESIGN_PERF_WEIGHT = 38;
    private static final double VIDEO_EDIT_PERF_WEIGHT = 54;
    private static final double LIGHT_GAME_PERF_WEIGHT = 36;
    private static final double HEAVY_GAME_PERF_WEIGHT = 45;
    private static final double CAD_3D_PERF_WEIGHT = 52;
    private static final double DISPLAY_WEIGHT = 32;
    private static final double HEAVY_GAME_DISPLAY_MULTIPLIER = .65;
    private static final double BATTERY_BASE_WEIGHT = 4;
    private static final double BATTERY_CARRY_WEIGHT = 14;
    private static final double WEIGHT_BASE = 2;
    private static final double WEIGHT_CARRY = 13;
    private static final double SCREEN_WEIGHT = 13;
    private static final double STORAGE_WEIGHT = 9;
    private static final double RAM_WEIGHT = 6;
    private static final double PRICE_WEIGHT = 8;
    private static final double OS_WEIGHT = 5;
    private static final double UPGRADE_WEIGHT = 2;
    private static final double GAME_REFRESH_WEIGHT = 4;
    private static final double COMPATIBILITY_WEIGHT = 17;
    private static final double PORTABILITY_WEIGHT_MULTIPLIER = 1.5;
    private static final double PORTABILITY_BATTERY_MULTIPLIER = 1.2;
    private static final double PERFORMANCE_MULTIPLIER = 1.9;
    private static final double PREFERENCE_WEIGHT = 4;

    private static final Pattern RESOLUTION = Pattern.compile("(\\d{3,4})x(\\d{3,4})");
    private static final Pattern GAMUT = Pattern.compile("(SRGB|P3|NTSC)\\D{0,6}(\\d+(?:\\.\\d+)?)\\s*%");
    private static final Pattern CPU_LOW_POWER_V = Pattern.compile(".*2\\d\\dV.*");
    private static final Pattern CPU_SERIES_3 = Pattern.compile(".*\\b3\\d\\d\\b.*");
    private static final Pattern CPU_U_OR_P = Pattern.compile(".*(U|P)\\b.*");

    static MatchScore of(BuyerNeeds needs, LaptopOffer offer, Assessor.Profile profile, long totalCostWon) {
        double gpu = GpuPower.power(offer, profile);
        double color = color(offer);
        double[] weights = weights(needs);
        double[] features = features(needs, offer, profile, totalCostWon, gpu, color);
        double weighted = 0;
        double weightSum = 0;
        for (int i = 0; i < 12; i++) {
            weighted += weights[i] * features[i];
            weightSum += weights[i];
        }
        double score = 100 * weighted / weightSum + weights[PREFERENCE] * features[PREFERENCE];
        return new MatchScore(score, features, weights, gpu, color);
    }

    private static double[] weights(BuyerNeeds needs) {
        boolean game = needs.primaryPurpose() == Purpose.HEAVY_GAME;
        boolean lightGame = needs.primaryPurpose() == Purpose.LIGHT_GAME;
        double carry = needs.carry() == Carry.DAILY ? 1 : needs.carry() == Carry.SOMETIMES ? .5 : 0;
        double perf = switch (needs.primaryPurpose()) {
            case DOCUMENT -> DOCUMENT_PERF_WEIGHT;
            case CODING -> CODING_PERF_WEIGHT;
            case PHOTO_DESIGN -> PHOTO_DESIGN_PERF_WEIGHT;
            case VIDEO_EDIT -> VIDEO_EDIT_PERF_WEIGHT;
            case LIGHT_GAME -> LIGHT_GAME_PERF_WEIGHT;
            case HEAVY_GAME -> HEAVY_GAME_PERF_WEIGHT;
            case CAD_3D -> CAD_3D_PERF_WEIGHT;
        };
        double weight = WEIGHT_BASE + WEIGHT_CARRY * carry;
        double battery = BATTERY_BASE_WEIGHT + BATTERY_CARRY_WEIGHT * carry;
        double price = PRICE_WEIGHT;
        if (needs.priority() == Priority.PORTABILITY) {
            weight *= PORTABILITY_WEIGHT_MULTIPLIER;
            battery *= PORTABILITY_BATTERY_MULTIPLIER;
        }
        if (needs.priority() == Priority.PERFORMANCE) {
            perf *= PERFORMANCE_MULTIPLIER;
        }
        return new double[]{
                perf,
                DISPLAY_WEIGHT * (game ? HEAVY_GAME_DISPLAY_MULTIPLIER : 1),
                battery,
                weight,
                SCREEN_WEIGHT,
                STORAGE_WEIGHT,
                RAM_WEIGHT,
                price,
                OS_WEIGHT,
                UPGRADE_WEIGHT,
                game || lightGame ? GAME_REFRESH_WEIGHT : 1,
                COMPATIBILITY_WEIGHT,
                PREFERENCE_WEIGHT
        };
    }

    private static double[] features(
            BuyerNeeds needs,
            LaptopOffer offer,
            Assessor.Profile profile,
            long totalCostWon,
            double gpu,
            double color
    ) {
        double primaryPerf = perf(needs.primaryPurpose(), offer, profile, gpu, color);
        double secondaryPerf = 0;
        for (Purpose purpose : needs.secondaryPurposes()) {
            secondaryPerf += perf(purpose, offer, profile, gpu, color);
        }
        int secondaryCount = needs.secondaryPurposes().size();
        double perfFeature = secondaryCount == 0
                ? primaryPerf : .65 * primaryPerf + .35 * secondaryPerf / secondaryCount;

        double weightKg = offer.weightKg() == null ? 2 : offer.weightKg();
        double weightFeature = switch (needs.carry()) {
            case DAILY -> lerp(weightKg,
                    .95, 1, 1.2, .92, 1.4, .78, 1.6, .58, 1.8, .38, 2.0, .22, 2.3, .08, 2.7, 0);
            case SOMETIMES -> lerp(weightKg,
                    1.1, 1, 1.5, .9, 1.9, .7, 2.3, .45, 2.7, .22, 3.3, 0);
            case HOME -> lerp(weightKg, 1.5, 1, 2.5, .9, 3.6, .6);
        };
        double screenInch = offer.screenInch() == null ? 15 : offer.screenInch();
        double screenFeature = switch (needs.carry()) {
            case DAILY -> lerp(screenInch,
                    12, .7, 13, .95, 14, 1, 15, .8, 16, .72, 17, .35, 18, .15);
            case SOMETIMES -> lerp(screenInch,
                    12, .4, 13, .7, 14, .92, 15, .95, 16, 1, 17, .75, 18, .55);
            case HOME -> lerp(screenInch,
                    12, .1, 13, .35, 14, .6, 15, .88, 16, 1, 17, 1, 18, .95);
        };
        double storageFeature = lerp(offer.storageGb() == null ? 256 : offer.storageGb(),
                256, .25, 512, .72, 1000, 1);
        double ramFeature = lerp(offer.ramGb() == null ? 8 : offer.ramGb(),
                8, .05, 12, .5, 16, .65, 24, .9, 32, 1);
        double priceFeature = lerp(1 - (double) totalCostWon / needs.budgetWon(),
                0, 0, .1, .35, .25, .75, .4, 1, .5, .95, .65, .65, .8, .4);
        double osFeature = profile.os() == OsKind.NONE && !needs.hasWindowsLicense() ? 0 : 1;
        double upgradeFeature = Boolean.TRUE.equals(offer.ramUpgradeable()) ? 1
                : offer.ramUpgradeable() == null ? .4 : 0;
        double refreshRate = offer.refreshRateHz() == null ? 60 : offer.refreshRateHz();
        double refreshFeature = lerp(refreshRate, 60, 0, 120, .7, 144, .85, 165, .93, 240, 1);
        double compatFeature = profile.snapdragon() ? 0 : 1;
        int mismatches = 0;
        for (Preferences.Item item : Preferences.items(needs, offer, profile, false)) {
            if (item.type() == Preferences.Type.PREFERRED && !item.satisfied()) {
                mismatches++;
            }
        }
        return new double[]{
                perfFeature,
                display(offer, color),
                lerp(hours(offer, profile), 3, .05, 5, .35, 7, .62, 9, .82, 12, 1),
                weightFeature,
                screenFeature,
                storageFeature,
                ramFeature,
                priceFeature,
                osFeature,
                upgradeFeature,
                refreshFeature,
                compatFeature,
                -mismatches
        };
    }

    private static double cpu(Assessor.Profile profile) {
        Integer tier = profile.assessment().cpuTier();
        return tier == null ? 2 : tier;
    }

    private static double hours(LaptopOffer offer, Assessor.Profile profile) {
        if (offer.batteryWh() == null) {
            return 5;
        }
        String cpu = Chips.normalizeCpu(offer.cpu());
        double watts = profile.mac() ? 4.6
                : profile.snapdragon() ? 5.2
                : CPU_LOW_POWER_V.matcher(cpu).matches() ? 5.2
                : cpu.contains("HX") ? 13
                : CPU_SERIES_3.matcher(cpu).matches() || CPU_U_OR_P.matcher(cpu).matches() ? 6.6
                : 8.0;
        if (profile.externalGpu()) {
            watts += 3;
        }
        Integer pixels = pixels(offer);
        if (pixels != null && pixels > 4_000_000) {
            watts += 1.0;
        }
        return offer.batteryWh() / watts;
    }

    private static Integer pixels(LaptopOffer offer) {
        if (offer.resolution() == null) {
            return null;
        }
        Matcher matcher = RESOLUTION.matcher(offer.resolution());
        return matcher.find()
                ? Integer.parseInt(matcher.group(1)) * Integer.parseInt(matcher.group(2))
                : null;
    }

    private static double color(LaptopOffer offer) {
        String gamut = offer.colorGamut() == null ? "" : offer.colorGamut().toUpperCase(Locale.ROOT);
        double best = -1;
        Matcher matcher = GAMUT.matcher(gamut);
        while (matcher.find()) {
            double value = Double.parseDouble(matcher.group(2));
            double score = switch (matcher.group(1)) {
                case "P3" -> lerp(value, 45, .15, 70, .65, 90, .92, 98, 1);
                case "SRGB" -> lerp(value, 55, .1, 65, .2, 95, .78, 100, .82);
                default -> lerp(value, 45, .1, 72, .75, 100, .95);
            };
            best = Math.max(best, score);
        }
        if (best < 0 && gamut.contains("P3")) {
            best = .95;
        }
        if (best < 0 && gamut.contains("SRGB")) {
            best = .75;
        }
        return best < 0 ? .4 : best;
    }

    private static double display(LaptopOffer offer, double color) {
        Integer pixels = pixels(offer);
        double inch = offer.screenInch() == null ? 15 : offer.screenInch() + .3;
        double resolution = .45;
        if (pixels != null) {
            double diag = Math.sqrt(pixels * 1.6) * Math.sqrt(1 + 1 / 2.56);
            double ppi = diag / inch;
            resolution = lerp(ppi, 125, .35, 141, .5, 162, .68, 189, .88, 215, .97, 242, 1);
        }
        double brightness = offer.brightnessNit() == null ? .42
                : lerp(offer.brightnessNit(), 220, .05, 250, .2, 300, .5, 350, .66, 400, .82, 500, .97, 600, 1);
        return .32 * resolution + .34 * brightness + .34 * color;
    }

    private static double perf(
            Purpose purpose,
            LaptopOffer offer,
            Assessor.Profile profile,
            double gpu,
            double color
    ) {
        double cpu = cpu(profile);
        double g = gpu;
        if (purpose == Purpose.VIDEO_EDIT && profile.mac()) {
            g = Math.max(80, g * 1.25);
        } else if ((purpose == Purpose.VIDEO_EDIT || purpose == Purpose.CAD_3D)
                && Chips.normalize(offer.gpu()).contains("RADEON")) {
            g *= .65;
        }
        double ram = offer.ramGb() == null ? 8 : offer.ramGb();
        return switch (purpose) {
            case DOCUMENT -> .7 * lerp(cpu, 1, .3, 2, .68, 3, .92, 4, 1)
                    + .3 * lerp(ram, 8, .3, 12, .8, 16, .9, 32, 1);
            case CODING -> .6 * lerp(cpu, 1, .1, 2, .4, 3, .72, 4, .93, 5, 1)
                    + .4 * lerp(ram, 8, .1, 16, .62, 24, .8, 32, .96, 64, 1);
            case PHOTO_DESIGN -> .3 * lerp(cpu, 2, .35, 3, .7, 4, .93, 5, 1)
                    + .25 * lerp(ram, 8, .1, 16, .65, 32, .97, 64, 1)
                    + .3 * color
                    + .15 * lerp(g, 8, .3, 22, .6, 45, .85, 80, 1);
            case VIDEO_EDIT -> .5 * lerp(g, 10, .05, 22, .28, 42, .5, 70, .7, 100, .88, 145, .97, 200, 1)
                    + .25 * lerp(cpu, 2, .2, 3, .55, 4, .85, 5, 1)
                    + .25 * lerp(ram, 8, .05, 16, .5, 24, .72, 32, .92, 64, 1);
            case LIGHT_GAME -> .66 * lerp(g, 6, .1, 10, .3, 15, .55, 22, .72, 42, .88, 70, .97, 100, 1)
                    + .16 * lerp(cpu, 1, .2, 2, .6, 3, .9, 4, 1)
                    + .18 * lerp(ram, 8, .15, 12, .6, 16, .95, 32, 1);
            case HEAVY_GAME -> .8 * lerp(g, 40, .1, 60, .3, 78, .5, 90, .65, 100, .73, 115, .81, 145, .91, 170, .96, 200, 1)
                    + .1 * lerp(cpu, 2, .3, 3, .7, 4, .93, 5, 1)
                    + .1 * lerp(ram, 8, .1, 16, .7, 32, 1);
            case CAD_3D -> .5 * lerp(g, 20, .1, 45, .4, 70, .66, 92, .82, 115, .91, 150, 1)
                    + .25 * lerp(cpu, 2, .2, 3, .6, 4, .88, 5, 1)
                    + .25 * lerp(ram, 16, .5, 32, .93, 64, 1);
        };
    }

    static double lerp(double x, double... points) {
        if (x <= points[0]) {
            return points[1];
        }
        for (int i = 2; i < points.length; i += 2) {
            if (x <= points[i]) {
                return points[i - 1]
                        + (points[i + 1] - points[i - 1]) * (x - points[i - 2])
                        / (points[i] - points[i - 2]);
            }
        }
        return points[points.length - 1];
    }
}
