package rs.metropolitan.iam.config;

import java.nio.charset.StandardCharsets;
import java.util.LinkedHashMap;
import java.util.Map;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.context.annotation.Profile;
import org.springframework.core.env.Environment;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;
import rs.metropolitan.iam.identity.model.Role;
import rs.metropolitan.iam.identity.model.RoleName;
import rs.metropolitan.iam.identity.model.User;
import rs.metropolitan.iam.identity.repository.RoleRepository;
import rs.metropolitan.iam.identity.repository.UserRepository;

@Component
@Profile("dev & !prod & !test")
@ConditionalOnProperty(name = "iam.demo.enabled", havingValue = "true")
public class DemoDataInitializer implements ApplicationRunner {
    private final UserRepository users;
    private final RoleRepository roles;
    private final PasswordEncoder encoder;
    private final Environment environment;

    public DemoDataInitializer(UserRepository users, RoleRepository roles,
                               PasswordEncoder encoder, Environment environment) {
        this.users = users;
        this.roles = roles;
        this.encoder = encoder;
        this.environment = environment;
    }

    @Override
    @Transactional
    public void run(ApplicationArguments args) {
        // Manager first so that a newly created Nikola can reference Bojan.
        Map<String, RoleName> definitions = new LinkedHashMap<>();
        definitions.put("bojan", RoleName.MANAGER);
        definitions.put("stefan", RoleName.EMPLOYEE);
        definitions.put("nikola", RoleName.IAM_ADMIN);
        definitions.put("filip", RoleName.IT_SECURITY);
        definitions.put("milan", RoleName.AUDITOR);

        Map<String, User> existing = new LinkedHashMap<>();
        definitions.keySet().forEach(username -> users.findByUsername(username).ifPresent(user -> {
            // Never adopt or modify a non-demo account with the same username.
            if (!user.getEmail().equals(username + "@demo.example.test")) {
                throw new IllegalStateException("Demo username conflicts with an existing non-demo account");
            }
            existing.put(username, user);
        }));
        if (existing.size() == definitions.size()) return;

        String password = environment.getProperty("IAM_DEMO_PASSWORD");
        if (password == null || password.isBlank() || password.length() < 12
                || password.getBytes(StandardCharsets.UTF_8).length > 72) {
            throw new IllegalStateException("IAM_DEMO_PASSWORD must contain at least 12 characters and at most 72 UTF-8 bytes");
        }

        definitions.forEach((username, roleName) -> {
            if (existing.containsKey(username)) return; // Do not reset passwords, roles or account state.
            Role role = roles.findByName(roleName).orElseGet(() -> roles.save(new Role(roleName)));
            User user = new User(username, username + "@demo.example.test",
                Character.toUpperCase(username.charAt(0)) + username.substring(1) + " (demo)");
            user.changePasswordHash(encoder.encode(password));
            user.addRole(role);
            if (username.equals("nikola") || username.equals("stefan")) user.assignManager(existing.get("bojan"));
            existing.put(username, users.save(user));
        });
    }
}
