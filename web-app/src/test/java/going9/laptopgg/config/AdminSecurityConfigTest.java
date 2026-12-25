package going9.laptopgg.config;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.boot.webmvc.test.autoconfigure.MockMvcPrint;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.test.context.ContextConfiguration;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.test.web.servlet.MockMvc;

import java.util.UUID;

import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.httpBasic;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@WebMvcTest
@AutoConfigureMockMvc(print = MockMvcPrint.NONE)
@ContextConfiguration(classes = {AdminSecurityConfig.class, SecurityProbe.class})
class AdminSecurityConfigTest {
    private static final String password = UUID.randomUUID().toString();
    private static final String token = UUID.randomUUID().toString();
    private static final String hash = new BCryptPasswordEncoder().encode(password);

    @DynamicPropertySource
    static void credentials(DynamicPropertyRegistry properties) {
        properties.add("LAPTOPGG_ADMIN_PASSWORD_HASH", () -> hash);
        properties.add("LAPTOPGG_ADMIN_API_TOKEN", () -> token);
    }

    @Autowired
    private MockMvc mvc;

    @Test
    void browserChallengesAnonymousRequestAndChecksCsrfEvenWithValidBasicAuth() throws Exception {
        String url = "/admin/laptops/security-probe";
        mvc.perform(get(url)).andExpect(status().isUnauthorized());
        mvc.perform(get(url).with(httpBasic("laptopgg", password))).andExpect(status().isOk());
        mvc.perform(post(url).with(httpBasic("laptopgg", password))).andExpect(status().isForbidden());
        mvc.perform(post(url).with(httpBasic("laptopgg", password)).with(csrf())).andExpect(status().isOk());
        mvc.perform(get(url).header("Authorization", "Bearer " + token)).andExpect(status().isUnauthorized());
    }

    @Test
    void everyAdminScreenPathRequiresBasicAdminAuthentication() throws Exception {
        for (String url : new String[]{
                "/admin",
                "/admin/quality",
                "/admin/quality-security-probe",
                "/admin/demand-security-probe",
                "/admin/ai-usage-security-probe"
        }) {
            mvc.perform(get(url)).andExpect(status().isUnauthorized());
        }
        mvc.perform(get("/admin/quality-security-probe").with(httpBasic("laptopgg", password)))
                .andExpect(status().isOk());
        mvc.perform(get("/admin/demand-security-probe").with(httpBasic("laptopgg", password)))
                .andExpect(status().isOk());
        mvc.perform(get("/admin/ai-usage-security-probe").with(httpBasic("laptopgg", password)))
                .andExpect(status().isOk());
    }

    @Test
    void apiRequiresItsOwnTokenAndPublicPostRemainsUnchanged() throws Exception {
        String url = "/api/admin/laptops/security-probe";
        mvc.perform(post(url)).andExpect(status().isUnauthorized());
        mvc.perform(post(url).with(httpBasic("laptopgg", password))).andExpect(status().isUnauthorized());
        mvc.perform(post(url).header("Authorization", "Bearer " + UUID.randomUUID()))
                .andExpect(status().isUnauthorized());
        mvc.perform(post(url).header("Authorization", "Bearer " + token)).andExpect(status().isOk());
        mvc.perform(post("/public-security-probe")).andExpect(status().isOk());
    }
}
