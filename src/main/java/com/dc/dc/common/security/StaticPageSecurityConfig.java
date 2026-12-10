package com.dc.dc.common.security;

import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.HttpStatus;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.http.SessionCreationPolicy;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.oauth2.jwt.JwtDecoder;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.security.web.authentication.HttpStatusEntryPoint;
import org.springframework.security.web.authentication.UsernamePasswordAuthenticationFilter;

@Configuration
public class StaticPageSecurityConfig {

    @Bean
    PasswordEncoder passwordEncoder() {
        return new BCryptPasswordEncoder();
    }

    @Bean
    SecurityFilterChain applicationSecurityFilterChain(
            HttpSecurity http,
            JwtDecoder jwtDecoder,
            JwtTokenRevocationService jwtTokenRevocationService
    ) throws Exception {
        http.csrf(csrf -> csrf.disable())
                .sessionManagement(session -> session.sessionCreationPolicy(SessionCreationPolicy.STATELESS))
                .authorizeHttpRequests(authorize -> authorize
                .requestMatchers("/auth/admin/**").hasRole("ADMIN")
                .requestMatchers("/auth/members/profile").authenticated()
                .requestMatchers(
                        "/",
                        "/index.html",
                        "/signup",
                        "/signup.html",
                        "/login",
                        "/login.html",
                        "/css/**",
                        "/js/**",
                        "/favicon.ico",
                        "/auth/email-verifications/**",
                        "/auth/kakao/**",
                        "/auth/members/**"
                ).permitAll()
                .anyRequest().authenticated()
                )
                .exceptionHandling(exception -> exception
                        .authenticationEntryPoint(new HttpStatusEntryPoint(HttpStatus.UNAUTHORIZED)))
                .addFilterBefore(
                        new JwtAuthenticationFilter(jwtDecoder, jwtTokenRevocationService),
                        UsernamePasswordAuthenticationFilter.class
                );

        return http.build();
    }
}
