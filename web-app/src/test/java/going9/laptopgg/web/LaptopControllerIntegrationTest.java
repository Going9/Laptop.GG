package going9.laptopgg.web;

import going9.laptopgg.catalog.CatalogInput;
import going9.laptopgg.catalog.CatalogService;
import going9.laptopgg.recommendation.OfferStatus;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;

import javax.sql.DataSource;
import java.sql.Timestamp;
import java.time.Duration;
import java.time.Instant;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest(properties = {
        "LAPTOPGG_AFFILIATE_ONLY=true",
        "spring.datasource.url=jdbc:h2:mem:laptop-detail-api;MODE=PostgreSQL;DB_CLOSE_DELAY=-1;DB_CLOSE_ON_EXIT=FALSE"
})
@AutoConfigureMockMvc
@ActiveProfiles("test")
class LaptopControllerIntegrationTest {
    @Autowired
    private MockMvc mvc;

    @Autowired
    private CatalogService catalog;

    @Autowired
    private DataSource dataSource;

    @Test
    void publicDetailKeepsExistingFieldNamesNullsUsageAndKoreanDates() throws Exception {
        Long id = catalog.create(new CatalogInput(
                "  LG   그램 Pro  ",
                "https://link.coupang.com/a/detail-api",
                1_490_000,
                "https://example.com/laptop.jpg",
                "Core Ultra 5",
                16,
                512,
                1.2,
                "Intel Graphics",
                null,
                14,
                "Windows 11 Home",
                "https://www.coupang.com/vp/products/122?itemId=4&vendorItemId=5")).id();
        try (var connection = dataSource.getConnection()) {
            try (var statement = connection.prepareStatement(
                    "update laptop set is_ram_replaceable = false, is_supports_pd_charging = true, "
                            + "usbccount = 2, usbacount = 1, product_code = 'DAT-1', "
                            + "cpu_manufacturer = '인텔', resolution = '1920x1200', brightness = 300, "
                            + "refresh_rate = 60, ram_type = 'LPDDR5X', tgp = 0, thunderbolt_count = 1, "
                            + "sd_card = 'microSD', battery_capacity = 60.0, storage_slot_count = 1 "
                            + "where id = ?")) {
                statement.setLong(1, id);
                assertThat(statement.executeUpdate()).isEqualTo(1);
            }
            try (var statement = connection.prepareStatement(
                    "insert into laptop_usage (laptop_id, laptop_usage) values (?, ?)")) {
                statement.setLong(1, id);
                statement.setString(2, "사무/인강용");
                assertThat(statement.executeUpdate()).isEqualTo(1);
            }
        }

        String json = mvc.perform(get("/api/laptops").param("id", id.toString()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id").value(id))
                .andExpect(jsonPath("$.name").value("LG   그램 Pro"))
                .andExpect(jsonPath("$.manufacturer").value("LG"))
                .andExpect(jsonPath("$.detailPage").value("/laptops/" + id))
                .andExpect(jsonPath("$.price").value(1_490_000))
                .andExpect(jsonPath("$.os").value("윈도우 11 홈"))
                .andExpect(jsonPath("$.isRamReplaceable").value(false))
                .andExpect(jsonPath("$.isSupportsPdCharging").value(true))
                .andExpect(jsonPath("$.usbCCount").value(2))
                .andExpect(jsonPath("$.usbACount").value(1))
                .andExpect(jsonPath("$.batteryCapacity").value(60.0))
                .andExpect(jsonPath("$.usage[0]").value("사무/인강용"))
                .andExpect(jsonPath("$.affiliateUrl").value("https://link.coupang.com/a/detail-api"))
                .andExpect(jsonPath("$.affiliateManaged").value(true))
                .andExpect(jsonPath("$.affiliatePriceFresh").value(true))
                .andExpect(jsonPath("$.affiliatePriceDate").isNotEmpty())
                .andExpect(jsonPath("$.displayColor.colorGamut").doesNotExist())
                .andExpect(jsonPath("$.sourceProductUrl").doesNotExist())
                .andReturn().getResponse().getContentAsString();
        assertThat(json).contains(
                "\"isRamReplaceable\":false",
                "\"isSupportsPdCharging\":true",
                "\"usbCCount\":2",
                "\"displayColor\":{\"colorGamut\":null");
    }

    @Test
    void publicDetailHidesAffiliateUrlWhenOfferIsNotLinkableAndKeepsMemoPrivate() throws Exception {
        Long id = catalog.create(new CatalogInput(
                "SOLD OUT 상품",
                "https://link.coupang.com/a/detail-sold-out",
                1_490_000,
                "https://example.com/laptop.jpg",
                "Core Ultra 5",
                16,
                512,
                1.2,
                "Intel Graphics",
                null,
                14,
                "Windows 11 Home",
                "https://www.coupang.com/vp/products/123?itemId=4&vendorItemId=5")).id();
        catalog.updateOfferStatus(id, OfferStatus.SOLD_OUT, "내부 메모");

        String json = mvc.perform(get("/api/laptops").param("id", id.toString()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.affiliateUrl").doesNotExist())
                .andExpect(jsonPath("$.priceStale").value(false))
                .andExpect(jsonPath("$.purchaseBlockedReason")
                        .value(org.hamcrest.Matchers.containsString("품절")))
                .andReturn().getResponse().getContentAsString();
        assertThat(json).doesNotContain("내부 메모");
    }

    @Test
    void staleDetailHidesAffiliateLinksAndKeepsPriceWhileFreshDetailHasTwoLinks() throws Exception {
        String staleReason = "최근에 확인한 가격이 없어 다시 확인하는 중이에요.";
        Long freshId = catalog.create(new CatalogInput(
                "신선 상세 상품",
                "https://link.coupang.com/a/detail-fresh",
                1_200_000,
                "https://example.com/laptop.jpg",
                "Core Ultra 5 125H",
                16,
                512,
                1.2,
                "Intel Graphics",
                null,
                14,
                "Windows 11 Home",
                "https://www.coupang.com/vp/products/201?itemId=4&vendorItemId=5")).id();
        Long staleId = catalog.create(new CatalogInput(
                "만료 상세 상품",
                "https://link.coupang.com/a/detail-stale",
                1_300_000,
                "https://example.com/laptop.jpg",
                "Core Ultra 5 125H",
                16,
                512,
                1.2,
                "Intel Graphics",
                null,
                14,
                "Windows 11 Home",
                "https://www.coupang.com/vp/products/202?itemId=4&vendorItemId=5")).id();
        try (var connection = dataSource.getConnection();
             var statement = connection.prepareStatement(
                     "update laptop set price_checked_at = ? where id = ?")) {
            statement.setTimestamp(1, Timestamp.from(Instant.now().minus(Duration.ofHours(49))));
            statement.setLong(2, staleId);
            assertThat(statement.executeUpdate()).isEqualTo(1);
        }

        String staleHtml = mvc.perform(get("/laptops/" + staleId))
                .andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString();
        assertThat(count(staleHtml, "href=\"https://link.coupang.com")).isZero();
        assertThat(count(staleHtml, staleReason)).isEqualTo(1);
        assertThat(staleHtml).doesNotContain("detail-sticky-bar");
        mvc.perform(get("/api/laptops").param("id", staleId.toString()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.affiliateUrl").doesNotExist())
                .andExpect(jsonPath("$.purchaseBlockedReason").value(staleReason))
                .andExpect(jsonPath("$.price").value(1_300_000))
                .andExpect(jsonPath("$.affiliatePriceDate").isNotEmpty())
                .andExpect(jsonPath("$.affiliatePriceFresh").value(false))
                .andExpect(jsonPath("$.priceStale").value(true));

        String freshHtml = mvc.perform(get("/laptops/" + freshId))
                .andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString();
        assertThat(count(freshHtml, "href=\"https://link.coupang.com/a/detail-fresh\"")).isEqualTo(2);
        assertThat(freshHtml).doesNotContain(staleReason);
        mvc.perform(get("/api/laptops").param("id", freshId.toString()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.affiliateUrl").value("https://link.coupang.com/a/detail-fresh"))
                .andExpect(jsonPath("$.purchaseBlockedReason").doesNotExist());
    }

    @Test
    void staleNonLinkableOfferStillShowsCheckedPriceDateAndStaleNotice() throws Exception {
        String staleReason = "판매 정보를 확인하는 중이에요.";
        Long id = catalog.create(new CatalogInput(
                "판매 보류 상세 상품",
                "https://link.coupang.com/a/detail-held",
                1_300_000,
                "https://example.com/laptop.jpg",
                "Core Ultra 5 125H",
                16,
                512,
                1.2,
                "Intel Graphics",
                null,
                14,
                "Windows 11 Home",
                "https://www.coupang.com/vp/products/203?itemId=4&vendorItemId=5")).id();
        catalog.updateOfferStatus(id, OfferStatus.HELD, "내부 메모");
        try (var connection = dataSource.getConnection();
             var statement = connection.prepareStatement(
                     "update laptop set price_checked_at = ? where id = ?")) {
            statement.setTimestamp(1, Timestamp.from(Instant.now().minus(Duration.ofHours(49))));
            statement.setLong(2, id);
            assertThat(statement.executeUpdate()).isEqualTo(1);
        }

        String html = mvc.perform(get("/laptops/" + id))
                .andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString();
        assertThat(html).contains("1,300,000원", "price-stale-note",
                "가격을 확인한 지 48시간이 넘었어요. 현재 가격과 다를 수 있어요.",
                "<time datetime=")
                .doesNotContain("가격 확인 불가", "href=\"https://link.coupang.com")
                .doesNotContain("내부 메모");
        mvc.perform(get("/api/laptops").param("id", id.toString()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.price").value(1_300_000))
                .andExpect(jsonPath("$.affiliateUrl").doesNotExist())
                .andExpect(jsonPath("$.affiliatePriceDate").isNotEmpty())
                .andExpect(jsonPath("$.affiliatePriceFresh").value(false))
                .andExpect(jsonPath("$.priceStale").value(true))
                .andExpect(jsonPath("$.purchaseBlockedReason").value(staleReason));
    }

    private static int count(String text, String needle) {
        int count = 0;
        int index = 0;
        while ((index = text.indexOf(needle, index)) >= 0) {
            count++;
            index += needle.length();
        }
        return count;
    }
}
