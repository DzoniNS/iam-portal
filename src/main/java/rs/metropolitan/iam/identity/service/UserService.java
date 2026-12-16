package rs.metropolitan.iam.identity.service;

import java.util.*;
import java.util.stream.Collectors;
import org.springframework.data.domain.*;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import rs.metropolitan.iam.audit.model.*;
import rs.metropolitan.iam.audit.service.AuditService;
import rs.metropolitan.iam.common.*;
import rs.metropolitan.iam.identity.dto.*;
import rs.metropolitan.iam.identity.model.*;
import rs.metropolitan.iam.identity.repository.*;
import rs.metropolitan.iam.security.CurrentUser;
import rs.metropolitan.iam.security.authorization.CanAdminister;

@Service
@CanAdminister
@Transactional(readOnly = true)
public class UserService {
    private final UserRepository users;
    private final RoleRepository roles;
    private final PasswordEncoder encoder;
    private final CurrentUser current;
    private final AuditService audit;
    private final InputValidation validation;
    private final JdbcTemplate jdbc;

    public UserService(UserRepository users, RoleRepository roles, PasswordEncoder encoder,
                       CurrentUser current, AuditService audit, InputValidation validation, JdbcTemplate jdbc) {
        this.users = users;
        this.roles = roles;
        this.encoder = encoder;
        this.current = current;
        this.audit = audit;
        this.validation = validation;
        this.jdbc = jdbc;
    }

    public Page<UserView> search(String q, AccountStatus status, Long roleId, int page) {
        current.admin();
        return users.search(InputValidation.search(q), status, roleId,
            PageRequest.of(InputValidation.page(page), 20, Sort.by("username"))).map(this::view);
    }

    public UserView get(Long id) { current.admin(); return view(find(id)); }

    public List<Option> roles() {
        current.admin();
        return roles.findAll().stream().sorted(Comparator.comparing(r -> r.getName().name()))
            .map(role -> new Option(role.getId(), role.getName().name())).toList();
    }

    public List<Option> managers() {
        current.admin();
        return users.findAll().stream().sorted(Comparator.comparing(User::getUsername))
            .map(user -> new Option(user.getId(), user.getUsername() + " — " + user.getFullName())).toList();
    }

    @Transactional
    public Long create(UserForm form, String password) {
        lock();
        User actor = current.admin();
        validation.validate(form);
        InputValidation.password(password);
        String username = form.getUsername().trim().toLowerCase(Locale.ROOT);
        String email = form.getEmail().trim().toLowerCase(Locale.ROOT);
        unique(null, username, email);
        Set<Role> assigned = selectedRoles(form.getRoleIds());
        User manager = form.getManagerId() == null ? null : find(form.getManagerId());
        User user = new User(username, email, form.getFullName().trim());
        user.changePasswordHash(encoder.encode(password));
        user.replaceRoles(assigned);
        user.assignManager(manager);
        users.save(user);
        audit.record(actor, AuditAction.USER_CREATED, AuditSubjectType.USER, user.getId());
        assigned.forEach(role -> audit.role(actor, AuditAction.ROLE_ASSIGNED, user.getId(), role.getName()));
        if (manager != null) audit.record(actor, AuditAction.MANAGER_ASSIGNED, AuditSubjectType.USER, user.getId());
        return user.getId();
    }

    @Transactional
    public void update(Long id, UserForm form) {
        lock();
        User actor = current.admin();
        validation.validate(form);
        User user = find(id);
        String username = form.getUsername().trim().toLowerCase(Locale.ROOT);
        String email = form.getEmail().trim().toLowerCase(Locale.ROOT);
        unique(id, username, email);
        Set<Role> assigned = selectedRoles(form.getRoleIds());
        protect(user, actor, assigned, user.getStatus() == AccountStatus.ACTIVE);
        User manager = form.getManagerId() == null ? null : find(form.getManagerId());
        UserRules.hierarchy(user, manager);
        Set<RoleName> previous = user.getRoles().stream().map(Role::getName).collect(Collectors.toSet());
        Set<RoleName> next = assigned.stream().map(Role::getName).collect(Collectors.toSet());
        Long previousManager = user.getManager() == null ? null : user.getManager().getId();
        user.updateDetails(username, email, form.getFullName().trim());
        user.replaceRoles(assigned);
        user.assignManager(manager);
        audit.record(actor, AuditAction.USER_UPDATED, AuditSubjectType.USER, id);
        next.stream().filter(role -> !previous.contains(role))
            .forEach(role -> audit.role(actor, AuditAction.ROLE_ASSIGNED, id, role));
        previous.stream().filter(role -> !next.contains(role))
            .forEach(role -> audit.role(actor, AuditAction.ROLE_REMOVED, id, role));
        if (!Objects.equals(previousManager, form.getManagerId())) {
            audit.record(actor, AuditAction.MANAGER_ASSIGNED, AuditSubjectType.USER, id);
        }
    }

    @Transactional
    public void setActive(Long id, boolean active) {
        lock();
        User actor = current.admin();
        User user = find(id);
        protect(user, actor, user.getRoles(), active);
        if ((user.getStatus() == AccountStatus.ACTIVE) == active) return;
        if (active) user.activate(); else user.deactivate();
        audit.record(actor, active ? AuditAction.USER_ACTIVATED : AuditAction.USER_DEACTIVATED,
            AuditSubjectType.USER, id);
    }

    @Transactional
    public void resetPassword(Long id, String password) {
        lock();
        User actor = current.admin();
        InputValidation.password(password);
        User user = find(id);
        user.changePasswordHash(encoder.encode(password));
        audit.record(actor, AuditAction.PASSWORD_RESET, AuditSubjectType.USER, id);
    }

    private void lock() {
        // Serialize user mutations across application instances. This protects both
        // the last-admin count and hierarchy traversal against concurrent updates.
        jdbc.execute("select pg_advisory_xact_lock(201, 1)");
    }

    private void protect(User user, User actor, Set<Role> nextRoles, boolean active) {
        UserRules.administrator(user, actor.getId(),
            nextRoles.stream().anyMatch(role -> role.getName() == RoleName.IAM_ADMIN), active,
            users.countByStatusAndRole(AccountStatus.ACTIVE, RoleName.IAM_ADMIN));
    }

    private User find(Long id) {
        return users.findById(id).orElseThrow(() -> new BusinessException("Korisnik ne postoji."));
    }

    private void unique(Long id, String username, String email) {
        if (users.findByUsername(username).filter(user -> !Objects.equals(id, user.getId())).isPresent()) {
            throw new BusinessException("Korisničko ime je zauzeto.");
        }
        if (users.findByEmail(email).filter(user -> !Objects.equals(id, user.getId())).isPresent()) {
            throw new BusinessException("Adresa elektronske pošte je zauzeta.");
        }
    }

    private Set<Role> selectedRoles(Set<Long> ids) {
        Set<Role> selected = new HashSet<>(roles.findAllById(ids));
        if (selected.size() != ids.size()) throw new BusinessException("Izabrana uloga ne postoji.");
        return selected;
    }

    private UserView view(User user) {
        return new UserView(user.getId(), user.getUsername(), user.getEmail(), user.getFullName(),
            user.getStatus(), user.getManager() == null ? null : user.getManager().getId(),
            user.getManager() == null ? null : user.getManager().getUsername(),
            user.getRoles().stream().map(Role::getId).collect(Collectors.toSet()),
            user.getRoles().stream().map(role -> role.getName().name()).sorted().toList());
    }
}
