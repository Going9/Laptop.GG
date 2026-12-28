package going9.laptopgg.recommendation;

import java.io.BufferedReader;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.time.Instant;
import java.util.ArrayList;
import java.util.EnumSet;
import java.util.List;
import java.util.Set;

final class TestSupport {
    static final Instant NOW = Instant.parse("2026-12-25T12:00:00Z");
    private static final List<LaptopOffer> CATALOG = loadCatalog();

    private TestSupport() {
    }

    static OfferBuilder offer(long id) {
        return new OfferBuilder(id);
    }
    static Conditions conditions(Double maxWeight, Integer minRam, Boolean ramUpgrade,
                                  Integer minStorage, Integer minScreen, Integer maxScreen) {
        Conditions.Builder builder = Conditions.builder();
        if (maxWeight != null) builder.put(Condition.WEIGHT, maxWeight);
        if (minRam != null) builder.put(Condition.RAM, minRam);
        if (ramUpgrade != null) builder.put(Condition.RAM_UPGRADE, ramUpgrade);
        if (minStorage != null) builder.put(Condition.STORAGE, minStorage);
        if (minScreen != null) builder.put(Condition.SCREEN_MIN, minScreen);
        if (maxScreen != null) builder.put(Condition.SCREEN_MAX, maxScreen);
        return builder.build();
    }


    static BuyerNeeds needs(int budget, Purpose purpose) {
        return new BuyerNeeds(
                budget,
                purpose,
                Set.of(),
                Carry.SOMETIMES,
                EnumSet.of(OsChoice.WINDOWS_PREINSTALLED, OsChoice.WINDOWS_SELF_INSTALL, OsChoice.MACOS),
                false,
                Priority.BALANCED,
                false,
                Conditions.none(),
                Conditions.none());
    }

    static BuyerNeeds needs(int budget, Purpose purpose, Carry carry) {
        BuyerNeeds base = needs(budget, purpose);
        return new BuyerNeeds(base.budgetWon(), base.primaryPurpose(), base.secondaryPurposes(),
                carry, base.allowedOs(), base.hasWindowsLicense(), base.priority(),
                base.carryCharger(), base.required(), base.preferred());
    }

    static List<LaptopOffer> catalog() {
        return CATALOG;
    }

    static LaptopOffer catalogOffer(long id) {
        return CATALOG.stream().filter(o -> o.id() == id).findFirst().orElseThrow();
    }

    private static List<LaptopOffer> loadCatalog() {
        try (BufferedReader reader = new BufferedReader(new InputStreamReader(
                TestSupport.class.getResourceAsStream("/catalog.tsv"), StandardCharsets.UTF_8))) {
            String header = reader.readLine();
            if (header == null || !header.startsWith("id\tname\t")) {
                throw new IllegalStateException("Unexpected catalog header");
            }
            List<LaptopOffer> offers = new ArrayList<>();
            String line;
            while ((line = reader.readLine()) != null) {
                if (line.isBlank()) {
                    continue;
                }
                String[] c = line.split("\t", -1);
                offers.add(new LaptopOffer(
                        Long.parseLong(c[0]),
                        c[1],
                        emptyToNull(c[2]),
                        c[3].isEmpty() ? null : Integer.valueOf(c[3]),
                        Instant.parse(c[4]),
                        emptyToNull(c[5]),
                        emptyToNull(c[6]),
                        Boolean.parseBoolean(c[7]),
                        OfferStatus.valueOf(c[8]),
                        emptyToNull(c[9]),
                        emptyToNull(c[10]),
                        emptyToNull(c[11]),
                        c[12].isEmpty() ? null : Integer.valueOf(c[12]),
                        emptyToNull(c[13]),
                        c[14].isEmpty() ? null : Integer.valueOf(c[14]),
                        c[15].isEmpty() ? null : Integer.valueOf(c[15]),
                        c[16].isEmpty() ? null : Integer.valueOf(c[16]),
                        c[17].isEmpty() ? null : Boolean.valueOf(c[17]),
                        c[18].isEmpty() ? null : Integer.valueOf(c[18]),
                        c[19].isEmpty() ? null : Integer.valueOf(c[19]),
                        c[20].isEmpty() ? null : Double.valueOf(c[20]),
                        c[21].isEmpty() ? null : Double.valueOf(c[21]),
                        emptyToNull(c[22]),
                        null,
                        null,
                        Manufacturer.fromProductName(c[1]).orElse(null)));
            }
            return List.copyOf(offers);
        } catch (Exception e) {
            throw new IllegalStateException("Failed to load catalog.tsv", e);
        }
    }

    private static String emptyToNull(String value) {
        return value == null || value.isEmpty() ? null : value;
    }

    static final class OfferBuilder {
        private final long id;
        private String name;
        private String modelFamily;
        private Integer priceWon = 1_000_000;
        private Instant priceCheckedAt = NOW.minus(Duration.ofHours(1));
        private String affiliateUrl;
        private String sourceProductUrl;
        private boolean active = true;
        private OfferStatus offerStatus = OfferStatus.AVAILABLE;
        private String cpuManufacturer = "인텔";
        private String cpu = "Intel Core Ultra 7 255H";
        private String gpu = "Intel Graphics";
        private Integer tgpWatt = 0;
        private String os = "윈도우11홈";
        private Integer screenInch = 14;
        private Integer brightnessNit = 400;
        private Integer ramGb = 16;
        private Boolean ramUpgradeable = true;
        private Integer storageGb = 512;
        private Integer storageSlots = 2;
        private Double weightKg = 1.4;
        private Double batteryWh = 60.0;
        private String colorGamut = "sRGB 100%";
        private String resolution;
        private Integer refreshRateHz;
        private Manufacturer manufacturer;
        private Boolean usbCPd = true;

        private OfferBuilder(long id) {
            this.id = id;
            this.name = "테스트 노트북 " + id;
            this.modelFamily = "family-" + id;
            this.affiliateUrl = "https://link.coupang.com/a/test-" + id;
            this.sourceProductUrl = "https://www.coupang.com/vp/products/" + id
                    + "?itemId=1&vendorItemId=2";
        }

        OfferBuilder name(String value) { this.name = value; return this; }
        OfferBuilder modelFamily(String value) { this.modelFamily = value; return this; }
        OfferBuilder price(Integer value) { this.priceWon = value; return this; }
        OfferBuilder priceCheckedAt(Instant value) { this.priceCheckedAt = value; return this; }
        OfferBuilder affiliateUrl(String value) { this.affiliateUrl = value; return this; }
        OfferBuilder sourceProductUrl(String value) { this.sourceProductUrl = value; return this; }
        OfferBuilder active(boolean value) { this.active = value; return this; }
        OfferBuilder status(OfferStatus value) { this.offerStatus = value; return this; }
        OfferBuilder cpuManufacturer(String value) { this.cpuManufacturer = value; return this; }
        OfferBuilder cpu(String value) { this.cpu = value; return this; }
        OfferBuilder gpu(String value) { this.gpu = value; return this; }
        OfferBuilder tgp(Integer value) { this.tgpWatt = value; return this; }
        OfferBuilder os(String value) { this.os = value; return this; }
        OfferBuilder screen(Integer value) { this.screenInch = value; return this; }
        OfferBuilder brightness(Integer value) { this.brightnessNit = value; return this; }
        OfferBuilder ram(Integer value) { this.ramGb = value; return this; }
        OfferBuilder ramUpgradeable(Boolean value) { this.ramUpgradeable = value; return this; }
        OfferBuilder storage(Integer value) { this.storageGb = value; return this; }
        OfferBuilder storageSlots(Integer value) { this.storageSlots = value; return this; }
        OfferBuilder weight(Double value) { this.weightKg = value; return this; }
        OfferBuilder battery(Double value) { this.batteryWh = value; return this; }
        OfferBuilder gamut(String value) { this.colorGamut = value; return this; }
        OfferBuilder resolution(String value) { this.resolution = value; return this; }
        OfferBuilder refreshRate(Integer value) { this.refreshRateHz = value; return this; }
        OfferBuilder manufacturer(Manufacturer value) { this.manufacturer = value; return this; }
        OfferBuilder usbC(Boolean value) { this.usbCPd = value; return this; }
        OfferBuilder usbCPd(Boolean value) { this.usbCPd = value; return this; }

        LaptopOffer build() {
            return new LaptopOffer(id, name, modelFamily, priceWon, priceCheckedAt,
                    affiliateUrl, sourceProductUrl, active, offerStatus, cpuManufacturer, cpu, gpu,
                    tgpWatt, os, screenInch, brightnessNit, ramGb, ramUpgradeable, storageGb,
                    storageSlots, weightKg, batteryWh, colorGamut, resolution, refreshRateHz,
                    manufacturer != null ? manufacturer : Manufacturer.fromProductName(name).orElse(null),
                    usbCPd);
        }
    }
}
