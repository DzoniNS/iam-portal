package rs.metropolitan.iam.identity.web;

import jakarta.validation.Valid;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.validation.BindingResult;
import org.springframework.web.bind.WebDataBinder;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;
import rs.metropolitan.iam.common.BusinessException;
import rs.metropolitan.iam.identity.dto.*;
import rs.metropolitan.iam.identity.model.AccountStatus;
import rs.metropolitan.iam.identity.service.UserService;

@Controller
@RequestMapping("/admin/users")
public class UserController {
    private final UserService service;
    public UserController(UserService service) { this.service = service; }

    @InitBinder("form")
    void bind(WebDataBinder binder) {
        binder.setAllowedFields("username", "email", "fullName", "roleIds", "managerId");
    }

    @GetMapping
    String list(@RequestParam(defaultValue = "") String q, @RequestParam(required = false) AccountStatus status,
                @RequestParam(required = false) Long roleId, @RequestParam(defaultValue = "0") int page, Model model) {
        model.addAttribute("users", service.search(q, status, roleId, page));
        model.addAttribute("roleOptions", service.roles());
        model.addAttribute("q", q);
        model.addAttribute("status", status);
        model.addAttribute("roleId", roleId);
        return "users/list";
    }

    @GetMapping("/new")
    String newUser(Model model) {
        model.addAttribute("form", new UserForm());
        return form(model, null);
    }

    @PostMapping
    String create(@Valid @ModelAttribute("form") UserForm data, BindingResult errors,
                  @RequestParam(defaultValue = "") String password, Model model, RedirectAttributes redirect) {
        if (errors.hasErrors()) return form(model, null);
        try {
            service.create(data, password);
        } catch (BusinessException exception) {
            errors.reject("business", exception.getMessage());
            return form(model, null);
        }
        redirect.addFlashAttribute("message", "Korisnik je kreiran.");
        return "redirect:/admin/users";
    }

    @GetMapping("/{id}/edit")
    String edit(@PathVariable Long id, Model model) {
        UserView user = service.get(id);
        UserForm form = new UserForm();
        form.setUsername(user.username());
        form.setEmail(user.email());
        form.setFullName(user.fullName());
        form.setManagerId(user.managerId());
        form.setRoleIds(user.roleIds());
        model.addAttribute("form", form);
        return form(model, id);
    }

    @PostMapping("/{id}")
    String update(@PathVariable Long id, @Valid @ModelAttribute("form") UserForm data,
                  BindingResult errors, Model model, RedirectAttributes redirect) {
        if (errors.hasErrors()) return form(model, id);
        try {
            service.update(id, data);
        } catch (BusinessException exception) {
            errors.reject("business", exception.getMessage());
            return form(model, id);
        }
        redirect.addFlashAttribute("message", "Korisnički podaci su sačuvani.");
        return "redirect:/admin/users";
    }

    @PostMapping("/{id}/activate")
    String activate(@PathVariable Long id) { service.setActive(id, true); return "redirect:/admin/users"; }

    @PostMapping("/{id}/deactivate")
    String deactivate(@PathVariable Long id) { service.setActive(id, false); return "redirect:/admin/users"; }

    @PostMapping("/{id}/password")
    String password(@PathVariable Long id, @RequestParam String password, RedirectAttributes redirect) {
        service.resetPassword(id, password);
        redirect.addFlashAttribute("message", "Lozinka je resetovana.");
        return "redirect:/admin/users/" + id + "/edit";
    }

    private String form(Model model, Long id) {
        model.addAttribute("userId", id);
        model.addAttribute("roleOptions", service.roles());
        model.addAttribute("managerOptions", service.managers());
        return "users/form";
    }
}
