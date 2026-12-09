package rs.metropolitan.iam.identity.dto;

import java.util.List;
import java.util.Set;
import rs.metropolitan.iam.identity.model.AccountStatus;

public record UserView(Long id, String username, String email, String fullName,
                       AccountStatus status, Long managerId, String managerName,
                       Set<Long> roleIds, List<String> roles) {}
