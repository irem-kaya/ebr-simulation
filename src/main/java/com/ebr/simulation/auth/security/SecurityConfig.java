package com.ebr.simulation.auth.security;

import com.ebr.simulation.auth.config.JwtProperties;
import java.util.List;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.HttpMethod;
import org.springframework.security.config.Customizer;
import org.springframework.security.config.annotation.method.configuration.EnableMethodSecurity;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.http.SessionCreationPolicy;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.security.web.authentication.UsernamePasswordAuthenticationFilter;
import org.springframework.web.cors.CorsConfiguration;
import org.springframework.web.cors.CorsConfigurationSource;
import org.springframework.web.cors.UrlBasedCorsConfigurationSource;

@Configuration
@EnableMethodSecurity
@EnableConfigurationProperties(JwtProperties.class)
public class SecurityConfig {

    private final JwtAuthenticationFilter jwtAuthenticationFilter;

    public SecurityConfig(JwtAuthenticationFilter jwtAuthenticationFilter) {
        this.jwtAuthenticationFilter = jwtAuthenticationFilter;
    }

    @Bean
    public SecurityFilterChain securityFilterChain(HttpSecurity http) throws Exception {
        http
                .csrf(csrf -> csrf.disable())
                .cors(Customizer.withDefaults())
                .sessionManagement(session -> session.sessionCreationPolicy(SessionCreationPolicy.STATELESS))
                .authorizeHttpRequests(auth -> auth
                        .requestMatchers("/api/auth/login").permitAll()
                        .requestMatchers("/v3/api-docs/**", "/swagger-ui/**", "/swagger-ui.html").permitAll()
                        .requestMatchers(HttpMethod.POST, "/api/recipes/*/approve").hasRole("QA")
                        .requestMatchers(HttpMethod.POST, "/api/recipes").hasAnyRole("SUPERVISOR", "QA")
                        .requestMatchers(HttpMethod.PUT, "/api/recipes/**").hasAnyRole("SUPERVISOR", "QA")
                        .requestMatchers(HttpMethod.GET, "/api/recipes/**").hasAnyRole("OPERATOR", "SUPERVISOR", "QA")
                        // Phase 2: batch execution. QA reviews but does not execute.
                        .requestMatchers(HttpMethod.POST, "/api/batches").hasRole("SUPERVISOR")
                        .requestMatchers(HttpMethod.POST, "/api/batches/*/steps/**").hasAnyRole("OPERATOR", "SUPERVISOR")
                        .requestMatchers(HttpMethod.GET, "/api/batches/**").hasAnyRole("OPERATOR", "SUPERVISOR", "QA")
                        .requestMatchers(HttpMethod.POST, "/api/batches/*/deviations/*/close").hasRole("QA")
                        // Phase 4: signatures. The meaning-to-role rule is enforced in SignatureService.
                        .requestMatchers(HttpMethod.POST, "/api/batches/*/signatures", "/api/batches/*/deviations/*/signatures").hasAnyRole("OPERATOR", "SUPERVISOR", "QA")
                        // Phase 5: release and reject are QA only.
                        .requestMatchers(HttpMethod.POST, "/api/batches/*/release", "/api/batches/*/reject").hasRole("QA")
                        .anyRequest().authenticated()
                )
                .addFilterBefore(jwtAuthenticationFilter, UsernamePasswordAuthenticationFilter.class);
        return http.build();
    }

    @Bean
    public PasswordEncoder passwordEncoder() {
        return new BCryptPasswordEncoder();
    }

    @Bean
    public CorsConfigurationSource corsConfigurationSource() {
        CorsConfiguration configuration = new CorsConfiguration();
        configuration.setAllowedOrigins(List.of("http://localhost:5173"));
        configuration.setAllowedMethods(List.of("GET", "POST", "PUT", "PATCH", "DELETE", "OPTIONS"));
        configuration.setAllowedHeaders(List.of("*"));
        configuration.setAllowCredentials(true);
        UrlBasedCorsConfigurationSource source = new UrlBasedCorsConfigurationSource();
        source.registerCorsConfiguration("/**", configuration);
        return source;
    }
}
