package going9.laptopgg.web.controller

import com.fasterxml.jackson.databind.ObjectMapper
import org.assertj.core.api.Assertions.assertThat
import org.junit.jupiter.api.Test
import org.springframework.beans.factory.annotation.Autowired
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc
import org.springframework.boot.test.context.SpringBootTest
import org.springframework.http.MediaType.APPLICATION_JSON
import javax.sql.DataSource
import org.springframework.test.context.ActiveProfiles
import org.springframework.test.context.DynamicPropertyRegistry
import org.springframework.test.context.DynamicPropertySource
import org.springframework.test.web.servlet.MockMvc
import org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*
import org.springframework.test.web.servlet.result.MockMvcResultMatchers.*
import java.util.UUID

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
class AdminLaptopApiIntegrationTest(@Autowired private val mvc: MockMvc, @Autowired private val mapper: ObjectMapper, @Autowired private val dataSource: DataSource) {
    companion object {
        private val token = UUID.randomUUID().toString()
        @JvmStatic @DynamicPropertySource
        fun credentials(props: DynamicPropertyRegistry) {
            props.add("LAPTOPGG_ADMIN_API_TOKEN") { token }
            props.add("LAPTOPGG_AFFILIATE_ONLY") { true }
        }
    }

    @Test fun `create update and disable from real API updates public recommendations`() {
        val url = "/api/admin/laptops"
        val body = """{"name":"Catalog integration laptop","price":980000,"weight":1.25,"screenSize":14,
            "ramSize":16,"storageCapacity":512,"cpu":"Core Ultra 7 155H","affiliateUrl":"https://link.coupang.com/a/fixture"}"""
        val auth = "Bearer $token"
        mvc.perform(post(url).contentType(APPLICATION_JSON).content(body)).andExpect(status().isUnauthorized)
        mvc.perform(post(url).header("Authorization",auth).contentType(APPLICATION_JSON)
            .content(body.replace("link.coupang.com", "unrelated.example"))).andExpect(status().isBadRequest)
        val id = mapper.readTree(mvc.perform(post(url).header("Authorization",auth)
            .contentType(APPLICATION_JSON).content(body)).andExpect(status().isCreated)
            .andExpect(jsonPath("$.active").value(true)).andReturn().response.contentAsByteArray)["id"].asLong()
        mvc.perform(get(url).header("Authorization",auth).param("q","Catalog integration laptop"))
            .andExpect(status().isOk).andExpect(jsonPath("$[0].id").value(id.toInt()))
        mvc.perform(post(url).header("Authorization",auth).contentType(APPLICATION_JSON).content(body))
            .andExpect(status().isConflict)
        mvc.perform(put("$url/$id").header("Authorization",auth).contentType(APPLICATION_JSON)
            .content(body.replace("980000","970000"))).andExpect(status().isOk)
            .andExpect(jsonPath("$.price").value(970000))
        mvc.perform(patch("$url/$id/offer").header("Authorization",auth).contentType(APPLICATION_JSON)
            .content("""{"price":960000,"affiliateUrl":"https://link.coupang.com/a/revised"}"""))
            .andExpect(status().isOk).andExpect(jsonPath("$.price").value(960000))
            .andExpect(jsonPath("$.ramSize").value(16)).andExpect(jsonPath("$.screenSize").value(14))
        fun offerHistory() = dataSource.connection.use { conn ->
            conn.prepareStatement("select price, affiliate_url from laptop_offer_price_history where laptop_id=? order by id").use { st ->
                st.setLong(1, id)
                st.executeQuery().use { rs -> generateSequence { if (rs.next()) rs.getInt(1) to rs.getString(2).substringAfterLast('/') else null }.toList() }
            }
        }
        fun offer(price: Int, link: String) = patch("$url/$id/offer").header("Authorization", auth).contentType(APPLICATION_JSON)
            .content("""{"price":$price,"affiliateUrl":"https://link.coupang.com/a/$link"}""")
        val changes = listOf(980000 to "fixture", 970000 to "fixture", 960000 to "revised")
        assertThat(offerHistory()).isEqualTo(changes)
        mvc.perform(offer(960000, "revised")).andExpect(status().isOk)
        mvc.perform(offer(0, "revised")).andExpect(status().isBadRequest)
        assertThat(offerHistory()).isEqualTo(changes)
        mvc.perform(offer(960000, "relinked")).andExpect(status().isOk)
        mvc.perform(offer(960000, "revised")).andExpect(status().isOk)
        assertThat(offerHistory()).isEqualTo(changes + (960000 to "relinked") + (960000 to "revised"))
        fun recommendedIds(): List<Long> {
            val json = mvc.perform(post("/api/recommends").contentType(APPLICATION_JSON)
                .content("""{"budget":1500000,"maxWeightKg":1.5,"screenSizes":[14],"useCase":"NOT_SURE"}"""))
                .andExpect(status().isOk).andReturn().response.contentAsByteArray
            return mapper.readTree(json)["content"].map { it["id"].asLong() }
        }
        assertThat(recommendedIds()).contains(id)
        mvc.perform(get("/laptops/$id")).andExpect(status().isOk)
        mvc.perform(get("/api/laptops").param("id", id.toString())).andExpect(status().isOk)
        dataSource.connection.use { connection ->
            connection.prepareStatement("update laptop set affiliate_active = false, affiliate_url = null where id = ?").use {
                it.setLong(1, id)
                assertThat(it.executeUpdate()).isEqualTo(1)
            }
        }
        assertThat(recommendedIds()).doesNotContain(id)
        mvc.perform(get("/laptops/$id")).andExpect(status().isNotFound)
        mvc.perform(get("/api/laptops").param("id", id.toString())).andExpect(status().isNotFound)
        mvc.perform(get("/api/comments").param("laptopId", id.toString())).andExpect(status().isNotFound)
        mvc.perform(patch("$url/$id/offer").header("Authorization", auth).contentType(APPLICATION_JSON)
            .content("""{"price":960000,"affiliateUrl":"https://link.coupang.com/a/revised"}"""))
            .andExpect(status().isOk)
        val colorUrl = "$url/$id/display-color"
        val input = """{"colorGamut":"sRGB 100%, DCI-P3 ≥95%","gamutSourceUrl":"https://example.com/spec",
            "deltaE":2,"deltaEQualifier":"LT","deltaEMethod":"평균 ΔE2000","accuracySourceUrl":"https://example.com/report",
            "evidenceNote":"패널 대조 메모"}"""
        fun readPriceState() = dataSource.connection.use { conn ->
            conn.prepareStatement("select price,price_checked_at,affiliate_url,affiliate_active from laptop where id=?").use { st ->
                st.setLong(1, id)
                st.executeQuery().use { rs -> check(rs.next()); (1..4).map { rs.getString(it) } }
            }
        }
        val before = readPriceState()
        val source = "https://www.coupang.com/vp/products/123?itemId=456&vendorItemId=789"
        fun setSource(value: String) = put("$url/$id/source").header("Authorization", auth).contentType(APPLICATION_JSON)
            .content(mapper.writeValueAsBytes(mapOf("sourceProductUrl" to value)))
        mvc.perform(setSource("https://link.coupang.com/a/fixture")).andExpect(status().isBadRequest)
        mvc.perform(setSource("$source&from=share")).andExpect(status().isOk)
            .andExpect(jsonPath("$.sourceProductUrl").value(source))
        assertThat(readPriceState()).isEqualTo(before)
        mvc.perform(get("$url/$id").header("Authorization", auth))
            .andExpect(status().isOk).andExpect(jsonPath("$.sourceProductUrl").value(source))
        mvc.perform(get("/api/laptops").param("id", id.toString()))
            .andExpect(status().isOk).andExpect(jsonPath("$.sourceProductUrl").doesNotExist())
        fun putColor(json: String) = put(colorUrl).header("Authorization", auth).contentType(APPLICATION_JSON).content(json)
        mvc.perform(put(colorUrl).contentType(APPLICATION_JSON).content(input)).andExpect(status().isUnauthorized)
        mvc.perform(putColor("""{"deltaE":2}""")).andExpect(status().isBadRequest)
        mvc.perform(putColor("""{"colorGamut":"sRGB 100%"}""")).andExpect(status().isBadRequest)
        mvc.perform(putColor(input)).andExpect(status().isOk).andExpect(jsonPath("$.displayColor.deltaE").value(2))
        assertThat(readPriceState()).isEqualTo(before)
        mvc.perform(get("/api/laptops").param("id", id.toString()))
            .andExpect(jsonPath("$.displayColor.colorGamut").value("sRGB 100%, DCI-P3 ≥95%"))
            .andExpect(jsonPath("$.displayColor.evidenceNote").doesNotExist())
            .andExpect(jsonPath("$.displayColor.deltaE").doesNotExist())
            .andExpect(jsonPath("$.displayColor.deltaEMethod").doesNotExist())
            .andExpect(jsonPath("$.displayColor.gamutSourceUrl").doesNotExist())
            .andExpect(jsonPath("$.displayColor.accuracySourceUrl").doesNotExist())
        val rendered = mvc.perform(get("/laptops/$id")).andExpect(status().isOk).andReturn().response.getContentAsString(Charsets.UTF_8)
        assertThat(rendered).contains("DCI-P3 ≥95%")
            .doesNotContain("ΔE", "평균 ΔE2000", "https://example.com/report", "패널 대조 메모")
        mvc.perform(delete("$url/$id").header("Authorization",auth)).andExpect(status().isNoContent)
        val inactive = readPriceState()
        mvc.perform(putColor("""{"colorGamut":"Display P3","gamutSourceUrl":"https://example.com/p3"}"""))
            .andExpect(status().isOk).andExpect(jsonPath("$.displayColor.deltaE").doesNotExist())
        assertThat(readPriceState()).isEqualTo(inactive)
        mvc.perform(get("$url/$id").header("Authorization",auth)).andExpect(status().isOk)
            .andExpect(jsonPath("$.active").value(false))
        assertThat(recommendedIds()).doesNotContain(id)
    }
}
