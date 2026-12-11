package rs.metropolitan.iam.web;

import jakarta.servlet.http.HttpServletRequest;
import java.util.*;
import org.springframework.security.core.Authentication;
import org.springframework.stereotype.Controller;
import org.springframework.web.bind.annotation.*;
import rs.metropolitan.iam.security.PortalUserDetails;

/** Presentation only. Every destination still enforces its own authorization. */
@ControllerAdvice(annotations = Controller.class)
public class UiModelAdvice {
    public record NavItem(String path, String label, String icon, boolean active) {}
    public record UiUser(String username, String fullName, List<String> roles, List<NavItem> navigation) {}

    @ModelAttribute("ui")
    public UiUser ui(Authentication authentication, HttpServletRequest request) {
        if (authentication == null || !(authentication.getPrincipal() instanceof PortalUserDetails principal))
            return new UiUser("", "", List.of(), List.of());
        List<String> roles = principal.getAuthorities().stream()
            .map(a -> a.getAuthority().replaceFirst("^ROLE_", "")).sorted().toList();
        String path = request.getRequestURI().substring(request.getContextPath().length());
        List<NavItem> nav = new ArrayList<>();
        add(nav, path, "/dashboard", "Početna stranica", "grid");
        add(nav, path, "/resources", "Katalog resursa", "resource");
        add(nav, path, "/requests/new", "Novi zahtev", "plus");
        add(nav, path, "/requests/mine", "Moji zahtevi", "file");
        if (roles.contains("MANAGER")) add(nav, path, "/manager/requests", "Zahtevi podređenih", "users");
        if (roles.contains("IAM_ADMIN")) {
            add(nav, path, "/admin/requests", "Realizacija zahteva", "check");
            add(nav, path, "/admin/grants", "Dodeljeni pristupi", "shield");
            add(nav, path, "/admin/users", "Korisnici", "users");
            add(nav, path, "/admin/resources", "Administracija resursa", "resource");
        }
        if (roles.stream().anyMatch(r -> Set.of("IAM_ADMIN", "IT_SECURITY", "AUDITOR").contains(r))) {
            add(nav, path, "/requests/all", "Svi zahtevi", "file");
            add(nav, path, "/audit", "Audit istorija", "activity");
            add(nav, path, "/statistics", "Statistika", "chart");
        }
        return new UiUser(principal.getUsername(), principal.getFullName(), roles, List.copyOf(nav));
    }
    private void add(List<NavItem> nav, String current, String path, String label, String icon) {
        nav.add(new NavItem(path, label, icon, current.equals(path) || current.startsWith(path + "/")));
    }
}
