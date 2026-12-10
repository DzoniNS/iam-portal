package rs.metropolitan.iam.identity.service;

import java.util.HashSet;
import java.util.Set;
import rs.metropolitan.iam.common.BusinessException;
import rs.metropolitan.iam.identity.model.*;

public final class UserRules {
    private UserRules() {}

    public static void hierarchy(User target, User manager) {
        Set<Long> visited = new HashSet<>();
        while (manager != null) {
            if (manager == target || (target.getId() != null && target.getId().equals(manager.getId()))
                    || !visited.add(manager.getId())) {
                throw new BusinessException("Hijerarhija rukovodilaca ne sme sadržati ciklus.");
            }
            manager = manager.getManager();
        }
    }

    public static void administrator(User target, Long actorId, boolean remainsAdmin,
                                     boolean remainsActive, long activeAdmins) {
        boolean wasAdmin = target.getRoles().stream().anyMatch(role -> role.getName() == RoleName.IAM_ADMIN);
        if (wasAdmin && target.getStatus() == AccountStatus.ACTIVE
                && (!remainsAdmin || !remainsActive) && activeAdmins <= 1) {
            throw new BusinessException("Mora ostati najmanje jedan aktivan IAM administrator.");
        }
        if (target.getId().equals(actorId) && (!remainsActive || !remainsAdmin)) {
            throw new BusinessException("Ne možete deaktivirati sebe ili ukloniti sopstvenu ulogu IAM administratora.");
        }
    }
}
