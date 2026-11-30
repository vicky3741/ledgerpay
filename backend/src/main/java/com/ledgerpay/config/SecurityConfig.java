package com.ledgerpay.config;

import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.security.config.Customizer;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.web.SecurityFilterChain;

@Configuration
public class SecurityConfig {

    @Bean
    public SecurityFilterChain securityFilterChain(HttpSecurity http) throws Exception {
        http
                .csrf(csrf -> csrf.disable())                  // we use tokens, not cookies
                .authorizeHttpRequests(auth -> auth
                        .requestMatchers(
                                "/api/v1/ping",
                                "/actuator/health",
                                "/swagger-ui.html",      // Swagger page (redirects to the one below)
                                "/swagger-ui/**",        // the page's HTML/JS/CSS files
                                "/v3/api-docs/**",       // the raw OpenAPI JSON
                                "/api/v1/demo/**",       // test endpoints (removed later)
                                "/error"                 // Spring's error page, so real errors aren't hidden as 401
                        ).permitAll()
                        .anyRequest().authenticated()    // everything else needs login (keep LAST)
                )
                .httpBasic(Customizer.withDefaults());         // keep Basic Auth for now
        return http.build();
    }
}