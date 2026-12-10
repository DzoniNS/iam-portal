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

    private void filters(Model model, String title, String q, RequestStatus status, String path) {
        model.addAttribute("title", title); model.addAttribute("q", q); model.addAttribute("status", status);
        model.addAttribute("statuses", RequestStatus.values()); model.addAttribute("path", path);
    }
}
