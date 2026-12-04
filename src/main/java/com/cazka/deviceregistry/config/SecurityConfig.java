package com.cazka.deviceregistry.config;

import com.cazka.deviceregistry.common.response.ApiErrorResponse;
import jakarta.servlet.http.HttpServletResponse;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.time.Clock;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.web.servlet.FilterRegistrationBean;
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

    @Autowired private JwtAuthenticationFilter jwtAuthenticationFilter;
    @Autowired private ObjectMapper objectMapper;
    @Autowired private Clock clock;

    @Bean
    public FilterRegistrationBean<JwtAuthenticationFilter> jwtFilterRegistration(
            JwtAuthenticationFilter filter) {
        FilterRegistrationBean<JwtAuthenticationFilter> registration =
                new FilterRegistrationBean<>(filter);
        registration.setEnabled(false);
        return registration;
    }

    @Bean
    public SecurityFilterChain securityFilterChain(HttpSecurity http) {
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
                        ex.authenticationEntryPoint((_, response, _) ->
                                        writeJsonError(
                                                response,
                                                HttpStatus.UNAUTHORIZED,
                                                "ERR_UNAUTHORIZED",
                                                "Token autentikasi tidak valid atau tidak ditemukan"))
                                .accessDeniedHandler((_, response, _) ->
                                        writeJsonError(
                                                response,
                                                HttpStatus.FORBIDDEN,
                                                "ERR_FORBIDDEN_ROLE",
                                                "Anda tidak memiliki izin untuk mengakses resource ini")))
                .addFilterBefore(
                        jwtAuthenticationFilter, UsernamePasswordAuthenticationFilter.class)
                .build();
    }

    private void writeJsonError(
            HttpServletResponse response, HttpStatus status, String errorCode, String message)
            throws IOException {
        response.setStatus(status.value());
        response.setContentType(MediaType.APPLICATION_JSON_VALUE);
        response.setCharacterEncoding(StandardCharsets.UTF_8.name());
        ApiErrorResponse body = ApiErrorResponse.of(errorCode, message, clock.instant());
        response.getWriter().write(objectMapper.writeValueAsString(body));
    }
}
