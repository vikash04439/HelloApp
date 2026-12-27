package com.learn.rest.hellogui.config;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.annotation.web.configuration.EnableWebSecurity;
import org.springframework.security.core.userdetails.User;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.security.core.userdetails.UserDetailsService;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.provisioning.InMemoryUserDetailsManager;
import org.springframework.security.web.SecurityFilterChain;

/**
 * Spring Security configuration for the GUI microservice.
 *
 * Public (no auth): landing page, system dashboard/JSON and static assets.
 * Authenticated: the Employee Management page and every proxied Employee API
 * path. The browser is prompted for Basic-Auth credentials when it first hits a
 * protected path; those credentials are then reused by the client-side fetch()
 * calls and forwarded by {@code ApiProxyController} to the Employee API.
 *
 * The configured user must match the Employee API user so the forwarded
 * credentials authorize the downstream call.
 */
@Configuration
@EnableWebSecurity
public class SecurityConfig {

    @Value("${spring.security.user.name}")
    private String username;

    @Value("${spring.security.user.password}")
    private String password;

    @Bean
    public UserDetailsService userDetailsService() {
        UserDetails user = User.builder()
                .username(username)
                .password(passwordEncoder().encode(password))
                .roles("ADMIN", "USER")
                .build();
        return new InMemoryUserDetailsManager(user);
    }

    @Bean
    public PasswordEncoder passwordEncoder() {
        return new BCryptPasswordEncoder();
    }

    @Bean
    public SecurityFilterChain securityFilterChain(HttpSecurity http) throws Exception {
        http
                .authorizeHttpRequests(authz -> authz
                        // Public landing page, system dashboard/JSON and static resources.
                        .requestMatchers("/", "/dashboard", "/welcome",
                                "/css/**", "/js/**", "/images/**", "/favicon.ico").permitAll()
                        // Health + liveness/readiness probes are public (orchestrator healthchecks);
                        // /actuator/prometheus stays behind Basic auth.
                        .requestMatchers("/actuator/health", "/actuator/health/**").permitAll()
                        // Employee UI page + all proxied Employee API paths require authentication.
                        .anyRequest().authenticated()
                )
                .httpBasic(basic -> {})
                .csrf(csrf -> csrf.disable());

        return http.build();
    }
}
