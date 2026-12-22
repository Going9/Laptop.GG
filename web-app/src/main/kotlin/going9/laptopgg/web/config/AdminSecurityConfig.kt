package going9.laptopgg.web.config

import org.springframework.beans.factory.annotation.Value
import org.springframework.context.annotation.Bean
import org.springframework.context.annotation.Configuration
import org.springframework.core.annotation.Order
import org.springframework.security.config.Customizer.withDefaults
import org.springframework.security.config.annotation.web.builders.HttpSecurity
import org.springframework.security.config.http.SessionCreationPolicy
import org.springframework.security.core.authority.SimpleGrantedAuthority
import org.springframework.security.core.userdetails.User
import org.springframework.security.core.userdetails.UserDetailsService
import org.springframework.security.oauth2.core.DefaultOAuth2AuthenticatedPrincipal
import org.springframework.security.oauth2.server.resource.introspection.BadOpaqueTokenException
import org.springframework.security.provisioning.InMemoryUserDetailsManager
import org.springframework.security.web.SecurityFilterChain
import java.security.MessageDigest

@Configuration
class AdminSecurityConfig {
    @Bean
    fun adminUsers(
        @Value("\${LAPTOPGG_ADMIN_USERNAME:laptopgg}") username: String,
        @Value("\${LAPTOPGG_ADMIN_PASSWORD_HASH:}") hash: String,
    ): UserDetailsService =
        InMemoryUserDetailsManager().apply {
            if (username.isNotBlank() && hash.isNotBlank()) {
                createUser(User.withUsername(username).password("{bcrypt}$hash").roles("ADMIN").build())
            }
        }

    @Bean
    @Order(1)
    fun adminApiSecurity(http: HttpSecurity, @Value("\${LAPTOPGG_ADMIN_API_TOKEN:}") configuredToken: String): SecurityFilterChain {
        val expected = configuredToken.takeIf { it.length >= 32 }?.toByteArray(Charsets.UTF_8)
        return http
            .securityMatcher("/api/admin/laptops", "/api/admin/laptops/**")
            .sessionManagement { it.sessionCreationPolicy(SessionCreationPolicy.STATELESS) }
            .csrf { it.disable() } // This chain accepts an explicit Authorization: Bearer header only.
            .authorizeHttpRequests { it.anyRequest().hasRole("ADMIN") }
            .oauth2ResourceServer { server ->
                server.opaqueToken { opaque ->
                    opaque.introspector { supplied ->
                        if (expected == null || !MessageDigest.isEqual(expected, supplied.toByteArray(Charsets.UTF_8))) {
                            throw BadOpaqueTokenException("Invalid admin token")
                        }
                        DefaultOAuth2AuthenticatedPrincipal(
                            "catalog-api", mapOf("sub" to "catalog-api"), listOf(SimpleGrantedAuthority("ROLE_ADMIN"))
                        )
                    }
                }
            }.build()
    }

    @Bean
    @Order(2)
    fun adminFormSecurity(http: HttpSecurity): SecurityFilterChain = http
        .securityMatcher("/admin/laptops", "/admin/laptops/**")
        .authorizeHttpRequests { it.anyRequest().hasRole("ADMIN") }
        .httpBasic(withDefaults())
        .csrf(withDefaults())
        .build()
}
