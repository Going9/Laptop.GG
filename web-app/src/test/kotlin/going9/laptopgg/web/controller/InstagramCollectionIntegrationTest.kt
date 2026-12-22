package going9.laptopgg.web.controller

import going9.laptopgg.application.catalog.*
import org.assertj.core.api.Assertions.assertThat
import org.junit.jupiter.api.Test
import org.springframework.beans.factory.annotation.Autowired
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc
import org.springframework.boot.test.context.SpringBootTest
import org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.user
import org.springframework.test.context.ActiveProfiles
import org.springframework.test.web.servlet.MockMvc
import org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*
import org.springframework.test.web.servlet.result.MockMvcResultMatchers.status

@SpringBootTest(properties=["spring.datasource.url=jdbc:h2:mem:instagram;MODE=PostgreSQL;DB_CLOSE_DELAY=-1"])
@AutoConfigureMockMvc @ActiveProfiles("test")
class InstagramCollectionIntegrationTest(@Autowired val mvc: MockMvc, @Autowired val catalog: AdminLaptopCatalog) {
    @Test fun `real page reflects ordered active products and authenticated editorial changes only`() {
        val id=catalog.create(CatalogInput("현재 상품", "https://link.coupang.com/a/ig-ex", 515000)).id
        val api="/api/admin/laptops/collections/instagram/design-test"
        val admin=user("editor").roles("ADMIN")
        fun save(ids:String)=put(api).contentType("application/json").content("""{"title":"게시글 제목","postedOn":"2026-12-22","postCode":"INSTAG001","productIds":[$ids]}""")
        fun page()=mvc.perform(get("/instagram")).andExpect(status().isOk).andReturn().response.getContentAsString(Charsets.UTF_8)
        mvc.perform(save("$id")).andExpect(status().isUnauthorized)
        mvc.perform(get("/api/admin/laptops/collections/instagram")).andExpect(status().isUnauthorized)
        mvc.perform(save("$id,$id").with(admin)).andExpect(status().isBadRequest)
        mvc.perform(save("999999").with(admin)).andExpect(status().isBadRequest)
        mvc.perform(save("$id").with(admin)).andExpect(status().isOk)
        assertThat(page()).contains("게시글 제목", "/laptops/$id", "515,000원","현재 상품","INSTAG001").doesNotContain("link.coupang.com")
        catalog.disable(id)
        assertThat(page()).contains("1번 제품은 현재 공개되지 않습니다.").doesNotContain("/laptops/$id","현재 상품","515,000원")
        mvc.perform(delete(api).with(admin)).andExpect(status().isNoContent)
        assertThat(page()).contains("아직 등록된 게시물이 없습니다.").doesNotContain("게시글 제목")
    }
}
