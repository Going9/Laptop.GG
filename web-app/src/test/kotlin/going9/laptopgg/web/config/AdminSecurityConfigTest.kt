package going9.laptopgg.web.config

import org.junit.jupiter.api.Test
import org.springframework.beans.factory.annotation.Autowired
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc
import org.springframework.boot.test.autoconfigure.web.servlet.MockMvcPrint
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder
import org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf
import org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.httpBasic
import org.springframework.test.context.ContextConfiguration
import org.springframework.test.context.DynamicPropertyRegistry
import org.springframework.test.context.DynamicPropertySource
import org.springframework.test.web.servlet.MockMvc
import org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get
import org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post
import org.springframework.test.web.servlet.result.MockMvcResultMatchers.status
import org.springframework.web.bind.annotation.GetMapping
import org.springframework.web.bind.annotation.PostMapping
import org.springframework.web.bind.annotation.RestController
import java.util.UUID

@org.springframework.boot.test.context.TestComponent
@RestController
internal class SecurityProbe {
    @GetMapping("/admin/laptops/security-probe")
    fun getForm() = "ok"

    @PostMapping("/admin/laptops/security-probe", "/api/admin/laptops/security-probe", "/public-security-probe")
    fun write() = "ok"
}

@WebMvcTest
@AutoConfigureMockMvc(print = MockMvcPrint.NONE)
@ContextConfiguration(classes = [AdminSecurityConfig::class, SecurityProbe::class])
class AdminSecurityConfigTest(@Autowired private val mvc: MockMvc) {
    companion object {
        private val password = UUID.randomUUID().toString()
        private val token = UUID.randomUUID().toString()
        private val hash = BCryptPasswordEncoder().encode(password)
        @JvmStatic @DynamicPropertySource
        fun credentials(properties: DynamicPropertyRegistry) {
            properties.add("LAPTOPGG_ADMIN_PASSWORD_HASH") { hash }
            properties.add("LAPTOPGG_ADMIN_API_TOKEN") { token }
        }
    }

    @Test
    fun `browser challenges anonymous request and checks CSRF even with valid Basic auth`() {
        val url = "/admin/laptops/security-probe"
        mvc.perform(get(url)).andExpect(status().isUnauthorized)
        mvc.perform(get(url).with(httpBasic("laptopgg", password))).andExpect(status().isOk)
        mvc.perform(post(url).with(httpBasic("laptopgg", password))).andExpect(status().isForbidden)
        mvc.perform(post(url).with(httpBasic("laptopgg", password)).with(csrf())).andExpect(status().isOk)
        mvc.perform(get(url).header("Authorization", "Bearer $token")).andExpect(status().isUnauthorized)
    }

    @Test
    fun `API requires its own token and public POST remains unchanged`() {
        val url = "/api/admin/laptops/security-probe"
        mvc.perform(post(url)).andExpect(status().isUnauthorized)
        mvc.perform(post(url).with(httpBasic("laptopgg", password))).andExpect(status().isUnauthorized)
        mvc.perform(post(url).header("Authorization", "Bearer " + UUID.randomUUID())).andExpect(status().isUnauthorized)
        mvc.perform(post(url).header("Authorization", "Bearer $token")).andExpect(status().isOk)
        mvc.perform(post("/public-security-probe")).andExpect(status().isOk)
    }
}

@WebMvcTest(properties = ["LAPTOPGG_ADMIN_PASSWORD_HASH=", "LAPTOPGG_ADMIN_API_TOKEN="])
@AutoConfigureMockMvc(print = MockMvcPrint.NONE)
@ContextConfiguration(classes = [AdminSecurityConfig::class, SecurityProbe::class])
class UnconfiguredAdminSecurityTest(@Autowired private val mvc: MockMvc) {
    @Test
    fun `no configured secrets leave both admin entry points locked but public writes accessible`() {
        mvc.perform(get("/admin/laptops/security-probe").with(httpBasic("laptopgg", UUID.randomUUID().toString())))
            .andExpect(status().isUnauthorized)
        mvc.perform(post("/api/admin/laptops/security-probe").header("Authorization", "Bearer " + UUID.randomUUID()))
            .andExpect(status().isUnauthorized)
        mvc.perform(post("/public-security-probe")).andExpect(status().isOk)
    }
}
