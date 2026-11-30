
package com.duocuc.tickets_app.config;

import jakarta.servlet.DispatcherType;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.security.authorization.AuthorizationDecision;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.annotation.web.configuration.EnableWebSecurity;
import org.springframework.security.config.http.SessionCreationPolicy;
import org.springframework.security.oauth2.server.resource.authentication.JwtAuthenticationToken;
import org.springframework.security.web.SecurityFilterChain;

import static org.springframework.security.config.Customizer.withDefaults;

@Configuration
@EnableWebSecurity
public class SecurityConfig {

    @Value("${app.security.allowed-user-id}")
    private String allowedUserId;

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

                        .requestMatchers("/api/tickets/**")
                        .access((authentication, context) -> {

                            if (!(authentication.get()
                                    instanceof JwtAuthenticationToken jwt)) {
                                return new AuthorizationDecision(false);
                            }

                            boolean validScope = jwt.getAuthorities()
                                    .stream()
                                    .anyMatch(authority ->
                                            authority.getAuthority()
                                                    .equals("SCOPE_Tickets.Access"));

                            boolean validUser = allowedUserId.equals(
                                    jwt.getToken().getClaimAsString("oid"));

                            boolean validClient = allowedClientId.equals(
                                    jwt.getToken().getClaimAsString("azp"));

                            boolean validPolicy = allowedPolicy.equalsIgnoreCase(
                                    jwt.getToken().getClaimAsString("tfp"));

                            return new AuthorizationDecision(
                                    validScope
                                    && validUser
                                    && validClient
                                    && validPolicy);
                        })

                        .anyRequest().denyAll())

                .oauth2ResourceServer(oauth2 ->
                        oauth2.jwt(withDefaults()))

                .build();
    }
}
