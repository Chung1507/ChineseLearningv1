package com.chineselearning.common;

import java.io.IOException;
import java.time.Instant;
import com.chineselearning.service.SystemSettings;
import org.springframework.security.oauth2.client.authentication.OAuth2AuthenticationToken;
import org.springframework.security.oauth2.client.web.DefaultOAuth2AuthorizationRequestResolver;
import org.springframework.security.oauth2.client.web.OAuth2AuthorizationRequestResolver;
import org.springframework.security.oauth2.core.endpoint.OAuth2AuthorizationRequest;
import org.springframework.security.oauth2.core.oidc.user.OidcUser;
import org.springframework.security.web.authentication.logout.SecurityContextLogoutHandler;

import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.context.annotation.Bean;
import org.springframework.security.config.oauth2.client.CommonOAuth2Provider;
import org.springframework.security.oauth2.client.oidc.userinfo.OidcUserService;
import org.springframework.security.oauth2.client.registration.ClientRegistrationRepository;
import org.springframework.security.oauth2.client.registration.InMemoryClientRegistrationRepository;
import org.springframework.security.oauth2.core.OAuth2AuthenticationException;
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

    private static final String ACCOUNT_LOCKED = "account_locked";

    @Bean
    @ConditionalOnProperty(name = {"app.google.client-id", "app.google.client-secret"})
    ClientRegistrationRepository googleRegistration(
            @Value("${app.google.client-id}") String clientId,
            @Value("${app.google.client-secret}") String clientSecret) {
        var google = CommonOAuth2Provider.GOOGLE.getBuilder("google").clientId(clientId).clientSecret(clientSecret).build();
        var reauth = CommonOAuth2Provider.GOOGLE.getBuilder("google-reauth").clientId(clientId).clientSecret(clientSecret)
            .redirectUri("{baseUrl}/login/oauth2/code/google").build();
        return new InMemoryClientRegistrationRepository(google, reauth);
    }

    @Bean
    SecurityFilterChain securityFilterChain(HttpSecurity http, Accounts accounts, SystemSettings settings,
                                             ObjectProvider<ClientRegistrationRepository> registrations) {
        var registration = registrations.getIfAvailable();
        if (registration != null) {
            var delegate = new OidcUserService();
            http.oauth2Login(login -> login.clientRegistrationRepository(registration)
                .authorizationEndpoint(endpoint -> endpoint.authorizationRequestResolver(resolver(registration)))
                .userInfoEndpoint(info -> info.oidcUserService(request -> {
                    var identity = delegate.loadUser(request);
                    boolean reauth = "google-reauth".equals(request.getClientRegistration().getRegistrationId());
                    var account = reauth ? accounts.find(identity, false).orElseThrow(() ->
                        new OAuth2AuthenticationException("reauth_account_missing")) : accounts.register(identity);
                    if (!"ACTIVE".equals(account.status())) throw new OAuth2AuthenticationException(ACCOUNT_LOCKED);
                    return new Accounts.SessionIdentity(identity, account);
                }))
                .successHandler((request, response, authentication) -> {
                    var token = (OAuth2AuthenticationToken) authentication;
                    if (!"google-reauth".equals(token.getAuthorizedClientRegistrationId())) {
                        accounts.current(false).ifPresent(account ->
                            settings.audit(account.id(), null, "LOGIN_SUCCEEDED", "{}"));
                        Reauthentication.clear(request.getSession(false));
                        response.sendRedirect("/");
                        return;
                    }
                    var identity = (OidcUser) token.getPrincipal();
                    boolean verified = accounts.current(false).map(account -> Reauthentication.complete(request.getSession(false),
                        account, identity.getIdToken().getAuthenticatedAt(), Instant.now())).orElse(false);
                    if (!verified) new SecurityContextLogoutHandler().logout(request, response, authentication);
                    response.sendRedirect("/history?reauth=" + (verified ? "verified" : "failed"));
                })
                .failureHandler((request, response, failure) -> {
                    var session = request.getSession(false);
                    boolean reauth = Reauthentication.started(session, Instant.now());
                    Reauthentication.clear(session);
                    if (failure instanceof OAuth2AuthenticationException oauthFailure
                            && ACCOUNT_LOCKED.equals(oauthFailure.getError().getErrorCode())) {
                        response.sendRedirect("/?login=" + ACCOUNT_LOCKED);
                        return;
                    }
                    response.sendRedirect(reauth ? "/history?reauth=failed" : "/?login=failed");
                }));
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
                .requestMatchers(HttpMethod.GET, SpaRoutes.PAGES).permitAll()
                .requestMatchers(HttpMethod.GET, "/index.html", "/assets/**").permitAll()
                .requestMatchers(HttpMethod.GET,
                    "/actuator/health", "/api/v1/session", "/api/v1/me", "/api/v1/levels", "/api/v1/settings",
                    "/oauth2/authorization/google", "/oauth2/authorization/google-reauth", "/login/oauth2/code/google",
                    "/api/v1/levels/{id}/lessons", "/api/v1/lessons/{id}",
                    "/api/v1/lessons/{id}/items").permitAll()
                .requestMatchers(HttpMethod.GET, "/api/v1/attempts/active", "/api/v1/attempts/{id}",
                    "/api/v1/attempts/{id}/questions/{questionId}", "/api/v1/attempts/{id}/result").permitAll()
                .requestMatchers(HttpMethod.PUT, "/api/v1/attempts/{id}/answers/{questionId}",
                    "/api/v1/attempts/{id}/progress", "/api/v1/attempts/{id}/questions/{questionId}/flag").permitAll()
                .requestMatchers(HttpMethod.POST, "/api/v1/attempts/preview", "/api/v1/attempts",
                    "/api/v1/attempts/{id}/answers/{questionId}/confirm",
                    "/api/v1/attempts/{id}/submit", "/api/v1/attempts/{id}/cancel",
                    "/api/v1/attempts/{id}/retry", "/api/v1/attempts/{id}/retry-wrong", "/api/v1/attempts/{id}/audio/{stimulusId}/play").permitAll()
                .requestMatchers(HttpMethod.GET, "/api/v1/attempts", "/api/v1/attempts/guest-active").authenticated()
                .requestMatchers(HttpMethod.POST, "/api/v1/attempts/{id}/claim").authenticated()
                .requestMatchers(HttpMethod.DELETE, "/api/v1/me").authenticated()
                .requestMatchers(HttpMethod.POST, "/api/v1/me/delete-reauth").authenticated()
                .requestMatchers("/api/v1/admin/**").access((authentication, context) ->
                    new AuthorizationDecision(accounts.current(false).map(user -> "ADMIN".equals(user.role())).orElse(false)))
                .anyRequest().denyAll())
            .build();
    }

    private OAuth2AuthorizationRequestResolver resolver(ClientRegistrationRepository registrations) {
        var delegate = new DefaultOAuth2AuthorizationRequestResolver(registrations, "/oauth2/authorization");
        return new OAuth2AuthorizationRequestResolver() {
            @Override
            public OAuth2AuthorizationRequest resolve(HttpServletRequest request) {
                return customize(request, delegate.resolve(request));
            }

            @Override
            public OAuth2AuthorizationRequest resolve(HttpServletRequest request, String registrationId) {
                return customize(request, delegate.resolve(request, registrationId));
            }

            private OAuth2AuthorizationRequest customize(HttpServletRequest request, OAuth2AuthorizationRequest authorization) {
                if (authorization == null || !"google-reauth".equals(authorization.getAttribute("registration_id"))) return authorization;
                if (!Reauthentication.started(request.getSession(false), Instant.now())) return null;
                return OAuth2AuthorizationRequest.from(authorization).additionalParameters(parameters -> {
                    parameters.put("prompt", "select_account");
                    parameters.put("max_age", 0);
                    parameters.put("claims", "{\"id_token\":{\"auth_time\":{\"essential\":true}}}");
                }).build();
            }
        };
    }
}
