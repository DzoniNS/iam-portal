package rs.metropolitan.iam.access.dto;

import java.time.Instant;
import rs.metropolitan.iam.access.model.RequestStatus;

public record RequestView(Long id, String requester, String resource, String justification,
                          RequestStatus status, Instant submittedAt, String decidedBy, Instant decidedAt) {}
