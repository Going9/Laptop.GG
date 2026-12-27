package going9.laptopgg.web;

import going9.laptopgg.catalog.CatalogInput;
import going9.laptopgg.catalog.CatalogService;
import going9.laptopgg.catalog.DisplayColor;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Import;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;

import java.math.BigDecimal;
import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest(properties = {
        "LAPTOPGG_AFFILIATE_ONLY=true",
        "spring.datasource.url=jdbc:h2:mem:laptop-detail-json;MODE=PostgreSQL;DB_CLOSE_DELAY=-1;DB_CLOSE_ON_EXIT=FALSE",
        "spring.main.allow-bean-definition-overriding=true"
})
@AutoConfigureMockMvc
@ActiveProfiles("test")
@Import(LaptopDetailJsonCompatibilityTest.FixedClock.class)
class LaptopDetailJsonCompatibilityTest {
    private static final Instant NOW = Instant.parse("2026-12-25T03:00:00Z");

    @TestConfiguration(proxyBeanMethods = false)
    static class FixedClock {
        @Bean
        Clock clock() {
            return Clock.fixed(NOW, ZoneOffset.UTC);
        }
    }

    @Autowired
    private MockMvc mvc;

    @Autowired
    private CatalogService catalog;

    @Autowired
    private JdbcTemplate jdbc;

    @Test
    void publicDetailJsonMatchesCapturedContract() throws Exception {
        long id = catalog.create(new CatalogInput(
                "LG 그램 Pro",
                "https://link.coupang.com/a/detail-json",
                1_490_000,
                "https://example.com/laptop.jpg",
                "Core Ultra 5 125H",
                16,
                512,
                1.2,
                "Intel Graphics",
                "내부 추천 메모",
                14,
                "Windows 11 Home",
                "https://www.coupang.com/vp/products/122?itemId=4&vendorItemId=5")).id();
        jdbc.update("""
                update laptop set is_ram_replaceable = false, is_supports_pd_charging = true,
                  usbccount = 2, usbacount = 1, cpu_manufacturer = '인텔', resolution = '1920x1200',
                  brightness = 300, refresh_rate = 60, ram_type = 'LPDDR5X', tgp = 0,
                  thunderbolt_count = 1, sd_card = 'microSD', battery_capacity = 60.0,
                  storage_slot_count = 1
                where id = ?
                """, id);
        catalog.setDisplayColor(id, new DisplayColor(
                "DCI-P3 100%", "https://example.com/spec",
                new BigDecimal("1.5"), "LT", "평균 ΔE2000",
                "https://example.com/report", "패널 대조 메모"));

        String json = mvc.perform(get("/api/laptops").param("id", Long.toString(id)))
                .andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString();

        assertThat(json).isEqualTo("{\"id\":1,\"name\":\"LG 그램 Pro\",\"imageUrl\":\"https://example.com/laptop.jpg\","
                + "\"manufacturer\":\"LG\",\"price\":1490000,\"cpuManufacturer\":\"인텔\","
                + "\"cpu\":\"Core Ultra 5 125H\",\"os\":\"윈도우 11 홈\",\"screenSize\":14,"
                + "\"resolution\":\"1920x1200\",\"brightness\":300,\"refreshRate\":60,\"ramSize\":16,"
                + "\"ramType\":\"LPDDR5X\",\"isRamReplaceable\":false,\"graphicsType\":\"Intel Graphics\","
                + "\"tgp\":0,\"thunderboltCount\":1,\"usbCCount\":2,\"usbACount\":1,\"sdCard\":\"microSD\","
                + "\"isSupportsPdCharging\":true,\"batteryCapacity\":60.0,\"storageCapacity\":512,"
                + "\"storageSlotCount\":1,\"weight\":1.2,\"affiliateUrl\":\"https://link.coupang.com/a/detail-json\","
                + "\"displayColor\":{\"colorGamut\":\"DCI-P3 100%\",\"gamutSourceUrl\":null,\"deltaE\":null,"
                + "\"deltaEQualifier\":null,\"deltaEMethod\":null,\"accuracySourceUrl\":null,"
                + "\"evidenceNote\":null},\"affiliateManaged\":true,\"affiliatePriceDate\":\"2026-12-25\","
                + "\"affiliatePriceFresh\":true,\"priceStale\":false,\"purchaseBlockedReason\":null}");
    }
}
