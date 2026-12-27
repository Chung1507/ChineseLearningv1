package com.chineselearning.controller;

import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import com.chineselearning.common.Reauthentication;
import com.chineselearning.service.AccountManagement;
import com.chineselearning.service.SystemSettings;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotNull;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.http.CacheControl;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.oauth2.client.OAuth2AuthorizedClientService;
import org.springframework.security.oauth2.client.registration.ClientRegistrationRepository;
import org.springframework.security.web.authentication.logout.SecurityContextLogoutHandler;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/v1")
class SystemController {
    private final AccountManagement management;
    private final SystemSettings settings;
    private final ObjectProvider<ClientRegistrationRepository> registrations;
    private final ObjectProvider<OAuth2AuthorizedClientService> oauthClients;

    SystemController(AccountManagement management, SystemSettings settings,
                     ObjectProvider<ClientRegistrationRepository> registrations,
                     ObjectProvider<OAuth2AuthorizedClientService> oauthClients) {
        this.management = management;
        this.settings = settings;
        this.registrations = registrations;
        this.oauthClients = oauthClients;
    }

    record Confirmation(String confirmation) {}
    record AccountAction(String action) {}
    record UpdateSettings(int revision, @NotNull @Valid SystemSettings.Policy policy) {}

    @GetMapping("/settings")
    SystemSettings.Snapshot publicSettings() { return settings.read(false); }

    @GetMapping("/admin/settings")
    SystemSettings.Snapshot settings() { return settings.read(false); }

    @PutMapping("/admin/settings")
    SystemSettings.Snapshot update(@Valid @RequestBody UpdateSettings input) {
        return management.configure(input.revision(), input.policy());
    }

    @GetMapping("/admin/settings/audit")
    List<AccountManagement.Audit> audit() { return management.settingsAudit(); }

    @GetMapping("/admin/users")
    ResponseEntity<AccountManagement.UserPage> users(@RequestParam(defaultValue = "") String q,
                                                       @RequestParam(defaultValue = "0") int page) {
        return ResponseEntity.ok().cacheControl(CacheControl.noStore()).body(management.users(q, page));
    }

    @PutMapping("/admin/users/{id}")
    AccountManagement.User action(@PathVariable UUID id, @RequestBody AccountAction input) {
        return management.action(id, input.action());
    }

    @GetMapping("/admin/logins")
    ResponseEntity<AccountManagement.LoginPage> logins(@RequestParam(defaultValue = "") String q,
                                                        @RequestParam(defaultValue = "0") int page) {
        return ResponseEntity.ok().cacheControl(CacheControl.noStore()).body(management.logins(q, page));
    }

    @PostMapping("/me/delete-reauth")
    Map<String, String> reauth(HttpServletRequest request) {
        var account = management.requireUser(false);
        if (registrations.getIfAvailable() == null) throw AccountManagement.problem(HttpStatus.SERVICE_UNAVAILABLE,
            "REAUTH_UNAVAILABLE", "Google OIDC chưa được cấu hình.");
        Reauthentication.start(request.getSession(true), account, Instant.now());
        return Map.of("authorizationUrl", "/oauth2/authorization/google-reauth");
    }

    @DeleteMapping("/me")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    void deleteAccount(@RequestBody Confirmation input, HttpServletRequest request, HttpServletResponse response) {
        var authentication = SecurityContextHolder.getContext().getAuthentication();
        management.deleteAccount(request.getSession(false), input.confirmation());
        var clients = oauthClients.getIfAvailable();
        if (clients != null) {
            clients.removeAuthorizedClient("google", authentication.getName());
            clients.removeAuthorizedClient("google-reauth", authentication.getName());
        }
        new SecurityContextLogoutHandler().logout(request, response, authentication);
    }
}
