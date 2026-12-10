package rs.metropolitan.iam.access.web;

import jakarta.validation.Valid;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.validation.BindingResult;
import org.springframework.web.bind.WebDataBinder;
import org.springframework.web.bind.annotation.*;
import rs.metropolitan.iam.access.dto.RequestForm;
import rs.metropolitan.iam.access.model.RequestStatus;
import rs.metropolitan.iam.access.service.RequestService;
import rs.metropolitan.iam.common.BusinessException;

@Controller
public class RequestController {
    private final RequestService service;
    public RequestController(RequestService service) { this.service = service; }

    @InitBinder("form")
    void bind(WebDataBinder binder) { binder.setAllowedFields("resourceId", "justification"); }

    @GetMapping("/requests/new")
    String create(@RequestParam(required = false) Long resourceId, Model model) {
        var form = new RequestForm(); form.setResourceId(resourceId);
        model.addAttribute("form", form);
        return form(model);
    }

    @PostMapping("/requests")
    String submit(@Valid @ModelAttribute("form") RequestForm form, BindingResult errors, Model model) {
        if (errors.hasErrors()) return form(model);
        try { return "redirect:/requests/" + service.submit(form); }
        catch (BusinessException e) { errors.reject("business", e.getMessage()); return form(model); }
    }

    private String form(Model model) {
        model.addAttribute("resources", service.activeResources());
        return "requests/form";
    }

    @GetMapping("/requests/mine")
    String mine(@RequestParam(defaultValue = "") String q, @RequestParam(required = false) RequestStatus status,
                @RequestParam(defaultValue = "0") int page, Model model) {
        model.addAttribute("requests", service.mine(q, status, page));
        filters(model, "Moji zahtevi", q, status, "/requests/mine");
        return "requests/list";
    }

    @GetMapping("/requests/{id}")
    String details(@PathVariable Long id, Model model) {
        model.addAttribute("request", service.get(id));
        return "requests/details";
    }

    @GetMapping("/manager/requests")
    String subordinates(@RequestParam(defaultValue = "") String q, @RequestParam(required = false) RequestStatus status,
                        @RequestParam(defaultValue = "0") int page, Model model) {
        model.addAttribute("requests", service.subordinates(q, status, page));
        filters(model, "Zahtevi podređenih", q, status, "/manager/requests");
        return "requests/list";
    }

    @GetMapping("/requests/all")
    String all(@RequestParam(defaultValue = "") String q, @RequestParam(required = false) RequestStatus status,
               @RequestParam(defaultValue = "0") int page, Model model) {
        model.addAttribute("requests", service.all(q, status, page));
        filters(model, "Svi zahtevi", q, status, "/requests/all");
        return "requests/list";
    }

    @PostMapping("/requests/{id}/approve")
    String approve(@PathVariable Long id, @RequestParam(defaultValue = "") String note) {
        service.decide(id, true, note); return "redirect:/requests/" + id;
    }

    @GetMapping("/admin/requests")
    String pending(@RequestParam(defaultValue = "") String q, @RequestParam(defaultValue = "0") int page, Model model) {
        model.addAttribute("requests", service.pending(q, page));
        filters(model, "Zahtevi za realizaciju", q, RequestStatus.APPROVED, "/admin/requests");
        model.addAttribute("statuses", new RequestStatus[]{RequestStatus.APPROVED});
        return "requests/list";
    }

    @GetMapping("/admin/grants")
    String grants(@RequestParam(defaultValue = "") String q, @RequestParam(defaultValue = "0") int page, Model model) {
        model.addAttribute("grants", service.grants(q, page)); model.addAttribute("q", q);
        return "requests/grants";
    }

    @PostMapping("/requests/{id}/complete")
    String complete(@PathVariable Long id) { service.complete(id); return "redirect:/requests/" + id; }

    @PostMapping("/requests/{id}/reject")
    String reject(@PathVariable Long id, @RequestParam(defaultValue = "") String note) {
        service.decide(id, false, note); return "redirect:/requests/" + id;
    }

    @PostMapping("/requests/{id}/revoke")
    String revoke(@PathVariable Long id) {
        service.revoke(id); return "redirect:/requests/" + id;
    }

    private void filters(Model model, String title, String q, RequestStatus status, String path) {
        model.addAttribute("title", title); model.addAttribute("q", q); model.addAttribute("status", status);
        model.addAttribute("statuses", RequestStatus.values()); model.addAttribute("path", path);
    }
}
