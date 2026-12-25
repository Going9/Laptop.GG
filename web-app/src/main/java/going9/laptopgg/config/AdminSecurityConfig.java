package going9.laptopgg.config;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.core.annotation.Order;
import org.springframework.security.config.Customizer;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.http.SessionCreationPolicy;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.userdetails.User;
import org.springframework.security.core.userdetails.UserDetailsService;
import org.springframework.security.oauth2.core.DefaultOAuth2AuthenticatedPrincipal;
import org.springframework.security.oauth2.server.resource.introspection.BadOpaqueTokenException;
import org.springframework.security.provisioning.InMemoryUserDetailsManager;
import org.springframework.security.web.SecurityFilterChain;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.util.List;
import java.util.Map;

@Configuration
public class AdminSecurityConfig {
    @Bean
    public UserDetailsService adminUsers(
            @Value("${LAPTOPGG_ADMIN_USERNAME:laptopgg}") String username,
            @Value("${LAPTOPGG_ADMIN_PASSWORD_HASH:}") String hash) {
        InMemoryUserDetailsManager manager = new InMemoryUserDetailsManager();
        if (!username.isBlank() && !hash.isBlank()) {
            manager.createUser(User.withUsername(username)
                    .password("{bcrypt}" + hash)
                    .roles("ADMIN")
                    .build());
        }
        return manager;
    }

    @Bean
    @Order(0)
    public SecurityFilterChain publicEventSecurity(HttpSecurity http) {
        return http
                .securityMatcher("/api/events")
                .sessionManagement(session -> session.sessionCreationPolicy(SessionCreationPolicy.STATELESS))
                .csrf(csrf -> csrf.disable()) // Public sendBeacon endpoint receives no cookies or credentials.
                .authorizeHttpRequests(auth -> auth.anyRequest().permitAll())
                .build();
    }

    @Bean
    @Order(1)
    public SecurityFilterChain adminApiSecurity(
            HttpSecurity http,
            @Value("${LAPTOPGG_ADMIN_API_TOKEN:}") String configuredToken) {
        byte[] expected = configuredToken.length() >= 32
                ? configuredToken.getBytes(StandardCharsets.UTF_8)
                : null;
        return http
                .securityMatcher("/api/admin/laptops", "/api/admin/laptops/**")
                .sessionManagement(session -> session.sessionCreationPolicy(SessionCreationPolicy.STATELESS))
                .csrf(csrf -> csrf.disable()) // This chain accepts an explicit Authorization: Bearer header only.
                .authorizeHttpRequests(auth -> auth.anyRequest().hasRole("ADMIN"))
                .oauth2ResourceServer(server -> server.opaqueToken(opaque -> opaque.introspector(supplied -> {
                    if (expected == null || !MessageDigest.isEqual(expected, supplied.getBytes(StandardCharsets.UTF_8))) {
                        throw new BadOpaqueTokenException("Invalid admin token");
                    }
                    return new DefaultOAuth2AuthenticatedPrincipal(
                            "catalog-api",
                            Map.of("sub", "catalog-api"),
                            List.of(new SimpleGrantedAuthority("ROLE_ADMIN")));
                })))
                .build();
    }

    @Bean
    @Order(2)
    public SecurityFilterChain adminFormSecurity(HttpSecurity http) {
        return http
                .securityMatcher("/admin", "/admin/**")
                .authorizeHttpRequests(auth -> auth.anyRequest().hasRole("ADMIN"))
                .httpBasic(Customizer.withDefaults())
                .csrf(Customizer.withDefaults())
                .build();
    }
}
