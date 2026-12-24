package going9.laptopgg.web.controller

import org.assertj.core.api.Assertions.assertThat
import org.hamcrest.Matchers.containsString
import org.junit.jupiter.api.Test
import org.springframework.beans.factory.annotation.Autowired
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc
import org.springframework.boot.test.context.SpringBootTest
import org.springframework.security.test.context.support.WithMockUser
import org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf
import org.springframework.test.context.ActiveProfiles
import org.springframework.test.web.servlet.MockMvc
import org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get
import org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post
import org.springframework.test.web.servlet.result.MockMvcResultMatchers.content
import org.springframework.test.web.servlet.result.MockMvcResultMatchers.status

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
class AdminLaptopRenderedFormTest(
    @Autowired private val mvc: MockMvc,
) {
    @Test
    @WithMockUser(roles = ["ADMIN"])
    fun `rendered form includes CSRF rejects unsigned submission and saves to the catalog`() {
        val path = "/admin/laptops"
        val form = mvc.perform(get("$path/new"))
            .andExpect(status().isOk)
            .andReturn().response.contentAsString
        assertThat(form).contains("partners.coupang.com", "name=\"_csrf\"", "name=\"affiliateUrl\"", "action=\"/admin/laptops\"")
        fun submission() = post(path).param("name", "FORM-FIXTURE").param("price", "450000")
            .param("sourceProductUrl", "https://www.coupang.com/vp/products/123?itemId=4&vendorItemId=5")
            .param("affiliateUrl", "https://link.coupang.com/a/form-test")
        mvc.perform(submission()).andExpect(status().isForbidden)
        val editUrl = mvc.perform(submission().with(csrf()))
            .andExpect(status().is3xxRedirection).andReturn().response.redirectedUrl!!
        mvc.perform(get(editUrl)).andExpect(status().isOk)
            .andExpect(content().string(containsString("value=\"FORM-FIXTURE\"")))
        val detailUrl = editUrl.removeSuffix("/edit")
        mvc.perform(get(detailUrl)).andExpect(status().isOk)
            .andExpect(content().string(containsString("https://www.coupang.com/vp/products/123?itemId=4&amp;vendorItemId=5")))
        val colorUrl = "$detailUrl/display-color"
        mvc.perform(get(colorUrl)).andExpect(status().isOk).andExpect(content().string(containsString("name=\"_csrf\"")))
        fun colorForm() = post(colorUrl).param("colorGamut", "NTSC 45%")
            .param("gamutSourceUrl", "https://example.com/panel").param("deltaEQualifier", "")
        mvc.perform(colorForm()).andExpect(status().isForbidden)
        mvc.perform(colorForm().with(csrf())).andExpect(status().is3xxRedirection)
        mvc.perform(get(colorUrl)).andExpect(status().isOk).andExpect(content().string(containsString("NTSC 45%")))
        mvc.perform(get(detailUrl)).andExpect(status().isOk).andExpect(content().string(containsString("NTSC 45%")))
        mvc.perform(get(path).param("q", "FORM-FIXTURE")).andExpect(status().isOk)
            .andExpect(content().string(containsString("href=\"$detailUrl\">FORM-FIXTURE</a>")))
    }
}
