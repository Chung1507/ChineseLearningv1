package com.chineselearning.common;

import java.io.IOException;
import java.util.List;

import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.context.annotation.Bean;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.config.oauth2.client.CommonOAuth2Provider;
import org.springframework.security.oauth2.client.oidc.userinfo.OidcUserService;
import org.springframework.security.oauth2.client.registration.ClientRegistrationRepository;
import org.springframework.security.oauth2.client.registration.InMemoryClientRegistrationRepository;
import org.springframework.security.oauth2.core.OAuth2AuthenticationException;
import org.springframework.security.oauth2.core.oidc.user.DefaultOidcUser;
import org.springframework.security.web.access.intercept.AuthorizationFilter;
import org.springframework.security.authorization.AuthorizationDecision;
import org.springframework.security.web.authentication.HttpStatusEntryPoint;
import org.springframework.http.HttpStatus;
import org.springframework.web.filter.OncePerRequestFilter;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.HttpMethod;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.web.cors.CorsConfiguration;

@Configuration(proxyBeanMethods = false)
class SecurityConfig {

    @Bean
    @ConditionalOnProperty(name = {"app.google.client-id", "app.google.client-secret"})
    ClientRegistrationRepository googleRegistration(
            @Value("${app.google.client-id}") String clientId,
            @Value("${app.google.client-secret}") String clientSecret) {
        return new InMemoryClientRegistrationRepository(CommonOAuth2Provider.GOOGLE.getBuilder("google")
            .clientId(clientId).clientSecret(clientSecret).build());
    }

    @Bean
    SecurityFilterChain securityFilterChain(HttpSecurity http, Accounts accounts,
                                             ObjectProvider<ClientRegistrationRepository> registrations) {
        var registration = registrations.getIfAvailable();
        if (registration != null) {
            var delegate = new OidcUserService();
            http.oauth2Login(login -> login.clientRegistrationRepository(registration)
                .userInfoEndpoint(info -> info.oidcUserService(request -> {
                    var identity = delegate.loadUser(request);
                    var account = accounts.register(identity);
                    if (!"ACTIVE".equals(account.status())) {
                        throw new OAuth2AuthenticationException("account_locked");
                    }
                    return new DefaultOidcUser(List.of(new SimpleGrantedAuthority("ROLE_" + account.role())),
                        identity.getIdToken(), identity.getUserInfo());
                }))
                .defaultSuccessUrl("/", true)
                .failureUrl("/?login=failed"));
        }
        return http
            .addFilterBefore(new OncePerRequestFilter() {
                @Override
                protected void doFilterInternal(HttpServletRequest request, HttpServletResponse response,
                                                FilterChain chain) throws ServletException, IOException {
                    accounts.invalidateLockedSession(request);
                    chain.doFilter(request, response);
                }
            }, AuthorizationFilter.class)
            .exceptionHandling(errors -> errors.authenticationEntryPoint(new HttpStatusEntryPoint(HttpStatus.UNAUTHORIZED)))
            .logout(logout -> logout.logoutUrl("/api/v1/logout")
                .logoutSuccessHandler((request, response, authentication) -> response.setStatus(204)))
            .cors(cors -> cors.configurationSource(request -> new CorsConfiguration()))
            .authorizeHttpRequests(requests -> requests
                .requestMatchers(HttpMethod.GET,
                    "/actuator/health", "/api/v1/session", "/api/v1/me", "/api/v1/levels",
                    "/oauth2/authorization/google", "/login/oauth2/code/google",
                    "/api/v1/levels/{id}/lessons", "/api/v1/lessons/{id}",
                    "/api/v1/lessons/{id}/items").permitAll()
                .requestMatchers(HttpMethod.GET, "/api/v1/attempts/active", "/api/v1/attempts/{id}",
                    "/api/v1/attempts/{id}/questions/{questionId}", "/api/v1/attempts/{id}/result").permitAll()
                .requestMatchers(HttpMethod.PUT, "/api/v1/attempts/{id}/answers/{questionId}",
                    "/api/v1/attempts/{id}/progress", "/api/v1/attempts/{id}/questions/{questionId}/flag").permitAll()
                .requestMatchers(HttpMethod.POST, "/api/v1/attempts/preview", "/api/v1/attempts",
                    "/api/v1/attempts/{id}/answers/{questionId}/confirm",
                    "/api/v1/attempts/{id}/submit", "/api/v1/attempts/{id}/cancel",
                    "/api/v1/attempts/{id}/retry", "/api/v1/attempts/{id}/audio/{stimulusId}/play").permitAll()
                .requestMatchers(HttpMethod.GET, "/api/v1/attempts", "/api/v1/attempts/guest-active").authenticated()
                .requestMatchers(HttpMethod.POST, "/api/v1/attempts/{id}/claim").authenticated()
                .requestMatchers("/api/v1/admin/**").access((authentication, context) ->
                    new AuthorizationDecision(accounts.current(false).map(user -> "ADMIN".equals(user.role())).orElse(false)))
                .anyRequest().denyAll())
            .build();
    }
}
