package going9.laptopgg.web;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.security.test.context.support.WithMockUser;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.containsString;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
class AdminLaptopRenderedFormTest {
    @Autowired
    private MockMvc mvc;

    @Test
    @WithMockUser(roles = "ADMIN")
    void renderedFormIncludesCsrfRejectsUnsignedSubmissionAndSavesToCatalog() throws Exception {
        String path = "/admin/laptops";
        String form = mvc.perform(get(path + "/new"))
                .andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString();
        assertThat(form).contains("partners.coupang.com", "name=\"_csrf\"", "name=\"affiliateUrl\"",
                "action=\"/admin/laptops\"");
        String editUrl = mvc.perform(post(path)
                        .param("name", "삼성전자 FORM-FIXTURE")
                        .param("price", "450000")
                        .param("sourceProductUrl", "https://www.coupang.com/vp/products/123?itemId=4&vendorItemId=5")
                        .param("affiliateUrl", "https://link.coupang.com/a/form-test"))
                .andExpect(status().isForbidden())
                .andReturn().getResponse().getRedirectedUrl();
        assertThat(editUrl).isNull();
        editUrl = mvc.perform(post(path)
                        .param("name", "삼성전자 FORM-FIXTURE")
                        .param("price", "450000")
                        .param("sourceProductUrl", "https://www.coupang.com/vp/products/123?itemId=4&vendorItemId=5")
                        .param("affiliateUrl", "https://link.coupang.com/a/form-test")
                        .with(csrf()))
                .andExpect(status().is3xxRedirection())
                .andReturn().getResponse().getRedirectedUrl();
        mvc.perform(get(editUrl)).andExpect(status().isOk())
                .andExpect(content().string(containsString("value=\"삼성전자 FORM-FIXTURE\"")));
        String detailUrl = editUrl.substring(0, editUrl.length() - "/edit".length());
        mvc.perform(get(detailUrl)).andExpect(status().isOk())
                .andExpect(content().string(containsString(
                        "https://www.coupang.com/vp/products/123?itemId=4&amp;vendorItemId=5")))
                .andExpect(content().string(containsString("제조사")))
                .andExpect(content().string(containsString("SAMSUNG")));
        Long createdId = Long.valueOf(detailUrl.substring(detailUrl.lastIndexOf('/') + 1));
        mvc.perform(get("/laptops/" + createdId)).andExpect(status().isOk())
                .andExpect(content().string(org.hamcrest.Matchers.not(
                        containsString("AS 등급"))))
                .andExpect(content().string(org.hamcrest.Matchers.not(
                        containsString("1등급"))))
                .andExpect(content().string(org.hamcrest.Matchers.not(
                        containsString("티어"))));
        String colorUrl = detailUrl + "/display-color";
        mvc.perform(get(colorUrl)).andExpect(status().isOk())
                .andExpect(content().string(containsString("name=\"_csrf\"")));
        mvc.perform(post(colorUrl)
                        .param("colorGamut", "NTSC 45%")
                        .param("gamutSourceUrl", "https://example.com/panel")
                        .param("deltaEQualifier", ""))
                .andExpect(status().isForbidden());
        mvc.perform(post(colorUrl)
                        .param("colorGamut", "NTSC 45%")
                        .param("gamutSourceUrl", "https://example.com/panel")
                        .param("deltaEQualifier", "")
                        .with(csrf()))
                .andExpect(status().is3xxRedirection());
        mvc.perform(get(colorUrl)).andExpect(status().isOk())
                .andExpect(content().string(containsString("NTSC 45%")));
        mvc.perform(get(detailUrl)).andExpect(status().isOk())
                .andExpect(content().string(containsString("NTSC 45%")));
        mvc.perform(get(path).param("q", "FORM-FIXTURE")).andExpect(status().isOk())
                .andExpect(content().string(containsString("href=\"" + detailUrl + "\">삼성전자 FORM-FIXTURE</a>")));
    }
}
