package cl.thereyesrecords.disquera.config;

import java.util.List;

import jakarta.servlet.DispatcherType;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.HttpMethod;
import org.springframework.security.config.Customizer;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.http.SessionCreationPolicy;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.oauth2.server.resource.authentication.JwtAuthenticationConverter;
import org.springframework.security.oauth2.server.resource.web.BearerTokenAuthenticationEntryPoint;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.security.web.csrf.CookieCsrfTokenRepository;
import org.springframework.security.web.csrf.XorCsrfTokenRequestAttributeHandler;
import org.springframework.web.cors.CorsConfiguration;
import org.springframework.web.cors.CorsConfigurationSource;
import org.springframework.web.cors.UrlBasedCorsConfigurationSource;

@Configuration
public class SecurityConfig {

    @Bean
    public SecurityFilterChain securityFilterChain(
            HttpSecurity http,
            JwtAuthenticationConverter jwtAuthenticationConverter,
            CookieCsrfTokenRepository csrfRepository) throws Exception {

        http
            .cors(Customizer.withDefaults())
            .sessionManagement(session -> session
                .sessionCreationPolicy(SessionCreationPolicy.STATELESS))
            .requestCache(cache -> cache.disable())

            // Los endpoints de autenticacion con cookies conservan CSRF.
            // Los recursos que solo autorizan mediante Bearer no lo requieren.
            .csrf(csrf -> csrf
                .csrfTokenRepository(csrfRepository)
                .csrfTokenRequestHandler(new XorCsrfTokenRequestAttributeHandler())
                .ignoringRequestMatchers(
                    "/api/v1/productos", "/api/v1/productos/**",
                    "/api/v1/admin/**",
                    "/api/v1/pedidos", "/api/v1/pedidos/**",
                    "/api/v1/webpay/**"
                ))

            .authorizeHttpRequests(auth -> auth
                .dispatcherTypeMatchers(DispatcherType.ERROR).permitAll()
                .requestMatchers("/error").permitAll()
                .requestMatchers("/swagger-ui/**", "/swagger-ui.html",
                    "/v3/api-docs", "/v3/api-docs/**").permitAll()
                .requestMatchers(HttpMethod.OPTIONS, "/api/v1/**").permitAll()
                .requestMatchers(HttpMethod.GET, "/api/v1/csrf").permitAll()
                .requestMatchers(HttpMethod.POST,
                    "/api/v1/usuarios/registro", "/api/v1/usuarios/login",
                    "/api/v1/usuarios/google", "/api/v1/usuarios/refresh",
                    "/api/v1/usuarios/logout").permitAll()

                .requestMatchers(HttpMethod.GET,
                    "/api/v1/admin/pedidos",
                    "/api/v1/admin/pedidos/*")
                    .hasAnyRole("ADMIN", "VENDEDOR")

                .requestMatchers(HttpMethod.GET,
                    "/api/v1/usuarios/sesion")
                    .hasAnyRole("ADMIN", "CLIENTE", "VENDEDOR")

                .requestMatchers("/api/v1/admin/**").hasRole("ADMIN")
                .requestMatchers(HttpMethod.POST,
                    "/api/v1/productos", "/api/v1/productos/**").hasRole("ADMIN")
                .requestMatchers(HttpMethod.PUT,
                    "/api/v1/productos", "/api/v1/productos/**").hasRole("ADMIN")
                .requestMatchers(HttpMethod.PATCH,
                    "/api/v1/productos", "/api/v1/productos/**").hasRole("ADMIN")
                .requestMatchers(HttpMethod.DELETE,
                    "/api/v1/productos", "/api/v1/productos/**").hasRole("ADMIN")
                .requestMatchers(HttpMethod.GET,
                    "/api/v1/productos", "/api/v1/productos/*").permitAll()

                // La simulacion de pagos queda restringida a administradores.
                .requestMatchers("/api/v1/webpay/simular-aprobacion").hasRole("ADMIN")
                // Pedidos y pagos requieren identidad autenticada.
                .requestMatchers("/api/v1/pedidos", "/api/v1/pedidos/**",
                    "/api/v1/webpay/**").hasAnyRole("ADMIN", "CLIENTE")
                .anyRequest().hasAnyRole("ADMIN", "CLIENTE"))

            .exceptionHandling(ex -> ex
                .authenticationEntryPoint(new BearerTokenAuthenticationEntryPoint()))
            .oauth2ResourceServer(oauth -> oauth
                .jwt(jwt -> jwt.jwtAuthenticationConverter(jwtAuthenticationConverter)))

            // El cierre de sesion lo administra AuthController.
            .logout(logout -> logout.disable())
            .httpBasic(basic -> basic.disable())
            .formLogin(form -> form.disable());

        return http.build();
    }

    @Bean
    public CookieCsrfTokenRepository csrfTokenRepository(
            @Value("${jwt.cookie.secure:false}") boolean cookieSecure) {
        CookieCsrfTokenRepository repository = new CookieCsrfTokenRepository();
        repository.setCookieCustomizer(cookie -> cookie
            .httpOnly(true)
            .secure(cookieSecure)
            .sameSite("Lax")
            .path("/"));
        return repository;
    }

    @Bean
    public CorsConfigurationSource corsConfigurationSource() {
        CorsConfiguration config = new CorsConfiguration();
        config.setAllowedOrigins(List.of(
            "http://localhost:5173", "http://127.0.0.1:5173",
            "http://localhost:5174", "http://127.0.0.1:5174"));
        config.setAllowedMethods(List.of(
            "GET", "POST", "PUT", "PATCH", "DELETE", "OPTIONS"));
        config.setAllowedHeaders(List.of(
            "Content-Type", "Authorization", "X-CSRF-TOKEN", "X-XSRF-TOKEN"));
        config.setAllowCredentials(true);
        UrlBasedCorsConfigurationSource source = new UrlBasedCorsConfigurationSource();
        source.registerCorsConfiguration("/api/v1/**", config);
        return source;
    }

    @Bean
    public PasswordEncoder passwordEncoder() {
        return new BCryptPasswordEncoder();
    }
}
