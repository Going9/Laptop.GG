package going9.laptopgg.config;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.boot.webmvc.test.autoconfigure.MockMvcPrint;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.test.context.ContextConfiguration;
import org.springframework.test.web.servlet.MockMvc;

import java.util.UUID;

import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.httpBasic;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@WebMvcTest(properties = {"LAPTOPGG_ADMIN_PASSWORD_HASH=", "LAPTOPGG_ADMIN_API_TOKEN="})
@AutoConfigureMockMvc(print = MockMvcPrint.NONE)
@ContextConfiguration(classes = {AdminSecurityConfig.class, SecurityProbe.class})
class UnconfiguredAdminSecurityTest {
    @Autowired
    private MockMvc mvc;

    @Test
    void noConfiguredSecretsLeaveBothAdminEntryPointsLockedButPublicWritesAccessible() throws Exception {
        mvc.perform(get("/admin/laptops/security-probe")
                        .with(httpBasic("laptopgg", UUID.randomUUID().toString())))
                .andExpect(status().isUnauthorized());
        mvc.perform(get("/admin/quality-security-probe")
                        .with(httpBasic("laptopgg", UUID.randomUUID().toString())))
                .andExpect(status().isUnauthorized());
        mvc.perform(post("/api/admin/laptops/security-probe")
                        .header("Authorization", "Bearer " + UUID.randomUUID()))
                .andExpect(status().isUnauthorized());
        mvc.perform(post("/public-security-probe")).andExpect(status().isOk());
    }
}
