package fit.hutech.giuaky_buithanhthien_3028.controllers;

import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.stereotype.Controller;
import org.springframework.web.bind.annotation.GetMapping;

@Controller
@PreAuthorize("hasAuthority('ADMIN')")
public class AdminHomeController {

    @GetMapping("/admin")
    public String redirectToDashboard() {
        return "redirect:/admin/dashboard";
    }
}
