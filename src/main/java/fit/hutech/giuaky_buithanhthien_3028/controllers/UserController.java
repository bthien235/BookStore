package fit.hutech.giuaky_buithanhthien_3028.controllers;

import fit.hutech.giuaky_buithanhthien_3028.dto.request.AuthenticationRequest;
import fit.hutech.giuaky_buithanhthien_3028.dto.response.AuthenticationResponse;
import fit.hutech.giuaky_buithanhthien_3028.services.AuthenticationService;
import fit.hutech.giuaky_buithanhthien_3028.entities.User;
import fit.hutech.giuaky_buithanhthien_3028.services.UserService;
import fit.hutech.giuaky_buithanhthien_3028.viewmodels.UserProfileVm;
import jakarta.servlet.http.Cookie;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotNull;
import lombok.RequiredArgsConstructor;
import org.springframework.context.support.DefaultMessageSourceResolvable;
import org.springframework.security.core.Authentication;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.validation.BindingResult;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.ModelAttribute;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

@Controller
@RequestMapping("/")
@RequiredArgsConstructor
public class UserController {
    private final UserService userService;
    private final AuthenticationService authenticationService;

    @GetMapping("/login")
    public String login() {
        return "user/login";
    }

    @PostMapping("/login")
    public String login(String username, String password, HttpServletResponse response) {
        AuthenticationResponse authResponse = authenticationService.authenticate(
                AuthenticationRequest.builder()
                        .username(username)
                        .password(password)
                        .build());

        if (!Boolean.TRUE.equals(authResponse.getIsAuthenticated()) || authResponse.getToken() == null) {
            return "redirect:/login?error";
        }

        Cookie cookie = new Cookie("access_token", authResponse.getToken());
        cookie.setHttpOnly(true);
        cookie.setPath("/");
        response.addCookie(cookie);

        return "redirect:/";
    }

    @PostMapping("/account/profile")
    public String updateProfile(@ModelAttribute("profileForm") UserProfileVm profileForm,
                                Authentication authentication,
                                RedirectAttributes redirectAttributes) {
        var currentUserOpt = userService.resolveCurrentUser(authentication);
        if (currentUserOpt.isEmpty()) {
            return "redirect:/login";
        }
        try {
            userService.updateProfile(
                    currentUserOpt.get().getUsername(),
                    profileForm.getEmail(),
                    profileForm.getPhone()
            );
            redirectAttributes.addFlashAttribute("profileMessage", "Cập nhật thông tin thành công.");
        } catch (IllegalArgumentException e) {
            redirectAttributes.addFlashAttribute("profileError", e.getMessage());
        }
        return "redirect:/account/settings";
    }

    @GetMapping("/account/settings")
    public String settings(Authentication authentication, Model model) {
        var currentUserOpt = userService.resolveCurrentUser(authentication);
        if (currentUserOpt.isEmpty()) {
            return "redirect:/login";
        }
        model.addAttribute("currentUser", currentUserOpt.get());
        model.addAttribute("profileForm", UserProfileVm.from(currentUserOpt.get()));
        return "user/settings";
    }

    @GetMapping("/register")
    public String register(@NotNull Model model) {
        model.addAttribute("user", new User());
        return "user/register";
    }

    @PostMapping("/register")
    public String register(
            @Valid @ModelAttribute("user") User user,
            @NotNull BindingResult bindingResult,
            Model model) {
        if (bindingResult.hasErrors()) {
            var errors = bindingResult.getAllErrors()
                    .stream()
                    .map(DefaultMessageSourceResolvable::getDefaultMessage)
                    .toArray(String[]::new);
            model.addAttribute("errors", errors);
            return "user/register";
        }
        try {
            userService.save(user);
            userService.setDefaultRole(user.getUsername());
        } catch (RuntimeException e) {
            model.addAttribute("error", e.getMessage());
            return "user/register";
        }
        return "redirect:/login";
    }

}
