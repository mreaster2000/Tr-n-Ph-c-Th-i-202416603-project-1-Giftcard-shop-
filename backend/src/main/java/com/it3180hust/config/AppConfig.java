package com.it3180hust.config;

import java.util.Arrays;
import java.util.Collections;
import java.util.List;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.HttpMethod;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.annotation.web.configuration.EnableWebSecurity;
import org.springframework.security.config.http.SessionCreationPolicy;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.security.web.authentication.www.BasicAuthenticationFilter;
import org.springframework.web.cors.CorsConfiguration;
import org.springframework.web.cors.CorsConfigurationSource;
import org.springframework.web.cors.UrlBasedCorsConfigurationSource;

import jakarta.servlet.http.HttpServletResponse;

@Configuration
@EnableWebSecurity 
public class AppConfig{

    private final JwtProvider jwtProvider;

    /**
     * Comma separated list of allowed frontend origins (patterns allowed),
     * configured via app.cors.allowed-origins / env CORS_ALLOWED_ORIGINS.
     * "null" is the Origin browsers send for pages opened via file://.
     */
    @Value("${app.cors.allowed-origins:http://localhost:*,http://127.0.0.1:*,null}")
    private String allowedOrigins;

    public AppConfig(JwtProvider jwtProvider) {
        this.jwtProvider = jwtProvider;
    }

    @Bean
    public SecurityFilterChain securityFilterChain(HttpSecurity http) throws Exception{
        http
            // configure CORS
            .cors(cors -> cors.configurationSource(corsConfigurationSource()))

            // Disable CSRF for stateless APIs
            .csrf(csrf -> csrf.disable())

            // Allow the H2 console (demo profile) to render inside its own frames
            .headers(headers -> headers.frameOptions(frame -> frame.sameOrigin()))

            // Set stateless session policy
            .sessionManagement(session -> session.sessionCreationPolicy(SessionCreationPolicy.STATELESS))

            // Return JSON 401/403 instead of empty 403 responses
            .exceptionHandling(ex -> ex
                .authenticationEntryPoint((req, res, e) ->
                    writeError(res, HttpServletResponse.SC_UNAUTHORIZED, "Unauthorized", "Login required"))
                .accessDeniedHandler((req, res, e) ->
                    writeError(res, HttpServletResponse.SC_FORBIDDEN, "Forbidden", "You do not have permission"))
            )

            // Endpoint permissions
            .authorizeHttpRequests(auth -> auth
                // Allow CORS preflight requests
                .requestMatchers(HttpMethod.OPTIONS, "/**").permitAll()
                // Public auth endpoints
                .requestMatchers("/auth/**").permitAll()
                // API docs (Swagger UI) and demo database console
                .requestMatchers("/swagger-ui/**", "/swagger-ui.html", "/v3/api-docs/**", "/h2-console/**").permitAll()
                // Admin endpoints (requires ROLE_ADMIN)
                .requestMatchers("/api/admin/**").hasRole("ADMIN")

                // Public read-only endpoints
                .requestMatchers(HttpMethod.GET, "/api/products/**").permitAll()
                .requestMatchers(HttpMethod.GET, "/api/reviews/product/**").permitAll()
                .requestMatchers(HttpMethod.GET, "/api/ratings/product/**").permitAll()
                .requestMatchers(HttpMethod.GET, "/api/coupons/active").permitAll()
                .requestMatchers(HttpMethod.POST, "/api/coupons/validate").permitAll()

                // Logged in Users endpoints
                .requestMatchers("/api/cart/**", "/api/cart_items/**").authenticated()
                .requestMatchers("/api/orders/**").authenticated()
                .requestMatchers("/api/users/**").authenticated()
                .requestMatchers("/api/wallet/**", "/api/wishlist/**").authenticated()
                .requestMatchers(HttpMethod.POST, "/api/ratings/**", "/api/reviews/**").authenticated()
                // Payment (callbacks are verified by signature, not by JWT)
                .requestMatchers(HttpMethod.GET, "/api/payment/vnpay-callback", "/api/payment/mock-callback").permitAll()
                .requestMatchers("/api/payment/**").authenticated()
                // Any other API route requires authentication; non-API permitted
                .requestMatchers("/api/**").authenticated()
                .anyRequest().permitAll()
            );

        http.addFilterBefore(new JwtValidator(jwtProvider.getKey()), BasicAuthenticationFilter.class);
        return http.build();
    }

    private static void writeError(HttpServletResponse res, int status, String error, String message)
            throws java.io.IOException {
        res.setStatus(status);
        res.setContentType("application/json;charset=UTF-8");
        res.getWriter().write("{\"error\":\"" + error + "\",\"message\":\"" + message + "\"}");
    }

    @Bean 
    public CorsConfigurationSource corsConfigurationSource(){
        List<String> origins = Arrays.stream(allowedOrigins.split(","))
                .map(String::trim)
                .filter(s -> !s.isEmpty())
                .toList();

        CorsConfiguration cfg = new CorsConfiguration();
        cfg.setAllowedOriginPatterns(origins);
        cfg.setAllowedMethods(List.of("GET", "POST", "PUT", "PATCH", "DELETE", "OPTIONS"));
        cfg.setAllowedHeaders(Collections.singletonList("*"));
        cfg.setExposedHeaders(Collections.singletonList("Authorization"));
        cfg.setAllowCredentials(true);
        cfg.setMaxAge(3600L);
        
        UrlBasedCorsConfigurationSource source = new UrlBasedCorsConfigurationSource();
        source.registerCorsConfiguration("/**", cfg);
        return source;
    }

    @Bean 
    public PasswordEncoder passwordEncoder(){
        return new BCryptPasswordEncoder();
    }
}