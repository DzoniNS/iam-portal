package rs.metropolitan.iam.resource.service;

import java.util.Locale;
import java.util.Objects;
import org.springframework.data.domain.*;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import rs.metropolitan.iam.audit.model.*;
import rs.metropolitan.iam.audit.service.AuditService;
import rs.metropolitan.iam.common.*;
import rs.metropolitan.iam.resource.dto.*;
import rs.metropolitan.iam.resource.model.ITResource;
import rs.metropolitan.iam.resource.repository.ITResourceRepository;
import rs.metropolitan.iam.security.CurrentUser;
import rs.metropolitan.iam.security.authorization.CanAdminister;

@Service
@Transactional(readOnly = true)
public class ResourceService {
    private final ITResourceRepository resources;
    private final CurrentUser current;
    private final AuditService audit;
    private final InputValidation validation;
    private final JdbcTemplate jdbc;

    public ResourceService(ITResourceRepository resources, CurrentUser current,
                           AuditService audit, InputValidation validation, JdbcTemplate jdbc) {
        this.resources = resources; this.current = current; this.audit = audit;
        this.validation = validation; this.jdbc = jdbc;
    }

    @PreAuthorize("isAuthenticated()")
    public Page<ResourceView> active(String q, int page) {
        current.active();
        return search(q, true, page);
    }

    @CanAdminister
    public Page<ResourceView> searchAdmin(String q, Boolean active, int page) {
        current.admin();
        return search(q, active, page);
    }

    @CanAdminister
    public ResourceView getAdmin(Long id) { current.admin(); return view(find(id)); }

    @CanAdminister
    @Transactional
    public Long create(ResourceForm form) {
        lock();
        var actor = current.admin();
        validation.validate(form);
        String code = form.getCode().trim().toUpperCase(Locale.ROOT);
        unique(null, code);
        ITResource resource = resources.save(new ITResource(code, form.getName().trim(), form.getDescription()));
        audit.record(actor, AuditAction.RESOURCE_CREATED, AuditSubjectType.RESOURCE, resource.getId());
        return resource.getId();
    }

    @CanAdminister
    @Transactional
    public void update(Long id, ResourceForm form) {
        lock();
        var actor = current.admin();
        validation.validate(form);
        ITResource resource = find(id);
        String code = form.getCode().trim().toUpperCase(Locale.ROOT);
        unique(id, code);
        resource.updateDetails(code, form.getName().trim(), form.getDescription());
        audit.record(actor, AuditAction.RESOURCE_UPDATED, AuditSubjectType.RESOURCE, id);
    }

    @CanAdminister
    @Transactional
    public void setActive(Long id, boolean active) {
        lock();
        var actor = current.admin();
        ITResource resource = find(id);
        if (resource.isActive() == active) return;
        if (active) resource.activate(); else resource.deactivate();
        audit.record(actor, active ? AuditAction.RESOURCE_ACTIVATED : AuditAction.RESOURCE_DEACTIVATED,
            AuditSubjectType.RESOURCE, id);
    }

    private void lock() {
        jdbc.execute("select pg_advisory_xact_lock(201, 1)");
        jdbc.execute("select pg_advisory_xact_lock(201, 2)");
    }

    private Page<ResourceView> search(String q, Boolean active, int page) {
        return resources.search(InputValidation.search(q), active,
            PageRequest.of(InputValidation.page(page), 20, Sort.by("name"))).map(this::view);
    }

    private ITResource find(Long id) {
        return resources.findById(id).orElseThrow(() -> new BusinessException("Resurs ne postoji."));
    }

    private void unique(Long id, String code) {
        if (resources.findByCode(code).filter(resource -> !Objects.equals(id, resource.getId())).isPresent()) {
            throw new BusinessException("Šifra resursa je zauzeta.");
        }
    }

    private ResourceView view(ITResource resource) {
        return new ResourceView(resource.getId(), resource.getCode(), resource.getName(),
            resource.getDescription(), resource.isActive());
    }
}
