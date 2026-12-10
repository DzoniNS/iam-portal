package rs.metropolitan.iam.reporting.web;

import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import rs.metropolitan.iam.reporting.service.*;

@Controller
public class ReportingController {
    private final DashboardService dashboard;
    private final StatisticsService statistics;
    public ReportingController(DashboardService dashboard, StatisticsService statistics) {
        this.dashboard = dashboard; this.statistics = statistics;
    }
    @GetMapping("/dashboard")
    String dashboard(Model model) {
        var view = dashboard.get(); model.addAttribute("dashboard", view);
        model.addAttribute("username", view.username()); model.addAttribute("fullName", view.fullName());
        model.addAttribute("roles", view.roles());
        return "dashboard";
    }
    @GetMapping("/statistics")
    String statistics(Model model) { model.addAttribute("stats", statistics.global()); return "statistics"; }
}
