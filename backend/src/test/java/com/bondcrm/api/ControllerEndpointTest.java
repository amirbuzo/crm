package com.bondcrm.api;

import com.bondcrm.identity.IdentityController;
import com.bondcrm.reporting.DashboardController;
import com.bondcrm.reporting.ReportController;
import com.bondcrm.security.AccessPolicy;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;

import javax.crypto.spec.SecretKeySpec;
import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.Map;

import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

/** Endpoint-level MVC checks for every CRM REST controller, using isolated mocked dependencies. */
class ControllerEndpointTest {
    private final JdbcTemplate jdbc = mock(JdbcTemplate.class);
    private final AccessPolicy policy = mock(AccessPolicy.class);
    private final RecordService records = mock(RecordService.class);
    private final ObjectMapper mapper = new ObjectMapper();
    private Catalog catalog;
    private MockMvc mvc;
    private Authentication authentication;

    @BeforeEach
    void setUp() throws Exception {
        when(policy.allowed(any(), anyString(), anyString(), anyString())).thenReturn(true);
        when(policy.admin(any())).thenAnswer(invocation -> invocation.getArgument(0, Authentication.class)
                .getAuthorities().stream().anyMatch(authority -> authority.getAuthority().equals("ROLE_ADMIN")));
        catalog = new Catalog(mapper, policy);
        var identity = new IdentityController(jdbc,
                new SecretKeySpec("test-only-jwt-secret-key-for-controller-tests".getBytes(StandardCharsets.UTF_8), "HmacSHA256"));
        var report = new ReportController(jdbc, mapper);
        mvc = MockMvcBuilders.standaloneSetup(
                        identity,
                        new StaffController(jdbc),
                        new RecordController(catalog, records),
                        new WorkspaceController(jdbc, catalog),
                        new DashboardController(catalog, jdbc),
                        report,
                        new InteractionWorkspaceController(catalog, records, jdbc))
                .setControllerAdvice(new Errors())
                .build();
        authentication = authentication(false);
    }

    @Test
    void identityControllerRejectsRoleChangesByNonAdministrator() throws Exception {
        mvc.perform(get("/api/users/12/roles").principal(authentication))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.message").value("Administrator required"));
        verifyNoInteractions(jdbc);
    }

    @Test
    void staffControllerReturnsDirectoryRows() throws Exception {
        when(jdbc.queryForList(anyString())).thenReturn(List.of(Map.of("id", 7, "name", "Test", "surname", "Staff", "roles", "EMPLOYEE")));
        mvc.perform(get("/api/staff"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].id").value(7))
                .andExpect(jsonPath("$[0].roles").value("EMPLOYEE"));
    }

    @Test
    void recordControllerReturnsAuthenticatedProfileIdentity() throws Exception {
        mvc.perform(get("/api/me").principal(authentication))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id").value("42"));
    }

    @Test
    void workspaceControllerValidatesProfileLanguage() throws Exception {
        mvc.perform(put("/api/profile").principal(authentication).contentType("application/json")
                        .content("{\"version\":1,\"language\":\"fr\"}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.message").value("Supported languages: en, sq"));
        verifyNoInteractions(jdbc);
    }

    @Test
    void dashboardControllerRejectsUnsupportedActivityWindow() throws Exception {
        mvc.perform(get("/api/dashboard").principal(authentication).param("days", "14"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.message").value("Choose 30, 90 or 365 days"));
        verifyNoInteractions(jdbc);
    }

    @Test
    void reportControllerValidatesFilterTypeBeforeQuerying() throws Exception {
        authentication = authentication(true);
        mvc.perform(get("/api/reports/options").principal(authentication).param("type", "unknown"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.message").value("Unknown report filter"));
        verifyNoInteractions(jdbc);
    }

    @Test
    void interactionControllerRejectsInvalidPageBeforeQuerying() throws Exception {
        mvc.perform(get("/api/interactions").principal(authentication).param("page", "-1"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.message").value("Invalid pagination"));
        verifyNoInteractions(jdbc);
    }

    private Authentication authentication(boolean admin) {
        return new UsernamePasswordAuthenticationToken("42", "", admin
                ? List.of(new SimpleGrantedAuthority("ROLE_ADMIN"))
                : List.of(new SimpleGrantedAuthority("ROLE_EMPLOYEE")));
    }

}
