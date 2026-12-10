package rs.metropolitan.iam.audit.dto;

import java.time.LocalDate;
import rs.metropolitan.iam.audit.model.*;
import rs.metropolitan.iam.common.BusinessException;
import rs.metropolitan.iam.common.InputValidation;

public record AuditFilter(String q, AuditAction action, AuditSubjectType subjectType,
                          Long subjectId, LocalDate from, LocalDate to, int page) {
    public AuditFilter {
        q = InputValidation.search(q);
        if (page < 0 || page > 100000 || (subjectId != null && subjectId <= 0))
            throw new BusinessException("Broj stranice ili identifikator predmeta nije ispravan.");
        if ((from != null && (from.getYear() < 1900 || from.getYear() > 9998))
                || (to != null && (to.getYear() < 1900 || to.getYear() > 9998))
                || (from != null && to != null && from.isAfter(to)))
            throw new BusinessException("Period nije ispravan. Početni datum mora biti pre krajnjeg ili isti.");
    }
}
