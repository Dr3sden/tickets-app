package com.duocuc.tickets_app.config;

import jakarta.servlet.DispatcherType;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.HttpMethod;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.annotation.web.configuration.EnableWebSecurity;
import org.springframework.security.config.http.SessionCreationPolicy;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.oauth2.server.resource.authentication.JwtAuthenticationToken;
import org.springframework.security.web.SecurityFilterChain;

import java.util.List;

@Configuration
@EnableWebSecurity
public class SecurityConfig {

    @Value("${app.security.admin-user-id}")
    private String adminUserId;

    @Value("${app.security.reader-user-id}")
    private String readerUserId;

    @Value("${app.security.allowed-client-id}")
    private String allowedClientId;

    @Value("${app.security.allowed-policy}")
    private String allowedPolicy;

    @Bean
    public SecurityFilterChain securityFilterChain(HttpSecurity http)
            throws Exception {

        return http
                .csrf(csrf -> csrf.disable())

                .sessionManagement(session -> session
                        .sessionCreationPolicy(
                                SessionCreationPolicy.STATELESS))

                .authorizeHttpRequests(auth -> auth

                        .dispatcherTypeMatchers(DispatcherType.ERROR)
                        .permitAll()

                        .requestMatchers(HttpMethod.GET,
                                "/api/tickets/descargar",
                                "/api/tickets/descargar/usuario",
                                "/api/tickets/descargar/evento")
                        .hasRole("LECTOR")

                        .requestMatchers(HttpMethod.POST,
                                "/api/tickets/generar",
                                "/api/tickets/subir",
                                "/api/tickets/procesar")
                        .hasRole("ADMIN")

                        .requestMatchers(HttpMethod.PUT,
                                "/api/tickets/modificar")
                        .hasRole("ADMIN")

                        .requestMatchers(HttpMethod.DELETE,
                                "/api/tickets/eliminar")
                        .hasRole("ADMIN")

                        .requestMatchers(HttpMethod.GET,
                                "/api/tickets/historial",
                                "/api/tickets/estadisticas")
                        .hasRole("ADMIN")

                        .anyRequest().denyAll())

                .oauth2ResourceServer(oauth2 -> oauth2
                        .jwt(jwt -> jwt.jwtAuthenticationConverter(token -> {

                            String oid = token.getClaimAsString("oid");
                            String azp = token.getClaimAsString("azp");
                            String tfp = token.getClaimAsString("tfp");
                            String scope = token.getClaimAsString("scp");

                            boolean validScope = scope != null
                                    && List.of(scope.split("\\s+"))
                                    .contains("Tickets.Access");

                            boolean validClient = allowedClientId.equals(azp);

                            boolean validPolicy = allowedPolicy
                                    .equalsIgnoreCase(tfp);

                            if (!validScope || !validClient || !validPolicy) {
                                return new JwtAuthenticationToken(
                                        token, List.of());
                            }

                            if (adminUserId.equals(oid)) {
                                return new JwtAuthenticationToken(
                                        token,
                                        List.of(new SimpleGrantedAuthority(
                                                "ROLE_ADMIN")));
                            }

                            if (readerUserId.equals(oid)) {
                                return new JwtAuthenticationToken(
                                        token,
                                        List.of(new SimpleGrantedAuthority(
                                                "ROLE_LECTOR")));
                            }

                            return new JwtAuthenticationToken(
                                    token, List.of());
                        })))

                .build();
    }
}
