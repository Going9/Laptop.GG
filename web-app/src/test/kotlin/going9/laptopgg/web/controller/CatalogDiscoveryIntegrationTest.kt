package going9.laptopgg.web.controller

import going9.laptopgg.application.catalog.AdminLaptopCatalog
import going9.laptopgg.application.catalog.CatalogInput
import org.assertj.core.api.Assertions.assertThat
import org.junit.jupiter.api.Test
import org.springframework.beans.factory.annotation.Autowired
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc
import org.springframework.boot.test.context.SpringBootTest
import javax.sql.DataSource
import org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.user
import org.springframework.test.context.ActiveProfiles
import org.springframework.test.web.servlet.MockMvc
import org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get
import org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch
import org.springframework.test.web.servlet.result.MockMvcResultMatchers.status

@SpringBootTest(properties = ["LAPTOPGG_AFFILIATE_ONLY=true", "spring.datasource.url=jdbc:h2:mem:laptopgg-discovery;MODE=PostgreSQL;DB_CLOSE_DELAY=-1;DB_CLOSE_ON_EXIT=FALSE"])
@AutoConfigureMockMvc
@ActiveProfiles("test")
class CatalogDiscoveryIntegrationTest(@Autowired val mvc: MockMvc, @Autowired val db: DataSource,
                                      @Autowired val catalog: AdminLaptopCatalog) {
    @Test
    fun `directory filters only published models across all pages including beyond 100`() {
        val ids = mutableListOf<Long>()
        try {
            repeat(106) { index ->
                val row = catalog.create(CatalogInput("Paged model $index", "https://link.coupang.com/a/paged-$index", 500000,
                    cpu = "Core Ultra 5 125H", ramSize = 16, weight = 1.2, graphicsType = "Intel Arc"))
                ids.add(row.id)
            }
            db.connection.use { c -> c.prepareStatement("update recommendation_score set gate_score = ? where laptop_id = ? and use_case = 'OFFICE_STUDY'").use { q ->
                ids.forEachIndexed { index, id ->
                    q.setInt(1, if (index == 104) 0 else 95); q.setLong(2, id); q.addBatch()
                }
                q.executeBatch()
            } }
            catalog.disable(ids.last())
            val result = mvc.perform(get("/laptops?page=5")).andExpect(status().isOk).andReturn().response.contentAsString
            assertThat(result).contains("5 / 5", "Paged model 0")
            val filtered = mvc.perform(get("/laptops?category=OFFICE_STUDY")).andExpect(status().isOk).andReturn().response.contentAsString
            assertThat(filtered).contains("category=OFFICE_STUDY", "문서·학습", "Paged model 103")
                .doesNotContain("Paged model 104", "Paged model 105")
            mvc.perform(get("/laptops?category=OFFICE_STUDY&page=5")).andExpect(status().isOk)
            mvc.perform(get("/laptops?category=INVALID")).andExpect(status().isNotFound)
        } finally {
            ids.forEach(catalog::disable)
        }
    }

    @Test
    fun `directory only indexes published products and image patch never changes price date or publication`() {
        val record = catalog.create(CatalogInput("Discovery test", "https://link.coupang.com/a/discovery-test", 515000))
        fun row() = db.connection.use { c -> c.prepareStatement("select * from laptop where id = ?").use { s ->
            s.setLong(1, record.id); s.executeQuery().use { r -> check(r.next())
                (1..r.metaData.columnCount).associate { r.metaData.getColumnName(it) to r.getObject(it) }
            }
        } }
        val base = "/api/admin/laptops/${record.id}/image"
        val before = row()
        val image = "https://thumbnail7.coupangcdn.com/test.jpg"
        fun update(url: String) = patch(base).contentType("application/json").content("""{"imageUrl":"$url"}""")
        mvc.perform(update(image)).andExpect(status().isUnauthorized)
        mvc.perform(update("http://invalid.test/").with(user("fixture").roles("ADMIN"))).andExpect(status().isBadRequest)
        mvc.perform(update(image).with(user("fixture").roles("ADMIN"))).andExpect(status().isOk)
        assertThat(row().filterKeys { !it.equals("image_url", true) }).isEqualTo(before.filterKeys { !it.equals("image_url", true) })
        assertThat(catalog.get(record.id).imageUrl).isEqualTo(image)
        fun body(path: String) = mvc.perform(get(path)).andExpect(status().isOk).andReturn().response.contentAsString
        val detail = "https://laptopgg.com/laptops/${record.id}"
        assertThat(body("/sitemap.xml")).contains("<loc>$detail</loc>").doesNotContain("/admin/")
        assertThat(body("/laptops")).contains(record.name)
        assertThat(body("/laptops/${record.id}")).contains(detail, "application/ld+json", "priceCurrency", image)
        assertThat(body("/robots.txt")).contains("Sitemap: https://laptopgg.com/sitemap.xml")
        catalog.disable(record.id)
        assertThat(body("/sitemap.xml")).doesNotContain("<loc>$detail</loc>")
        assertThat(body("/laptops")).doesNotContain(record.name)
        val gone = mvc.perform(get("/laptops/${record.id}")).andExpect(status().isNotFound).andReturn().response.contentAsString
        assertThat(gone).contains("noindex").doesNotContain("application/ld+json")
        mvc.perform(get("/laptops?page=2147483647")).andExpect(status().isNotFound)
        mvc.perform(update(image).with(user("fixture").roles("ADMIN"))).andExpect(status().isOk)
        assertThat(catalog.get(record.id).active).isFalse()
    }
}
