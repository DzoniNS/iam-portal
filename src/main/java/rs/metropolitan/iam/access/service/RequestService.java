package rs.metropolitan.iam.access.service;

import java.util.List;
import java.util.Objects;
import org.springframework.data.domain.*;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import rs.metropolitan.iam.access.dto.*;
import rs.metropolitan.iam.access.model.*;
import rs.metropolitan.iam.access.repository.*;
import rs.metropolitan.iam.audit.model.AuditAction;
import rs.metropolitan.iam.audit.service.AuditService;
import rs.metropolitan.iam.common.*;
import rs.metropolitan.iam.identity.dto.Option;
import rs.metropolitan.iam.identity.model.*;
import rs.metropolitan.iam.resource.repository.ITResourceRepository;
import rs.metropolitan.iam.security.CurrentUser;
import rs.metropolitan.iam.security.authorization.*;

@Service
@CanUseOwnRequests
@Transactional(readOnly = true)
public class RequestService {
    private final AccessRequestRepository requests;
    private final AccessGrantRepository grants;
    private final ITResourceRepository resources;
    private final CurrentUser current;
    private final AuditService audit;
    private final InputValidation validation;
    private final JdbcTemplate jdbc;

    public RequestService(AccessRequestRepository requests, AccessGrantRepository grants,
            ITResourceRepository resources, CurrentUser current, AuditService audit,
            InputValidation validation, JdbcTemplate jdbc) {
        this.requests = requests; this.grants = grants; this.resources = resources;
        this.current = current; this.audit = audit; this.validation = validation; this.jdbc = jdbc;
    }

    public List<Option> activeResources() {
        current.active();
        return resources.findAll().stream().filter(r -> r.isActive())
            .map(r -> new Option(r.getId(), r.getName())).toList();
    }

    @Transactional
    public Long submit(RequestForm form) {
        lock();
        User actor = current.active();
        validation.validate(form);
        User manager = actor.getManager();
        if (manager == null || manager.getStatus() != AccountStatus.ACTIVE
                || !has(manager, RoleName.MANAGER) || same(manager, actor)) {
            throw new BusinessException("Potreban je aktivan neposredni rukovodilac sa ulogom rukovodioca.");
        }
        var resource = resources.findById(form.getResourceId())
            .orElseThrow(() -> new BusinessException("Resurs ne postoji."));
        if (!resource.isActive()) throw new BusinessException("Resurs nije aktivan.");
        if (grants.existsByRequestRequesterIdAndRequestResourceId(actor.getId(), resource.getId())) {
            throw new BusinessException("Već imate evidentiran pristup ovom resursu.");
        }
        if (requests.existsByRequesterIdAndResourceIdAndStatusIn(actor.getId(), resource.getId(),
                List.of(RequestStatus.SUBMITTED, RequestStatus.APPROVED))) {
            throw new BusinessException("Već postoji aktivan zahtev za ovaj resurs.");
        }
        var request = requests.save(new AccessRequest(actor, resource, form.getJustification().trim()));
        audit.request(actor, AuditAction.REQUEST_SUBMITTED, request.getId());
        return request.getId();
    }

    public Page<RequestView> mine(String q, RequestStatus status, int page) {
        return search(current.active().getId(), null, q, status, page);
    }

    public RequestView get(Long id) {
        User actor = current.active();
        AccessRequest request = find(id);
        if (!same(actor, request.getRequester()) && !reader(actor) && !subordinate(actor, request)) deny();
        return view(request);
    }

    @org.springframework.security.access.prepost.PreAuthorize("hasRole('MANAGER')")
    public Page<RequestView> subordinates(String q, RequestStatus status, int page) {
        User actor = current.active();
        if (!has(actor, RoleName.MANAGER)) deny();
        return search(null, actor.getId(), q, status, page);
    }

    @CanReadAll
    public Page<RequestView> all(String q, RequestStatus status, int page) {
        if (!reader(current.active())) deny();
        return search(null, null, q, status, page);
    }

    @CanAdminister
    public Page<RequestView> pending(String q, int page) {
        current.admin();
        return search(null, null, q, RequestStatus.APPROVED, page);
    }

    @CanAdminister
    public Page<GrantView> grants(String q, int page) {
        current.admin();
        return grants.search(InputValidation.search(q),
            PageRequest.of(InputValidation.page(page), 20, Sort.by(Sort.Direction.DESC, "grantedAt", "id")))
            .map(g -> new GrantView(g.getId(), g.getRequest().getId(), g.getRequest().getRequester().getUsername(),
                g.getRequest().getResource().getName(), g.getGrantedBy().getUsername(), g.getGrantedAt()));
    }

    @CanAdminister
    @Transactional
    public void complete(Long id) {
        lock();
        User actor = current.admin();
        AccessRequest request = find(id);
        if (request.getStatus() != RequestStatus.APPROVED) {
            throw new BusinessException("Samo odobren zahtev može biti realizovan.");
        }
        if (request.getRequester().getStatus() != AccountStatus.ACTIVE || !request.getResource().isActive()) {
            throw new BusinessException("Korisnik i resurs moraju biti aktivni za realizaciju.");
        }
        if (grants.existsByRequestRequesterIdAndRequestResourceId(request.getRequester().getId(), request.getResource().getId())) {
            throw new BusinessException("Pristup ovom resursu je već evidentiran.");
        }
        grants.save(new AccessGrant(request, actor));
        audit.request(actor, AuditAction.ACCESS_GRANTED, id);
    }

    @CanDecideRequests
    @Transactional
    public void decide(Long id, boolean approved, String note) {
        lock();
        User actor = current.active();
        AccessRequest request = find(id);
        if (!decisionAllowed(actor, request)) deny();
        if (request.getStatus() != RequestStatus.SUBMITTED) {
            throw new BusinessException("Odluka je moguća samo za podnet zahtev.");
        }
        if ((!approved && (note == null || note.isBlank())) || (note != null && note.length() > 2000)) {
            throw new BusinessException("Odbijanje zahteva obrazloženje; dozvoljeno je najviše 2000 znakova.");
        }
        if (approved) request.approve(actor, note); else request.reject(actor, note);
        audit.request(actor, approved ? AuditAction.REQUEST_APPROVED : AuditAction.REQUEST_REJECTED, id);
    }

    @Transactional
    public void revoke(Long id) {
        lock();
        User actor = current.active();
        AccessRequest request = find(id);
        if (!same(actor, request.getRequester())) deny();
        if (request.getStatus() != RequestStatus.SUBMITTED && request.getStatus() != RequestStatus.APPROVED) {
            throw new BusinessException("Možete povući samo podnet ili odobren zahtev pre realizacije.");
        }
        request.revoke();
        audit.request(actor, AuditAction.REQUEST_REVOKED, id);
    }

    private boolean reader(User actor) {
        return has(actor, RoleName.IAM_ADMIN) || has(actor, RoleName.IT_SECURITY) || has(actor, RoleName.AUDITOR);
    }
    private boolean subordinate(User actor, AccessRequest request) {
        return has(actor, RoleName.MANAGER) && same(actor, request.getRequester().getManager());
    }
    private boolean decisionAllowed(User actor, AccessRequest request) {
        return !same(actor, request.getRequester()) && (has(actor, RoleName.IT_SECURITY) || subordinate(actor, request));
    }

    private Page<RequestView> search(Long owner, Long manager, String q, RequestStatus status, int page) {
        return requests.search(owner, manager, status, InputValidation.search(q),
            PageRequest.of(InputValidation.page(page), 20, Sort.by(Sort.Direction.DESC, "submittedAt", "id")))
            .map(this::view);
    }

    private AccessRequest find(Long id) {
        return requests.findById(id).orElseThrow(() -> new BusinessException("Zahtev nije dostupan."));
    }

    private RequestView view(AccessRequest r) {
        User actor = current.active();
        var grant = r.getStatus() == RequestStatus.COMPLETED ? grants.findByRequestId(r.getId()).orElse(null) : null;
        return new RequestView(r.getId(), r.getRequester().getUsername(), r.getResource().getName(),
            r.getJustification(), r.getStatus(), r.getSubmittedAt(),
            r.getDecidedBy() == null ? null : r.getDecidedBy().getUsername(), r.getDecidedAt(),
            r.getDecisionNote(), r.getRevokedAt(), r.getStatus() == RequestStatus.SUBMITTED && decisionAllowed(actor, r),
            same(actor, r.getRequester()) && (r.getStatus() == RequestStatus.SUBMITTED || r.getStatus() == RequestStatus.APPROVED),
            has(actor, RoleName.IAM_ADMIN) && r.getStatus() == RequestStatus.APPROVED
                && r.getRequester().getStatus() == AccountStatus.ACTIVE && r.getResource().isActive(),
            grant == null ? null : grant.getGrantedBy().getUsername(), grant == null ? null : grant.getGrantedAt());
    }

    // Same lock order as administrative mutations: user state first, then resources.
    // Also serializes duplicate submissions and fulfillment across application instances.
    private void lock() {
        jdbc.execute("select pg_advisory_xact_lock(201, 1)");
        jdbc.execute("select pg_advisory_xact_lock(201, 2)");
    }

    private boolean has(User user, RoleName role) {
        return user.getRoles().stream().anyMatch(r -> r.getName() == role);
    }
    private boolean same(User left, User right) {
        return left != null && right != null && Objects.equals(left.getId(), right.getId());
    }
    private void deny() { throw new AccessDeniedException("Nemate pravo pristupa ovom zahtevu."); }
}
