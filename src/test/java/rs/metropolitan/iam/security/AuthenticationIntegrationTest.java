package rs.metropolitan.iam.security;

import jakarta.persistence.EntityManager;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.boot.webmvc.test.autoconfigure.MockMvcPrint;
import org.springframework.mock.web.MockHttpSession;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.transaction.annotation.Transactional;
import rs.metropolitan.iam.identity.model.Role;
import rs.metropolitan.iam.identity.model.RoleName;
import rs.metropolitan.iam.identity.model.User;
import rs.metropolitan.iam.identity.repository.RoleRepository;
import rs.metropolitan.iam.identity.repository.UserRepository;

import java.util.UUID;
import java.util.regex.Pattern;

import static org.junit.jupiter.api.Assertions.*;
import static org.hamcrest.Matchers.containsString;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestBuilders.formLogin;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.security.test.web.servlet.response.SecurityMockMvcResultMatchers.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@org.springframework.test.context.ActiveProfiles("test")
@SpringBootTest
@AutoConfigureMockMvc(print = MockMvcPrint.NONE)
@Transactional
class AuthenticationIntegrationTest extends rs.metropolitan.iam.IsolatedPostgresTest {
    @Autowired MockMvc mvc;
    @Autowired UserRepository users;
    @Autowired RoleRepository roles;
    @Autowired PasswordEncoder encoder;
    @Autowired EntityManager entityManager;
    @Autowired rs.metropolitan.iam.identity.service.UserService service;
    @Autowired DatabaseUserDetailsService details;

    private final String password = UUID.randomUUID().toString();

    private User account(boolean enabled) {
        String suffix = UUID.randomUUID().toString();
        User user = new User("auth-" + suffix, suffix + "@example.test", "Synthetic Login User");
        user.changePasswordHash(encoder.encode(password));
        Role role = roles.findByName(RoleName.EMPLOYEE).orElseGet(() -> roles.save(new Role(RoleName.EMPLOYEE)));
        user.addRole(role);
        if (!enabled) user.deactivate();
        users.save(user);
        entityManager.flush();
        entityManager.clear();
        return user;
    }

    @Test
    void loginUsesPostgresAndDashboardShowsNameAndRoles() throws Exception {
        User user = account(true);
        var result = mvc.perform(formLogin().user(user.getUsername()).password(password))
            .andExpect(authenticated().withUsername(user.getUsername()).withRoles("EMPLOYEE"))
            .andExpect(redirectedUrl("/dashboard")).andReturn();
        var context = (org.springframework.security.core.context.SecurityContext)
            result.getRequest().getSession(false).getAttribute("SPRING_SECURITY_CONTEXT");
        assertNull(((PortalUserDetails) context.getAuthentication().getPrincipal()).getPassword());
        mvc.perform(get("/dashboard").session((MockHttpSession) result.getRequest().getSession(false)))
            .andExpect(status().isOk()).andExpect(view().name("dashboard"))
            .andExpect(content().string(containsString("Synthetic Login User")))
            .andExpect(content().string(containsString("Zaposleni")))
            .andExpect(content().string(containsString("name=\"_csrf\"")));
    }

    @Test
    void wrongPasswordFailsWithGenericMessage() throws Exception {
        User user = account(true);
        mvc.perform(formLogin().user(user.getUsername()).password(UUID.randomUUID().toString()))
            .andExpect(unauthenticated()).andExpect(redirectedUrl("/login?error"));
    }

    @Test
    void unknownUsernameFails() throws Exception {
        mvc.perform(formLogin().user("missing-" + UUID.randomUUID()).password(password))
            .andExpect(unauthenticated()).andExpect(redirectedUrl("/login?error"));
    }

    @Test
    void inactiveUserCannotLogin() throws Exception {
        User user = account(false);
        mvc.perform(formLogin().user(user.getUsername()).password(password))
            .andExpect(unauthenticated()).andExpect(redirectedUrl("/login?error"));
    }

    @Test
    void accountWithoutPasswordCannotLogin() throws Exception {
        String suffix = UUID.randomUUID().toString();
        User user = users.save(new User("no-password-" + suffix, suffix + "@example.test", "Synthetic User"));
        entityManager.flush();
        mvc.perform(formLogin().user(user.getUsername()).password(password))
            .andExpect(unauthenticated()).andExpect(redirectedUrl("/login?error"));
    }

    @Test
    void loginFormContainsUsableCsrfToken() throws Exception {
        User user = account(true);
        var page = mvc.perform(get("/login")).andExpect(status().isOk())
            .andExpect(view().name("login")).andReturn();
        var token = Pattern.compile("name=\"_csrf\"[^>]*value=\"([^\"]+)\"")
            .matcher(page.getResponse().getContentAsString());
        assertTrue(token.find(), "Login form must contain the CSRF token");
        mvc.perform(post("/login").session((MockHttpSession) page.getRequest().getSession(false))
                .param("username", user.getUsername()).param("password", password).param("_csrf", token.group(1)))
            .andExpect(authenticated()).andExpect(redirectedUrl("/dashboard"));
    }

    @Test
    void loginWithoutCsrfIsRejected() throws Exception {
        User user = account(true);
        mvc.perform(post("/login").param("username", user.getUsername()).param("password", password))
            .andExpect(status().isForbidden()).andExpect(unauthenticated());
    }

    @Test
    void logoutRequiresCsrfAndInvalidatesSession() throws Exception {
        User user = account(true);
        var login = mvc.perform(formLogin().user(user.getUsername()).password(password)).andReturn();
        var session = (MockHttpSession) login.getRequest().getSession(false);
        mvc.perform(post("/logout").session(session)).andExpect(status().isForbidden());
        assertFalse(session.isInvalid());
        mvc.perform(post("/logout").session(session).with(csrf()))
            .andExpect(redirectedUrl("/login?logout")).andExpect(unauthenticated());
        assertTrue(session.isInvalid());
        mvc.perform(get("/dashboard")).andExpect(status().is3xxRedirection());
    }

    @Test
    void getLogoutDoesNotEndSession() throws Exception {
        User user = account(true);
        var login = mvc.perform(formLogin().user(user.getUsername()).password(password)).andReturn();
        var session = (MockHttpSession) login.getRequest().getSession(false);
        mvc.perform(get("/logout").session(session));
        assertFalse(session.isInvalid());
        mvc.perform(get("/dashboard").session(session)).andExpect(status().isOk()).andExpect(authenticated());
    }

    @Test
    void anonymousUserIsRedirectedAnd403PageHasCorrectStatus() throws Exception {
        mvc.perform(get("/dashboard")).andExpect(redirectedUrl("/login"));
        mvc.perform(get("/access-denied")).andExpect(status().isForbidden()).andExpect(view().name("access-denied"));
    }

    @Test
    void passwordStorageUsesSaltedBcryptAndRejectsPlaintext() {
        User user = account(true);
        String stored = users.findById(user.getId()).orElseThrow().getPasswordHash();
        assertNotEquals(password, stored);
        assertTrue(encoder.matches(password, stored));
        assertNotEquals(stored, encoder.encode(password));
        assertThrows(IllegalArgumentException.class, () -> user.changePasswordHash(password));
    }

    @Test
    void loginLoadsAllRolesFromDatabase() throws Exception {
        User user = account(true);
        User managed = users.findById(user.getId()).orElseThrow();
        for (RoleName name : new RoleName[]{RoleName.MANAGER, RoleName.AUDITOR}) {
            managed.addRole(roles.findByName(name).orElseGet(() -> roles.save(new Role(name))));
        }
        entityManager.flush();
        entityManager.clear();
        mvc.perform(formLogin().user(user.getUsername()).password(password))
            .andExpect(authenticated().withUsername(user.getUsername()).withRoles("EMPLOYEE", "MANAGER", "AUDITOR"));
    }

    private MockHttpSession loginSession(User user) throws Exception {
        return (MockHttpSession) mvc.perform(formLogin().user(user.getUsername()).password(password))
            .andExpect(authenticated()).andReturn().getRequest().getSession(false);
    }

    private void asAdministrator() {
        User admin = account(true);
        users.findById(admin.getId()).orElseThrow().addRole(roles.findByName(RoleName.IAM_ADMIN)
            .orElseGet(() -> roles.save(new Role(RoleName.IAM_ADMIN))));
        entityManager.flush();
        var principal = details.loadUserByUsername(admin.getUsername());
        org.springframework.security.core.context.SecurityContextHolder.getContext().setAuthentication(
            new org.springframework.security.authentication.UsernamePasswordAuthenticationToken(principal, null, principal.getAuthorities()));
    }

    private void expired(MockHttpSession session) throws Exception {
        entityManager.flush();
        mvc.perform(get("/resources").session(session)).andExpect(redirectedUrl("/login?expired"))
            .andExpect(unauthenticated()).andExpect(cookie().maxAge("JSESSIONID", 0));
        assertTrue(session.isInvalid());
    }

    @Test void deactivationRevokesEveryExistingSessionEvenAfterReactivation() throws Exception {
        User user = account(true);
        var first = loginSession(user); var second = loginSession(user);
        asAdministrator();
        service.setActive(user.getId(), false);
        service.setActive(user.getId(), true);
        expired(first); expired(second);
        loginSession(user);
    }

    @Test void administrativePasswordResetRevokesSessionAndOldPassword() throws Exception {
        User user = account(true); var session = loginSession(user);
        asAdministrator();
        String replacement = UUID.randomUUID().toString();
        service.resetPassword(user.getId(), replacement);
        expired(session);
        mvc.perform(formLogin().user(user.getUsername()).password(password)).andExpect(unauthenticated());
        mvc.perform(formLogin().user(user.getUsername()).password(replacement)).andExpect(authenticated());
    }

    @Test void roleChangeInvalidatesOldSessionBeforeHttpAuthorization() throws Exception {
        User user = account(true); var session = loginSession(user);
        asAdministrator();
        var view = service.get(user.getId());
        var form = new rs.metropolitan.iam.identity.dto.UserForm();
        form.setUsername(view.username()); form.setEmail(view.email()); form.setFullName(view.fullName());
        Role auditor = roles.findByName(RoleName.AUDITOR).orElseGet(() -> roles.save(new Role(RoleName.AUDITOR)));
        form.setRoleIds(java.util.Set.of(auditor.getId()));
        service.update(user.getId(), form);
        expired(session);
        mvc.perform(formLogin().user(user.getUsername()).password(password))
            .andExpect(authenticated().withRoles("AUDITOR"));
    }

    @Test void rolledBackSecurityChangeDoesNotInvalidateSession() throws Exception {
        User user = account(true); var session = loginSession(user);
        var connection = entityManager.unwrap(org.hibernate.Session.class);
        connection.doWork(c -> {
            var savepoint = c.setSavepoint();
            try (var statement = c.prepareStatement("update users set security_version=security_version+1 where id=?")) {
                statement.setLong(1, user.getId()); statement.executeUpdate();
            }
            c.rollback(savepoint);
        });
        mvc.perform(get("/resources").session(session)).andExpect(status().isOk());
    }

    @Test void loginRotatesSessionIdAndIgnoresUntrustedRedirect() throws Exception {
        User user = account(true); var session = new MockHttpSession(); String previous = session.getId();
        mvc.perform(post("/login").session(session).with(r -> {
            r.setRequestedSessionId(previous); r.setRequestedSessionIdValid(true); return r;
        }).with(csrf()).param("username", user.getUsername())
            .param("password", password).param("redirect", "https://example.invalid"))
            .andExpect(authenticated()).andExpect(redirectedUrl("/dashboard"));
        assertNotEquals(previous, session.getId());
    }

    @Test void responseHeadersRestrictScriptsFramesAndReferrers() throws Exception {
        mvc.perform(get("/login")).andExpect(header().string("X-Content-Type-Options", "nosniff"))
            .andExpect(header().string("X-Frame-Options", "DENY"))
            .andExpect(header().string("Referrer-Policy", "no-referrer"))
            .andExpect(header().string("Content-Security-Policy", containsString("script-src 'self'")))
            .andExpect(header().string("Cache-Control", containsString("no-store")));
        mvc.perform(get("/login").secure(true))
            .andExpect(header().string("Strict-Transport-Security", containsString("max-age=")));
    }
}
