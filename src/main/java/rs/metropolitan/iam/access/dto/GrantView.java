package rs.metropolitan.iam.access.dto;

import java.time.Instant;

public record GrantView(Long id, Long requestId, String requester, String resource,
                        String grantedBy, Instant grantedAt) {}
