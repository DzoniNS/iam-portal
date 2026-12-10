package rs.metropolitan.iam.audit.web;

import java.time.LocalDate;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.*;
import rs.metropolitan.iam.audit.dto.AuditFilter;
import rs.metropolitan.iam.audit.model.*;
import rs.metropolitan.iam.audit.service.AuditService;

@Controller
public class AuditController {
    private final AuditService service;
    public AuditController(AuditService service) { this.service = service; }

    @GetMapping("/audit")
    String list(@RequestParam(defaultValue = "") String q,
                @RequestParam(required = false) AuditAction action,
                @RequestParam(required = false) AuditSubjectType subjectType,
                @RequestParam(required = false) Long subjectId,
                @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate from,
                @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate to,
                @RequestParam(defaultValue = "0") int page, Model model) {
        var filter = new AuditFilter(q, action, subjectType, subjectId, from, to, page);
        model.addAttribute("filter", filter); model.addAttribute("entries", service.search(filter));
        model.addAttribute("actions", AuditAction.values()); model.addAttribute("types", AuditSubjectType.values());
        return "audit/list";
    }
}
