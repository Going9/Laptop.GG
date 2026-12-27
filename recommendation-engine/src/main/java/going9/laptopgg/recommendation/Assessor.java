package going9.laptopgg.recommendation;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.regex.Pattern;

final class Assessor {
    private static final Pattern ARC_B390 = Pattern.compile("(?<![A-Z0-9])ARC\\s*B390(?![0-9])");
    private static final Pattern ARC_B370 = Pattern.compile("(?<![A-Z0-9])ARC\\s*B370(?![0-9])");
    private static final double EPS = 1e-9;
    // ponytail: 키는 DB 상품의 칩 이름 조합뿐이라 수백 개에 그친다. 사용자 입력을 평가하게 되면 크기 제한이 필요하다.
    private static final ConcurrentHashMap<ChipNames, ChipFacts> CHIP_FACTS = new ConcurrentHashMap<>();

    private Assessor() {
    }

    static Profile profile(LaptopOffer offer) {
        ChipFacts facts = CHIP_FACTS.computeIfAbsent(
                new ChipNames(offer.cpuManufacturer(), offer.cpu(), offer.gpu()),
                names -> new ChipFacts(
                        Chips.cpuTier(names.maker(), names.cpu()),
                        Chips.gpuTier(names.maker(), names.cpu(), names.gpu()),
                        Chips.isApple(names.maker(), names.cpu()),
                        Chips.isSnapdragon(names.maker(), names.cpu(), names.gpu()),
                        Chips.isExternalGpu(names.gpu()),
                        Chips.normalizeCpu(names.cpu()),
                        Chips.normalize(names.gpu())));
        Integer cpuTier = facts.cpuTier();
        Integer gpuTier = facts.gpuTier();
        OsKind os = OsKind.parse(offer.os());
        Gamut gamut = Gamut.parse(offer.colorGamut());
        boolean mac = facts.apple() || os == OsKind.MACOS;
        boolean snapdragon = facts.snapdragon();
        boolean externalGpu = facts.externalGpu();

        Map<Purpose, Fit> fits = new EnumMap<>(Purpose.class);
        for (Purpose purpose : Purpose.values()) {
            Fit fit = fitFor(purpose, offer, cpuTier, gpuTier, gamut, mac, snapdragon);
            fits.put(purpose, fit);
        }
        if (externalGpu && offer.tgpWatt() != null && offer.tgpWatt() > 0 && offer.tgpWatt() < 60) {
            Fit heavy = fits.get(Purpose.HEAVY_GAME);
            if (heavy == Fit.SUFFICIENT) {
                fits.put(Purpose.HEAVY_GAME, Fit.POSSIBLE);
            } else if (heavy == Fit.POSSIBLE) {
                fits.put(Purpose.HEAVY_GAME, Fit.INSUFFICIENT);
            }
        }
        List<String> issues = specIssues(offer, facts.cpu(), facts.gpu());
        Assessment assessment = new Assessment(fits, cpuTier, gpuTier, issues);
        return new Profile(assessment, os, mac, snapdragon, externalGpu, gamut);
    }

    static boolean isGameOrCad(Purpose purpose) {
        return purpose == Purpose.LIGHT_GAME || purpose == Purpose.HEAVY_GAME || purpose == Purpose.CAD_3D;
    }

    static boolean compatibilityLimited(Purpose purpose, boolean mac, boolean snapdragon) {
        return purpose != null && isGameOrCad(purpose) && (mac || snapdragon);
    }

    private static Fit fitFor(
            Purpose purpose,
            LaptopOffer offer,
            Integer cpuTier,
            Integer gpuTier,
            Gamut gamut,
            boolean mac,
            boolean snapdragon
    ) {
        if (isGameOrCad(purpose) && (mac || snapdragon)) {
            return Fit.INSUFFICIENT;
        }
        Integer ram = offer.ramGb();
        Integer storage = offer.storageGb();
        State cpu2 = atLeast(cpuTier, 2);
        State cpu1 = atLeast(cpuTier, 1);
        State cpu3 = atLeast(cpuTier, 3);
        State cpu4 = atLeast(cpuTier, 4);
        State ram8 = atLeast(ram, 8);
        State ram16 = atLeast(ram, 16);
        State ram24 = atLeast(ram, 24);
        State ram32 = atLeast(ram, 32);
        State storage512 = atLeast(storage, 512);
        State storage1000 = atLeast(storage, 1000);
        State gpu0 = atLeast(gpuTier, 0);
        State gpu1 = atLeast(gpuTier, 1);
        State gpu2 = atLeast(gpuTier, 2);
        State gpu3 = atLeast(gpuTier, 3);
        State gpu4 = atLeast(gpuTier, 4);
        State color = colorState(gamut);

        return switch (purpose) {
            case DOCUMENT -> evaluate(
                    new State[]{cpu2, ram16},
                    new State[]{cpu1, ram8});
            case CODING -> evaluate(
                    new State[]{cpu3, ram16, storage512},
                    new State[]{cpu2, ram16});
            case PHOTO_DESIGN -> evaluate(
                    new State[]{cpu3, ram16, storage512, color},
                    new State[]{cpu3, ram16});
            case VIDEO_EDIT -> mac
                    ? evaluate(new State[]{cpu4, ram24}, new State[]{cpu3, ram16, gpu1})
                    : evaluate(new State[]{cpu4, ram32, gpu3, storage1000}, new State[]{cpu3, ram16, gpu2});
            case LIGHT_GAME -> evaluate(
                    new State[]{gpu1, cpu3, ram16},
                    new State[]{gpu0, cpu2, ram8});
            case HEAVY_GAME -> evaluate(
                    new State[]{gpu4, ram16, cpu1},
                    new State[]{gpu3, ram16, cpu1});
            case CAD_3D -> evaluate(
                    new State[]{gpu4, cpu4, ram32},
                    new State[]{gpu3, cpu3, ram16});
        };
    }

    private static State colorState(Gamut gamut) {
        if (gamut.meetsPhotoSufficiency()) {
            return State.TRUE;
        }
        return gamut.hasCoverage() ? State.FALSE : State.UNKNOWN;
    }

    private static State atLeast(Integer value, int threshold) {
        if (value == null) {
            return State.UNKNOWN;
        }
        return value >= threshold ? State.TRUE : State.FALSE;
    }

    private static Fit evaluate(State[] sufficient, State[] possible) {
        if (allTrue(sufficient)) {
            return Fit.SUFFICIENT;
        }
        if (anyFalse(possible)) {
            return Fit.INSUFFICIENT;
        }
        if (allTrue(possible)) {
            return Fit.POSSIBLE;
        }
        return Fit.UNKNOWN;
    }

    private static boolean allTrue(State[] states) {
        for (State state : states) {
            if (state != State.TRUE) {
                return false;
            }
        }
        return true;
    }

    private static boolean anyFalse(State[] states) {
        for (State state : states) {
            if (state == State.FALSE) {
                return true;
            }
        }
        return false;
    }

    static List<String> specIssues(LaptopOffer offer, String cpu, String gpu) {
        List<String> issues = new ArrayList<>();
        Integer screen = offer.screenInch();
        Double weight = offer.weightKg();
        if (screen != null && weight != null) {
            double low;
            double high;
            if (screen <= 13) {
                low = 0.7;
                high = 1.9;
            } else if (screen == 14) {
                low = 0.75;
                high = 2.3;
            } else if (screen <= 16) {
                low = 0.95;
                high = 3.6;
            } else {
                low = 1.2;
                high = 4.5;
            }
            if (weight < low - EPS || weight > high + EPS) {
                issues.add(screen + "형 무게 " + number(weight) + "kg이 정상 범위("
                        + number(low) + "~" + number(high) + "kg)를 벗어났어요.");
            }
        }
        Double batteryExact = offer.batteryWh();
        if (batteryExact != null && (batteryExact < 20.0 - EPS || batteryExact > 100.0 + EPS)) {
            issues.add("배터리 용량 " + number(batteryExact) + "Wh가 정상 범위(20~100Wh)를 벗어났어요.");
        }
        Integer brightness = offer.brightnessNit();
        if (brightness != null && (brightness < 150 || brightness > 2000)) {
            issues.add("밝기 " + brightness + "니트가 정상 범위(150~2000니트)를 벗어났어요.");
        }
        if (!cpu.isEmpty()) {
            boolean invalidCombo = false;
            if (ARC_B390.matcher(gpu).find()) {
                invalidCombo = !(cpu.contains("358H") || cpu.contains("368H") || cpu.contains("378H") || cpu.contains("388H"));
            } else if (ARC_B370.matcher(gpu).find()) {
                invalidCombo = !cpu.contains("338H");
            }
            if (invalidCombo) {
                issues.add("CPU " + offer.cpu() + ", 내장 GPU " + offer.gpu()
                        + " 조합은 존재하지 않아요.");
            }
        }
        return issues;
    }

    private static String number(double value) {
        return BigDecimal.valueOf(value).stripTrailingZeros().toPlainString();
    }

    private enum State {
        TRUE,
        FALSE,
        UNKNOWN
    }

    record Profile(
            Assessment assessment,
            OsKind os,
            boolean mac,
            boolean snapdragon,
            boolean externalGpu,
            Gamut gamut
    ) {
    }

    private record ChipNames(String maker, String cpu, String gpu) {
    }

    private record ChipFacts(
            Integer cpuTier,
            Integer gpuTier,
            boolean apple,
            boolean snapdragon,
            boolean externalGpu,
            String cpu,
            String gpu
    ) {
    }
}
