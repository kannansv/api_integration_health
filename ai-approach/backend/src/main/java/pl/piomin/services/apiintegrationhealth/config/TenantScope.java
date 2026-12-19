package pl.piomin.services.apiintegrationhealth.config;

import org.springframework.security.core.Authentication;
import org.springframework.security.oauth2.server.resource.authentication.JwtAuthenticationToken;

import java.util.List;
import java.util.Set;

public record TenantScope(Set<String> tenantIds, boolean allTenants, boolean editor) {
    public TenantScope {
        tenantIds = Set.copyOf(tenantIds);
    }

    public static TenantScope from(Authentication authentication) {
        boolean editor = authentication.getAuthorities().stream().anyMatch(authority ->
                authority.getAuthority().equals("ROLE_health-editor")
                        || authority.getAuthority().equals("ROLE_health-admin"));
        boolean allTenants = authentication.getAuthorities().stream().anyMatch(authority ->
                authority.getAuthority().equals("ROLE_health-admin"));
        List<String> tenants = authentication instanceof JwtAuthenticationToken jwtAuthentication
                ? jwtAuthentication.getToken().getClaimAsStringList("tenant_ids") : List.of();
        return new TenantScope(tenants == null ? Set.of() : Set.copyOf(tenants), allTenants, editor);
    }

    public boolean permits(String tenantId) {
        return allTenants || tenantIds.contains(tenantId);
    }

    public String queryParameter() {
        return allTenants ? "*" : String.join(",", tenantIds);
    }
}
