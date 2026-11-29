package com.cazka.deviceregistry.config;

import com.cazka.deviceregistry.common.response.ApiErrorResponse;
import java.nio.charset.StandardCharsets;
import java.time.Clock;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.HttpMethod;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.annotation.web.configuration.EnableWebSecurity;
import org.springframework.security.config.annotation.web.configurers.AbstractHttpConfigurer;
import org.springframework.security.config.http.SessionCreationPolicy;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.security.web.authentication.UsernamePasswordAuthenticationFilter;
import tools.jackson.databind.ObjectMapper;

@Configuration
@EnableWebSecurity
public class SecurityConfig {

    @Bean
    public SecurityFilterChain securityFilterChain(
            HttpSecurity http, RsaJwtVerifier jwtVerifier, ObjectMapper objectMapper, Clock clock) {
        JwtAuthenticationFilter jwtFilter =
                new JwtAuthenticationFilter(jwtVerifier, objectMapper, clock);

        return http.csrf(AbstractHttpConfigurer::disable)
                .sessionManagement(
                        session -> session.sessionCreationPolicy(SessionCreationPolicy.STATELESS))
                .httpBasic(AbstractHttpConfigurer::disable)
                .formLogin(AbstractHttpConfigurer::disable)
                .authorizeHttpRequests(auth ->
                        auth.requestMatchers("/actuator/health/**", "/actuator/info")
                                .permitAll()
                                .requestMatchers("/internal/v1/**")
                                .permitAll()
                                .requestMatchers(HttpMethod.POST, "/api/v1/stations")
                                .hasRole("OWNER")
                                .requestMatchers(HttpMethod.PATCH, "/api/v1/stations/*")
                                .hasRole("OWNER")
                                .requestMatchers(HttpMethod.GET, "/api/v1/registry/audit-logs")
                                .hasRole("OWNER")
                                .requestMatchers("/api/v1/**")
                                .hasAnyRole("OWNER", "OPERATOR")
                                .anyRequest()
                                .authenticated())
                .exceptionHandling(ex ->
                        ex.authenticationEntryPoint(
                                        (_, response, _) -> {
                                            response.setStatus(HttpStatus.UNAUTHORIZED.value());
                                            response.setContentType(
                                                    MediaType.APPLICATION_JSON_VALUE);
                                            response.setCharacterEncoding(
                                                    StandardCharsets.UTF_8.name());
                                            ApiErrorResponse body =
                                                    ApiErrorResponse.of(
                                                            "ERR_UNAUTHORIZED",
                                                            "Token autentikasi tidak valid atau tidak ditemukan",
                                                            clock.instant());
                                            response.getWriter()
                                                    .write(objectMapper.writeValueAsString(body));
                                        })
                                .accessDeniedHandler((_, response, _) -> {
                                    response.setStatus(HttpStatus.FORBIDDEN.value());
                                    response.setContentType(MediaType.APPLICATION_JSON_VALUE);
                                    response.setCharacterEncoding(StandardCharsets.UTF_8.name());
                                    ApiErrorResponse body =
                                            ApiErrorResponse.of(
                                                    "ERR_FORBIDDEN_ROLE",
                                                    "Anda tidak memiliki izin untuk mengakses resource ini",
                                                    clock.instant());
                                    response.getWriter()
                                            .write(objectMapper.writeValueAsString(body));
                                }))
                .addFilterBefore(jwtFilter, UsernamePasswordAuthenticationFilter.class)
                .build();
    }
}
