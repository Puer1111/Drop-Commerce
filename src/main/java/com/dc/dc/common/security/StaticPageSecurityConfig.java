package com.dc.dc.common.security;

import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.web.SecurityFilterChain;

@Configuration
public class StaticPageSecurityConfig {

    @Bean
    SecurityFilterChain applicationSecurityFilterChain(HttpSecurity http) throws Exception {
        http.csrf(csrf -> csrf.ignoringRequestMatchers(
                        "/auth/email-verifications/**"
                ))
                .authorizeHttpRequests(authorize -> authorize
                .requestMatchers(
                        "/",
                        "/index.html",
                        "/signup",
                        "/signup.html",
                        "/css/**",
                        "/js/**",
                        "/favicon.ico",
                        "/auth/email-verifications/**",
                        "/auth/members/id-availability"
                ).permitAll()
                .anyRequest().authenticated()
        );

        return http.build();
    }
}
