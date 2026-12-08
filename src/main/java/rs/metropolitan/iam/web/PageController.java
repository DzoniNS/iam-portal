package rs.metropolitan.iam.web;

import jakarta.servlet.http.HttpServletResponse;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import rs.metropolitan.iam.security.PortalUserDetails;

@Controller
public class PageController {
    @GetMapping("/login")
    public String login() { return "login"; }

    @GetMapping("/")
    public String home() { return "redirect:/dashboard"; }

    @GetMapping("/dashboard")
    public String dashboard(@AuthenticationPrincipal PortalUserDetails user, Model model) {
        model.addAttribute("fullName", user.getFullName());
        model.addAttribute("username", user.getUsername());
        model.addAttribute("roles", user.getAuthorities().stream()
            .map(authority -> authority.getAuthority().replaceFirst("^ROLE_", "")).sorted().toList());
        return "dashboard";
    }

    // Security forwards retain the original method (including POST/DELETE).
    @RequestMapping("/access-denied")
    public String accessDenied(HttpServletResponse response) {
        response.setStatus(HttpServletResponse.SC_FORBIDDEN);
        return "access-denied";
    }
}
