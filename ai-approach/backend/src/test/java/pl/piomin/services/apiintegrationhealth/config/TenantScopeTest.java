package pl.piomin.services.apiintegrationhealth.config;

import org.junit.jupiter.api.Test;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.security.oauth2.server.resource.authentication.JwtAuthenticationToken;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

class TenantScopeTest {
    @Test
    void editorCanAccessOnlyClaimedTenants() {
        Jwt jwt = Jwt.withTokenValue("token")
                .header("alg", "none")
                .claim("tenant_ids", List.of("northstar"))
                .build();
        var authentication = new JwtAuthenticationToken(jwt,
                List.of(new SimpleGrantedAuthority("ROLE_health-editor")));

        TenantScope scope = TenantScope.from(authentication);

        assertThat(scope.editor()).isTrue();
        assertThat(scope.permits("northstar")).isTrue();
        assertThat(scope.permits("contoso")).isFalse();
    }

    @Test
    void healthAdminCanAccessAllTenants() {
        Jwt jwt = Jwt.withTokenValue("token")
                .header("alg", "none")
                .claim("tenant_ids", List.of())
                .build();
        var authentication = new JwtAuthenticationToken(jwt,
                List.of(new SimpleGrantedAuthority("ROLE_health-admin")));

        TenantScope scope = TenantScope.from(authentication);

        assertThat(scope.allTenants()).isTrue();
        assertThat(scope.permits("any-tenant")).isTrue();
    }
}
