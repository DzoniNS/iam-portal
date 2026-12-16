package rs.metropolitan.iam.security;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.context.TestComponent;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.boot.webmvc.test.autoconfigure.MockMvcPrint;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Import;
import org.springframework.http.HttpMethod;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.test.context.support.WithMockUser;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.web.bind.annotation.*;
import rs.metropolitan.iam.identity.model.RoleName;
import rs.metropolitan.iam.security.authorization.*;

import static org.junit.jupiter.api.Assertions.*;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@org.springframework.test.context.ActiveProfiles("test")
@org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest(controllers = RbacIntegrationTest.TestRoutes.class)
@AutoConfigureMockMvc(print = MockMvcPrint.NONE)
@Import({RbacIntegrationTest.Probes.class, SecurityConfig.class, rs.metropolitan.iam.web.PageController.class})
class RbacIntegrationTest extends rs.metropolitan.iam.IsolatedPostgresTest {
    @org.springframework.test.context.bean.override.mockito.MockitoBean org.springframework.jdbc.core.JdbcTemplate jdbc;
    @Autowired MockMvc mvc;
    @Autowired MethodProbe methods;

    @ParameterizedTest
    @EnumSource(RoleName.class)
    void everyRoleCanUseOwnRequests(RoleName role) throws Exception {
        mvc.perform(get("/requests/mine").with(user("probe").roles(role.name()))).andExpect(status().isOk());
        mvc.perform(get("/requests/mine/1").with(user("probe").roles(role.name()))).andExpect(status().isOk());
        mvc.perform(post("/requests").with(user("probe").roles(role.name())).with(csrf())).andExpect(status().isOk());
    }

    @Test
    void authenticatedUserWithoutRolesCanUseOwnRequests() throws Exception {
        mvc.perform(get("/requests/mine").with(user("probe").authorities(java.util.List.of())))
            .andExpect(status().isOk());
        mvc.perform(post("/requests").with(user("probe").authorities(java.util.List.of())).with(csrf()))
            .andExpect(status().isOk());
    }

    @ParameterizedTest
    @EnumSource(RoleName.class)
    void checksRoleMatrixForReadsAndDecisions(RoleName role) throws Exception {
        boolean manager = role == RoleName.MANAGER;
        boolean admin = role == RoleName.IAM_ADMIN;
        boolean reader = admin || role == RoleName.IT_SECURITY || role == RoleName.AUDITOR;
        for (String path : new String[]{"/requests/all", "/requests/all/1", "/audit", "/statistics"}) {
            mvc.perform(get(path).with(user("probe").roles(role.name())))
                .andExpect(status().is(reader ? 200 : 403));
        }
        mvc.perform(get("/manager/requests").with(user("probe").roles(role.name())))
            .andExpect(status().is(manager ? 200 : 403));
        for (String path : new String[]{"/requests/1/approve", "/requests/1/reject"}) {
            mvc.perform(post(path).with(user("probe").roles(role.name())).with(csrf()))
                .andExpect(status().is(manager || role == RoleName.IT_SECURITY ? 200 : 403));
        }
        mvc.perform(post("/requests/1/complete").with(user("probe").roles(role.name())).with(csrf()))
            .andExpect(status().is(admin ? 200 : 403));
        for (String path : new String[]{"/admin/users/probe", "/admin/resources/probe"}) {
            for (HttpMethod method : new HttpMethod[]{HttpMethod.GET, HttpMethod.POST, HttpMethod.PUT,
                    HttpMethod.PATCH, HttpMethod.DELETE}) {
                mvc.perform(request(method, path).with(user("probe").roles(role.name())).with(csrf()))
                    .andExpect(status().is(admin ? 200 : 403));
            }
        }
    }

    @ParameterizedTest
    @EnumSource(value = RoleName.class, names = {"IAM_ADMIN", "IT_SECURITY", "AUDITOR"})
    void readRoutesNeverAllowWritesEvenForAdmin(RoleName role) throws Exception {
        for (String path : new String[]{"/requests/all", "/audit", "/statistics"}) {
            mvc.perform(post(path).with(user("probe").roles(role.name())).with(csrf()))
                .andExpect(status().isForbidden());
        }
    }

    @Test
    void multipleRolesCombinePrivilegesWithoutGivingAdminPrivileges() throws Exception {
        mvc.perform(post("/requests/1/approve").with(user("probe").roles("MANAGER", "AUDITOR")).with(csrf()))
            .andExpect(status().isOk());
        mvc.perform(get("/audit").with(user("probe").roles("MANAGER", "AUDITOR"))).andExpect(status().isOk());
        mvc.perform(post("/requests/1/complete").with(user("probe").roles("MANAGER", "AUDITOR")).with(csrf()))
            .andExpect(status().isForbidden()).andExpect(forwardedUrl("/access-denied"));
        mvc.perform(post("/admin/users/probe").with(user("probe").roles("MANAGER", "AUDITOR")).with(csrf()))
            .andExpect(status().isForbidden());
    }

    @Test
    void rejectsUnknownRoutesAndUnsafeGetOperations() throws Exception {
        mvc.perform(get("/not-configured").with(user("probe").roles("IAM_ADMIN")))
            .andExpect(status().isForbidden());
        mvc.perform(get("/requests/1/approve").with(user("probe").roles("MANAGER")))
            .andExpect(status().isForbidden());
        mvc.perform(get("/requests/1/complete").with(user("probe").roles("IAM_ADMIN")))
            .andExpect(status().isForbidden());
    }

    @Test
    void deniedPostCanRender403PageAfterSecurityForward() throws Exception {
        mvc.perform(post("/access-denied").with(request -> {
                    request.setDispatcherType(jakarta.servlet.DispatcherType.FORWARD);
                    return request;
                })
                .with(user("probe")).with(csrf()))
            .andExpect(status().isForbidden()).andExpect(view().name("access-denied"));
    }

    @Test
    void unauthorizedRequestsRequireLogin() throws Exception {
        mvc.perform(get("/requests/mine")).andExpect(redirectedUrl("/login"));
        mvc.perform(get("/audit")).andExpect(redirectedUrl("/login"));
        mvc.perform(post("/requests").with(csrf())).andExpect(redirectedUrl("/login"));
    }

    @Test
    void everyMutationRequiresValidCsrfEvenForAdmin() throws Exception {
        for (String path : new String[]{"/requests", "/requests/1/approve", "/requests/1/reject",
                "/requests/1/complete", "/admin/users/probe", "/admin/resources/probe"}) {
            mvc.perform(post(path).with(user("probe").roles("IAM_ADMIN", "MANAGER")))
                .andExpect(status().isForbidden());
            mvc.perform(post(path).with(user("probe").roles("IAM_ADMIN", "MANAGER")).with(csrf().useInvalidToken()))
                .andExpect(status().isForbidden());
        }
    }

    @Test
    @WithMockUser(roles = "MANAGER")
    void methodSecurityRestrictsManager() {
        assertEquals("ok", methods.decide());
        assertEquals("ok", methods.own());
        assertThrows(AccessDeniedException.class, () -> methods.administer());
        assertThrows(AccessDeniedException.class, () -> methods.readAll());
    }

    @Test
    @WithMockUser(roles = "IAM_ADMIN")
    void methodSecurityRestrictsAdmin() {
        assertEquals("ok", methods.administer());
        assertEquals("ok", methods.readAll());
        assertThrows(AccessDeniedException.class, () -> methods.decide());
    }

    @Test
    @WithMockUser(roles = {"IT_SECURITY", "AUDITOR"})
    void securityCanDecideButCannotAdminister() {
        assertEquals("ok", methods.readAll());
        assertThrows(AccessDeniedException.class, () -> methods.administer());
        assertEquals("ok", methods.decide());
    }

    @Test
    @WithMockUser(roles = {"MANAGER", "AUDITOR"})
    void methodSecurityCombinesMultipleRoles() {
        assertEquals("ok", methods.decide());
        assertEquals("ok", methods.readAll());
        assertThrows(AccessDeniedException.class, () -> methods.administer());
    }

    // Test-only endpoints prove authorization reached a handler (200, not a misleading 404).
    // These are NOT business services and do not implement ownership checks.
    @TestConfiguration(proxyBeanMethods = false)
    static class Probes {
        @Bean TestRoutes testRoutes() { return new TestRoutes(); }
        @Bean MethodProbe methodProbe() { return new MethodProbe(); }
    }

    @TestComponent
    @RestController
    static class TestRoutes {
        @RequestMapping(path = {"/requests/mine", "/requests/mine/1", "/requests/all", "/requests/all/1",
            "/manager/requests", "/audit", "/statistics", "/admin/users/probe", "/admin/resources/probe"},
            method = RequestMethod.GET)
        String read() { return "ok"; }

        @RequestMapping(path = {"/requests", "/requests/1/approve", "/requests/1/reject", "/requests/1/complete",
            "/requests/all", "/audit", "/statistics"}, method = RequestMethod.POST)
        String write() { return "ok"; }

        @RequestMapping(path = {"/admin/users/probe", "/admin/resources/probe"},
            method = {RequestMethod.POST, RequestMethod.PUT, RequestMethod.PATCH, RequestMethod.DELETE})
        String administer() { return "ok"; }
    }

    static class MethodProbe {
        @CanUseOwnRequests public String own() { return "ok"; }
        @CanDecideRequests public String decide() { return "ok"; }
        @CanAdminister public String administer() { return "ok"; }
        @CanReadAll public String readAll() { return "ok"; }
    }
}
