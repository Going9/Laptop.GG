package going9.laptopgg.catalog;

import org.junit.jupiter.api.Test;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

class LaptopDisplayTextPolicyTest {
    @Test
    void manufacturerNameIsDerivedConsistentlyFromTrimmedDisplayName() {
        assertThat(LaptopDisplayTextPolicy.manufacturerName("  LG   그램 Pro  ")).isEqualTo("LG");
        assertThat(LaptopDisplayTextPolicy.manufacturerName("   ")).isEqualTo("브랜드 확인 불가");
    }

    @Test
    void resolutionLabelNormalizesCommonTextAndPixelFormats() {
        assertThat(LaptopDisplayTextPolicy.resolutionLabel("2560x1600")).isEqualTo("QHD");
        assertThat(LaptopDisplayTextPolicy.resolutionLabel("3840 X 2160")).isEqualTo("UHD");
        assertThat(LaptopDisplayTextPolicy.resolutionLabel("1920x1080")).isEqualTo("FHD");
        assertThat(LaptopDisplayTextPolicy.resolutionLabel(null)).isNull();
    }

    @Test
    void osDisplayTextIsNormalizedWithoutLeakingEmptyStrings() {
        assertThat(LaptopDisplayTextPolicy.humanizeOs("freedos")).isEqualTo("프리도스");
        assertThat(LaptopDisplayTextPolicy.humanizeOs("Windows 11 Home")).isEqualTo("윈도우 11 홈");
        assertThat(LaptopDisplayTextPolicy.humanizeOs("윈도우11홈")).isEqualTo("윈도우 11 홈");
        assertThat(LaptopDisplayTextPolicy.humanizeOs("윈도우 11 홈")).isEqualTo("윈도우 11 홈");
        assertThat(LaptopDisplayTextPolicy.humanizeOs("Windows11Home")).isEqualTo("윈도우 11 홈");
        assertThat(LaptopDisplayTextPolicy.humanizeOs("윈도우11프로")).isEqualTo("윈도우 11 프로");
        assertThat(LaptopDisplayTextPolicy.humanizeOs("  ")).isNull();
    }

    @Test
    void cpuLabelAddsManufacturerOnlyWhenCpuHasNoManufacturerMarker() {
        assertThat(LaptopDisplayTextPolicy.cpuLabel("AMD", "340")).isEqualTo("AMD 340");
        assertThat(LaptopDisplayTextPolicy.cpuLabel("인텔", "356H")).isEqualTo("인텔 356H");
        assertThat(LaptopDisplayTextPolicy.cpuLabel("AMD", " 340 ")).isEqualTo("AMD 340");
        assertThat(LaptopDisplayTextPolicy.cpuLabel(null, "340")).isEqualTo("340");
        assertThat(LaptopDisplayTextPolicy.cpuLabel("AMD", "  ")).isNull();

        for (String marked : new String[]{
                "Intel Core Ultra 7 356H", "인텔 356H", "Core i5-1334U", "AMD Ryzen 7 170",
                "Ryzen AI 7 445", "Apple M4", "애플 M5", "M1 Pro", "Snapdragon X", "퀄컴 X1-26-100",
                "i3-1315U", "i9-14900HX"}) {
            assertThat(LaptopDisplayTextPolicy.cpuLabel("다른제조사", marked)).as(marked).isEqualTo(marked);
        }
    }

    @Test
    void productNameHtmlWrapsParenthesesAndEscapesMarkup() {
        assertThat(LaptopDisplayTextPolicy.productNameHtml(
                "레노버 LOQ 15IRX10 83JE01BHKR (16GB/512GB)"))
                .isEqualTo("레노버 LOQ 15IRX10 83JE01BHKR <span class=\"name-group\">(16GB/512GB)</span>");
        assertThat(LaptopDisplayTextPolicy.productNameHtml("모델 (8GB) (512GB)"))
                .isEqualTo("모델 <span class=\"name-group\">(8GB)</span> <span class=\"name-group\">(512GB)</span>");
        assertThat(LaptopDisplayTextPolicy.productNameHtml("A & <B> \"C\" 'D' (1&2)"))
                .isEqualTo("A &amp; &lt;B&gt; &quot;C&quot; &#39;D&#39; <span class=\"name-group\">(1&amp;2)</span>");
        assertThat(LaptopDisplayTextPolicy.productNameHtml("여는 괄호만 ("))
                .isEqualTo("여는 괄호만 (");
        assertThat(LaptopDisplayTextPolicy.productNameHtml(null)).isEmpty();
    }

    @Test
    void onlyConfirmedFreedosNeedsSeparateWindowsCostNote() {
        for (String os : List.of("freedos", "Free DOS", "DOS", "프리도스", " freeDos ")) {
            assertThat(LaptopDisplayTextPolicy.needsSeparateWindowsCost(os)).as(os).isTrue();
        }
        for (String os : java.util.Arrays.asList("Windows 11 Home", "윈도우11홈", "macOS Tahoe",
                "Linux", "Ubuntu", "리눅스", "Windows 미포함", "미포함", "ChromeOS",
                null, "", "   ", "알 수 없음")) {
            assertThat(LaptopDisplayTextPolicy.needsSeparateWindowsCost(os)).as(String.valueOf(os)).isFalse();
        }
        PublicCatalogCard freedos = new PublicCatalogCard(
                1L, "프리도스", null, 1_000_000, "356H", 16, 512, null, "1920x1200", "인텔", "freedos");
        PublicCatalogCard windows = new PublicCatalogCard(
                2L, "윈도우", null, 1_000_000, "356H", 16, 512, null, "1920x1200", "인텔", "Windows 11 Home");
        PublicCatalogCard linux = new PublicCatalogCard(
                3L, "리눅스", null, 1_000_000, "356H", 16, 512, null, "1920x1200", "인텔", "Linux");
        assertThat(freedos.isWindowsCostSeparate()).isTrue();
        assertThat(windows.isWindowsCostSeparate()).isFalse();
        assertThat(linux.isWindowsCostSeparate()).isFalse();
    }

    @Test
    void catalogCardSpecsUseDisplayCpuLabelAndCompactCapacity() {
        PublicCatalogCard card = new PublicCatalogCard(
                1L, "테스트", null, 1_000_000, "356H", 16, 512, null, "1920x1200", "인텔");
        assertThat(card.getSpecs()).containsExactly("인텔 356H", "16GB/512GB");
        assertThat(card.getAccessibleSpecs()).containsExactly("인텔 356H", "RAM 16GB", "SSD 512GB");
        PublicCatalogCard ramOnly = new PublicCatalogCard(
                2L, "램만", null, 1_000_000, "356H", 16, null, null, "1920x1200", "인텔");
        assertThat(ramOnly.getSpecs()).containsExactly("인텔 356H", "16GB");
        PublicCatalogCard storageOnly = new PublicCatalogCard(
                3L, "저장만", null, 1_000_000, "356H", null, 512, null, "1920x1200", "인텔");
        assertThat(storageOnly.getSpecs()).containsExactly("인텔 356H", "512GB");
    }

    @Test
    void displayNameRemovesOnlyMatchingTrailingCapacityAndWindows11Token() {
        assertThat(LaptopDisplayTextPolicy.displayName("MSI 모던 A16 LE J1M-R7 WIN11 (16GB/512GB)",
                16, 512, "윈도우 11 홈")).isEqualTo("MSI 모던 A16 LE J1M-R7");
        assertThat(LaptopDisplayTextPolicy.displayName("MSI 모던 A16 LE J1M-R7 WIN11 (16GB/512GB)",
                32, 512, "윈도우 11 홈")).isEqualTo("MSI 모던 A16 LE J1M-R7 (16GB/512GB)");
        assertThat(LaptopDisplayTextPolicy.displayName("HP 옴니북 7 Aero 13-bg1043AU (16GB/512GB)",
                16, 512, "프리도스")).isEqualTo("HP 옴니북 7 Aero 13-bg1043AU");
        assertThat(LaptopDisplayTextPolicy.displayName("모델명 WIN11 (16GB/512GB)",
                16, 512, null)).isEqualTo("모델명 WIN11");
    }

    @Test
    void shortCpuAndGpuNamesDropVendorWrappersForComparison() {
        assertThat(LaptopDisplayTextPolicy.shortCpuName("AMD", "AMD Ryzen 9 8940HX"))
                .isEqualTo("Ryzen 9 8940HX");
        assertThat(LaptopDisplayTextPolicy.shortCpuName("Intel", "Intel Core Ultra 7 155H"))
                .isEqualTo("Core Ultra 7 155H");
        assertThat(LaptopDisplayTextPolicy.shortCpuName("인텔", "338H")).isEqualTo("338H");
        assertThat(LaptopDisplayTextPolicy.shortGpuName("NVIDIA GeForce RTX 5070 Laptop GPU"))
                .isEqualTo("RTX 5070");
        assertThat(LaptopDisplayTextPolicy.shortGpuName("NVIDIA GeForce RTX 4060 Laptop GPU"))
                .isEqualTo("RTX 4060");
        assertThat(LaptopDisplayTextPolicy.shortGpuName("AMD Radeon 680M"))
                .isEqualTo("Radeon 680M");
        assertThat(LaptopDisplayTextPolicy.shortGpuName("Intel Arc B370"))
                .isEqualTo("Arc B370");
        assertThat(LaptopDisplayTextPolicy.shortGpuName("Intel Iris Xe Graphics"))
                .isEqualTo("Iris Xe");
        assertThat(LaptopDisplayTextPolicy.shortGpuName("Intel Graphics"))
                .isEqualTo("Intel Graphics");
    }
}
