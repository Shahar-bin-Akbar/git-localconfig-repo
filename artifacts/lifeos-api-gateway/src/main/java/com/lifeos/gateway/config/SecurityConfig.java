package com.lifeos.gateway.config;

import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.security.config.annotation.web.reactive.EnableWebFluxSecurity;
import org.springframework.security.config.web.server.ServerHttpSecurity;
import org.springframework.security.web.server.SecurityWebFilterChain;

/**
 * Reactive security configuration (SecurityWebFilterChain, not SecurityFilterChain).
 *
 * <p>/auth/** is fully public — the JwtAuthenticationFilter handles protection for
 * all other paths before requests reach downstream services.
 */
@Configuration
@EnableWebFluxSecurity
public class SecurityConfig {

    @Bean
    public SecurityWebFilterChain springSecurityFilterChain(ServerHttpSecurity http) {
        return http
                // CSRF irrelevant for a stateless gateway
                .csrf(ServerHttpSecurity.CsrfSpec::disable)
                // No form-login or HTTP-basic — token-only
                .formLogin(ServerHttpSecurity.FormLoginSpec::disable)
                .httpBasic(ServerHttpSecurity.HttpBasicSpec::disable)
                // /auth/** and health are public.
                // All other paths are guarded by JwtAuthenticationFilter (GlobalFilter,
                // HIGHEST_PRECEDENCE+1), which short-circuits with 401 before the request
                // reaches any downstream service. Spring Security stays passive here so
                // that the reactive security context does not need to be populated — the
                // gateway's trust contract is enforced entirely at the filter layer.
                // If a Spring Security authz boundary is required in future (e.g. method
                // security on internal endpoints), replace anyExchange().permitAll() with
                // anyExchange().authenticated() and have JwtAuthenticationFilter populate
                // ReactiveSecurityContextHolder before calling chain.filter().
                .authorizeExchange(exchanges -> exchanges
                        .pathMatchers("/auth/**").permitAll()
                        .pathMatchers("/actuator/health").permitAll()
                        .pathMatchers("/fallback").permitAll()
                        .anyExchange().permitAll()   // JWT GlobalFilter enforces auth
                )
                .build();
    }
}
