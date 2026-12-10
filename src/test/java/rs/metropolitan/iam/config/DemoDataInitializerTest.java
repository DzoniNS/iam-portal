package rs.metropolitan.iam.config;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.boot.DefaultApplicationArguments;
import org.springframework.boot.test.context.runner.ApplicationContextRunner;
import org.springframework.mock.env.MockEnvironment;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.crypto.password.PasswordEncoder;
import rs.metropolitan.iam.identity.model.*;
import rs.metropolitan.iam.identity.repository.*;

import java.util.*;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

class DemoDataInitializerTest {
    private final Map<String, User> accounts = new HashMap<>();
    private final Map<RoleName, Role> assignedRoles = new EnumMap<>(RoleName.class);
    private final UserRepository users = mock(UserRepository.class);
    private final RoleRepository roles = mock(RoleRepository.class);
    private final PasswordEncoder encoder = new BCryptPasswordEncoder(4); // Fast test cost only.
    private final MockEnvironment environment = new MockEnvironment();
    private final String password = UUID.randomUUID().toString();
    private DemoDataInitializer initializer;

    @BeforeEach
    void setup() {
        when(users.findByUsername(anyString())).thenAnswer(invocation ->
            Optional.ofNullable(accounts.get(invocation.getArgument(0))));
        when(users.save(any(User.class))).thenAnswer(invocation -> {
            User user = invocation.getArgument(0);
            accounts.put(user.getUsername(), user);
            return user;
        });
        when(roles.findByName(any(RoleName.class))).thenAnswer(invocation ->
            Optional.ofNullable(assignedRoles.get(invocation.getArgument(0))));
        when(roles.save(any(Role.class))).thenAnswer(invocation -> {
            Role role = invocation.getArgument(0);
            assignedRoles.put(role.getName(), role);
            return role;
        });
        environment.setProperty("IAM_DEMO_PASSWORD", password);
        initializer = new DemoDataInitializer(users, roles, encoder, environment);
    }

    private void initialize() { initializer.run(new DefaultApplicationArguments()); }

    @Test
    void createsFiveFictionalAccountsWithCorrectRolesAndManager() {
        initialize();
        assertEquals(5, accounts.size());
        assertEquals(5, assignedRoles.size());
        Map<String, RoleName> expected = Map.of("stefan", RoleName.EMPLOYEE, "bojan", RoleName.MANAGER,
            "nikola", RoleName.IAM_ADMIN, "filip", RoleName.IT_SECURITY, "milan", RoleName.AUDITOR);
        expected.forEach((name, role) -> {
            User account = accounts.get(name);
            assertEquals(name + "@demo.example.test", account.getEmail());
            assertEquals(Set.of(role), account.getRoles().stream().map(Role::getName).collect(java.util.stream.Collectors.toSet()));
            assertTrue(encoder.matches(password, account.getPasswordHash()));
            assertNotEquals(password, account.getPasswordHash());
        });
        assertSame(accounts.get("bojan"), accounts.get("nikola").getManager());
        assertSame(accounts.get("bojan"), accounts.get("stefan").getManager());
        assertEquals(5, accounts.values().stream().map(User::getPasswordHash).distinct().count());
    }

    @Test
    void repeatedInitializationDoesNotResetPasswordsOrReactivateUsers() {
        initialize();
        String hash = accounts.get("nikola").getPasswordHash();
        accounts.get("milan").deactivate();
        accounts.get("stefan").assignManager(null);
        environment.setProperty("IAM_DEMO_PASSWORD", UUID.randomUUID().toString());
        initialize();
        assertEquals(5, accounts.size());
        assertEquals(hash, accounts.get("nikola").getPasswordHash());
        assertEquals(AccountStatus.INACTIVE, accounts.get("milan").getStatus());
        assertNull(accounts.get("stefan").getManager());
        verify(users, times(5)).save(any(User.class));
    }

    @Test
    void createsOnlyMissingDemoAccounts() {
        initialize();
        String originalHash = accounts.get("bojan").getPasswordHash();
        accounts.remove("nikola");
        initialize();
        assertEquals(5, accounts.size());
        assertEquals(originalHash, accounts.get("bojan").getPasswordHash());
        assertSame(accounts.get("bojan"), accounts.get("nikola").getManager());
        verify(users, times(6)).save(any(User.class));
    }

    @Test
    void missingOrInvalidPasswordFailsBeforeAnyWrites() {
        for (String value : new String[]{"", "short", "x".repeat(73), "ž".repeat(40)}) {
            environment.setProperty("IAM_DEMO_PASSWORD", value);
            assertThrows(IllegalStateException.class, this::initialize);
        }
        verify(users, never()).save(any());
        verify(roles, never()).save(any());
    }

    @Test
    void absentPasswordFailsBeforeWrites() {
        var noPassword = new DemoDataInitializer(users, roles, encoder, new MockEnvironment());
        assertThrows(IllegalStateException.class, () -> noPassword.run(new DefaultApplicationArguments()));
        verify(users, never()).save(any());
        verify(roles, never()).save(any());
    }

    @Test
    void collisionWithNonDemoAccountFailsWithoutModifyingIt() {
        User existing = new User("nikola", "synthetic-existing@example.test", "Synthetic existing account");
        accounts.put("nikola", existing);
        assertThrows(IllegalStateException.class, this::initialize);
        assertEquals(1, accounts.size());
        assertNull(existing.getPasswordHash());
        assertTrue(existing.getRoles().isEmpty());
        verify(users, never()).save(any());
        verify(roles, never()).save(any());
    }

    @Test
    void existingAccountsDoNotNeedPasswordOnSubsequentStartup() {
        initialize();
        var noPassword = new DemoDataInitializer(users, roles, encoder, new MockEnvironment());
        assertDoesNotThrow(() -> noPassword.run(new DefaultApplicationArguments()));
        verify(users, times(5)).save(any());
    }

    @Test
    void initializerRequiresDevProfileAndExplicitOptIn() {
        var runner = new ApplicationContextRunner()
            .withPropertyValues("spring.profiles.active=isolated", "iam.demo.enabled=false")
            .withUserConfiguration(DemoDataInitializer.class)
            .withBean(UserRepository.class, () -> users)
            .withBean(RoleRepository.class, () -> roles)
            .withBean(PasswordEncoder.class, () -> encoder);
        runner.run(context -> assertTrue(context.getBeansOfType(DemoDataInitializer.class).isEmpty()));
        runner.withPropertyValues("iam.demo.enabled=true")
            .run(context -> assertTrue(context.getBeansOfType(DemoDataInitializer.class).isEmpty()));
        runner.withInitializer(context -> context.getEnvironment().setActiveProfiles("dev"))
            .run(context -> assertTrue(context.getBeansOfType(DemoDataInitializer.class).isEmpty()));
        runner.withInitializer(context -> context.getEnvironment().setActiveProfiles("dev"))
            .withPropertyValues("iam.demo.enabled=true")
            .run(context -> assertNotNull(context.getBean(DemoDataInitializer.class)));
        for (String blocked : new String[]{"prod", "test"}) {
            runner.withInitializer(context -> context.getEnvironment().setActiveProfiles("dev", blocked))
                .withPropertyValues("iam.demo.enabled=true")
                .run(context -> assertTrue(context.getBeansOfType(DemoDataInitializer.class).isEmpty()));
        }
    }
}
