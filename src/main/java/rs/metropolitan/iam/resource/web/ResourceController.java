package rs.metropolitan.iam.resource.web;

import jakarta.validation.Valid;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.validation.BindingResult;
import org.springframework.web.bind.WebDataBinder;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;
import rs.metropolitan.iam.common.BusinessException;
import rs.metropolitan.iam.resource.dto.*;
import rs.metropolitan.iam.resource.service.ResourceService;

@Controller
public class ResourceController {
    private final ResourceService service;
    public ResourceController(ResourceService service) { this.service = service; }

    @InitBinder("form")
    void bind(WebDataBinder binder) { binder.setAllowedFields("code", "name", "description"); }

    @GetMapping("/resources")
    String catalog(@RequestParam(defaultValue = "") String q, @RequestParam(defaultValue = "0") int page, Model model) {
        model.addAttribute("resources", service.active(q, page));
        model.addAttribute("admin", false); model.addAttribute("q", q);
        return "resources/list";
    }

    @GetMapping("/admin/resources")
    String list(@RequestParam(defaultValue = "") String q, @RequestParam(required = false) Boolean active,
                @RequestParam(defaultValue = "0") int page, Model model) {
        model.addAttribute("resources", service.searchAdmin(q, active, page));
        model.addAttribute("admin", true); model.addAttribute("q", q); model.addAttribute("active", active);
        return "resources/list";
    }

    @GetMapping("/admin/resources/new")
    String createForm(Model model) {
        model.addAttribute("form", new ResourceForm()); model.addAttribute("resourceId", null);
        return "resources/form";
    }

    @GetMapping("/admin/resources/{id}/edit")
    String edit(@PathVariable Long id, Model model) {
        ResourceView resource = service.getAdmin(id);
        ResourceForm form = new ResourceForm();
        form.setCode(resource.code()); form.setName(resource.name()); form.setDescription(resource.description());
        model.addAttribute("form", form); model.addAttribute("resourceId", id);
        return "resources/form";
    }

    @PostMapping("/admin/resources")
    String create(@Valid @ModelAttribute("form") ResourceForm form, BindingResult errors,
                  Model model, RedirectAttributes redirect) {
        model.addAttribute("resourceId", null);
        if (errors.hasErrors()) return "resources/form";
        try { service.create(form); }
        catch (BusinessException exception) {
            errors.reject("business", exception.getMessage()); return "resources/form";
        }
        redirect.addFlashAttribute("message", "Resurs je kreiran.");
        return "redirect:/admin/resources";
    }

    @PostMapping("/admin/resources/{id}")
    String update(@PathVariable Long id, @Valid @ModelAttribute("form") ResourceForm form,
                  BindingResult errors, Model model, RedirectAttributes redirect) {
        model.addAttribute("resourceId", id);
        if (errors.hasErrors()) return "resources/form";
        try { service.update(id, form); }
        catch (BusinessException exception) {
            errors.reject("business", exception.getMessage()); return "resources/form";
        }
        redirect.addFlashAttribute("message", "Resurs je sačuvan.");
        return "redirect:/admin/resources";
    }

    @PostMapping("/admin/resources/{id}/activate")
    String activate(@PathVariable Long id) { service.setActive(id, true); return "redirect:/admin/resources"; }

    @PostMapping("/admin/resources/{id}/deactivate")
    String deactivate(@PathVariable Long id) { service.setActive(id, false); return "redirect:/admin/resources"; }
}
