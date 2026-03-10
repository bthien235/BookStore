package fit.hutech.giuaky_buithanhthien_3028.controllers;

import fit.hutech.giuaky_buithanhthien_3028.dto.request.AuthenticationRequest;
import fit.hutech.giuaky_buithanhthien_3028.dto.response.AuthenticationResponse;
import fit.hutech.giuaky_buithanhthien_3028.entities.User;
import fit.hutech.giuaky_buithanhthien_3028.services.AuthenticationService;
import fit.hutech.giuaky_buithanhthien_3028.services.UserService;
import fit.hutech.giuaky_buithanhthien_3028.viewmodels.ChangePasswordVm;
import fit.hutech.giuaky_buithanhthien_3028.viewmodels.ForgotPasswordVm;
import fit.hutech.giuaky_buithanhthien_3028.viewmodels.ResetPasswordVm;
import fit.hutech.giuaky_buithanhthien_3028.viewmodels.UserProfileVm;
import jakarta.servlet.http.Cookie;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.servlet.http.HttpSession;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotNull;
import lombok.RequiredArgsConstructor;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.support.DefaultMessageSourceResolvable;
import org.springframework.security.core.Authentication;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.validation.BindingResult;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.ModelAttribute;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

import java.time.Instant;
import java.util.concurrent.ThreadLocalRandom;

@Controller
@RequestMapping("/")
@RequiredArgsConstructor
public class UserController {
    private static final String EMAIL_OTP_CODE_KEY = "account.email.otp.code";
    private static final String EMAIL_OTP_EXPIRE_AT_KEY = "account.email.otp.expireAt";
    private static final String EMAIL_OTP_VERIFIED_KEY = "account.email.otp.verified";
    private static final long EMAIL_OTP_TTL_SECONDS = 300;

    private final UserService userService;
    private final AuthenticationService authenticationService;

    @Value("${app.base-url:http://localhost:8080}")
    private String appBaseUrl;

    @GetMapping("/login")
    public String login() {
        return "user/login";
    }

    @GetMapping("/forgot-password")
    public String forgotPassword(Model model) {
        if (!model.containsAttribute("forgotPasswordForm")) {
            model.addAttribute("forgotPasswordForm", new ForgotPasswordVm());
        }
        return "user/forgot-password";
    }

    @PostMapping("/forgot-password")
    public String submitForgotPassword(@ModelAttribute("forgotPasswordForm") ForgotPasswordVm forgotPasswordForm,
                                       RedirectAttributes redirectAttributes) {
        try {
            userService.requestPasswordReset(forgotPasswordForm.getIdentity(), appBaseUrl);
        } catch (Exception ignored) {
            // Always return the same response message for both success and failure cases.
        }
        redirectAttributes.addFlashAttribute("forgotMessage",
                "Hệ thống đã gửi email hướng dẫn đặt lại mật khẩu.");
        return "redirect:/forgot-password";
    }

    @GetMapping("/reset-password")
    public String resetPassword(@RequestParam(required = false) String token, Model model) {
        if (!model.containsAttribute("resetPasswordForm")) {
            ResetPasswordVm vm = new ResetPasswordVm();
            vm.setToken(token);
            model.addAttribute("resetPasswordForm", vm);
        }
        if (!userService.isResetTokenValid(token)) {
            model.addAttribute("tokenError", "Liên kết đặt lại mật khẩu không hợp lệ hoặc đã hết hạn.");
        }
        return "user/reset-password";
    }

    @PostMapping("/reset-password")
    public String submitResetPassword(@ModelAttribute("resetPasswordForm") ResetPasswordVm resetPasswordForm,
                                      RedirectAttributes redirectAttributes) {
        try {
            userService.resetPassword(
                    resetPasswordForm.getToken(),
                    resetPasswordForm.getNewPassword(),
                    resetPasswordForm.getConfirmPassword()
            );
            redirectAttributes.addFlashAttribute("successMessage", "Đặt lại mật khẩu thành công. Vui lòng đăng nhập lại.");
            return "redirect:/login";
        } catch (IllegalArgumentException e) {
            redirectAttributes.addFlashAttribute("resetError", e.getMessage());
            redirectAttributes.addFlashAttribute("resetPasswordForm", resetPasswordForm);
            return "redirect:/reset-password?token=" + (resetPasswordForm.getToken() == null ? "" : resetPasswordForm.getToken());
        }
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
            userService.updatePhone(currentUserOpt.get().getUsername(), profileForm.getPhone());
            redirectAttributes.addFlashAttribute("profileMessage", "Cập nhật số điện thoại thành công.");
        } catch (IllegalArgumentException e) {
            redirectAttributes.addFlashAttribute("profileError", e.getMessage());
        }
        return "redirect:/account/settings";
    }

    @PostMapping("/account/email/send-otp")
    public String sendEmailOtp(Authentication authentication,
                               HttpSession session,
                               RedirectAttributes redirectAttributes) {
        var currentUserOpt = userService.resolveCurrentUser(authentication);
        if (currentUserOpt.isEmpty()) {
            return "redirect:/login";
        }

        try {
            String otpCode = String.format("%06d", ThreadLocalRandom.current().nextInt(0, 1_000_000));
            userService.sendEmailChangeOtp(currentUserOpt.get().getUsername(), otpCode);
            session.setAttribute(EMAIL_OTP_CODE_KEY, otpCode);
            session.setAttribute(EMAIL_OTP_EXPIRE_AT_KEY, Instant.now().plusSeconds(EMAIL_OTP_TTL_SECONDS).toEpochMilli());
            session.setAttribute(EMAIL_OTP_VERIFIED_KEY, Boolean.FALSE);
            redirectAttributes.addFlashAttribute("emailOtpMessage", "Đã gửi OTP về email cũ. Vui lòng kiểm tra hộp thư.");
        } catch (IllegalArgumentException e) {
            clearEmailOtpSession(session);
            redirectAttributes.addFlashAttribute("emailOtpError", e.getMessage());
        }

        return "redirect:/account/settings";
    }

    @PostMapping("/account/email/verify-otp")
    public String verifyEmailOtp(@RequestParam("otpCode") String otpCode,
                                 HttpSession session,
                                 RedirectAttributes redirectAttributes) {
        String expectedOtp = (String) session.getAttribute(EMAIL_OTP_CODE_KEY);
        Long expireAt = (Long) session.getAttribute(EMAIL_OTP_EXPIRE_AT_KEY);

        if (expectedOtp == null || expireAt == null || Instant.now().toEpochMilli() > expireAt) {
            clearEmailOtpSession(session);
            redirectAttributes.addFlashAttribute("emailOtpError", "OTP đã hết hạn. Vui lòng gửi lại mã mới.");
            return "redirect:/account/settings";
        }

        if (otpCode == null || !otpCode.trim().equals(expectedOtp)) {
            redirectAttributes.addFlashAttribute("emailOtpError", "OTP không đúng. Vui lòng thử lại.");
            return "redirect:/account/settings";
        }

        session.setAttribute(EMAIL_OTP_VERIFIED_KEY, Boolean.TRUE);
        redirectAttributes.addFlashAttribute("emailOtpMessage", "Xác thực OTP thành công. Bạn có thể nhập email mới.");
        return "redirect:/account/settings";
    }

    @PostMapping("/account/email/update")
    public String updateEmail(@RequestParam("newEmail") String newEmail,
                              Authentication authentication,
                              HttpSession session,
                              RedirectAttributes redirectAttributes) {
        var currentUserOpt = userService.resolveCurrentUser(authentication);
        if (currentUserOpt.isEmpty()) {
            return "redirect:/login";
        }

        boolean verified = Boolean.TRUE.equals(session.getAttribute(EMAIL_OTP_VERIFIED_KEY));
        if (!verified) {
            redirectAttributes.addFlashAttribute("emailChangeError", "Bạn cần xác thực OTP trước khi đổi email.");
            return "redirect:/account/settings";
        }

        try {
            userService.updateEmail(currentUserOpt.get().getUsername(), newEmail);
            clearEmailOtpSession(session);
            redirectAttributes.addFlashAttribute("emailChangeMessage", "Đổi email thành công.");
        } catch (IllegalArgumentException e) {
            redirectAttributes.addFlashAttribute("emailChangeError", e.getMessage());
        }

        return "redirect:/account/settings";
    }

    @PostMapping("/account/email/cancel")
    public String cancelEmailChange(HttpSession session, RedirectAttributes redirectAttributes) {
        clearEmailOtpSession(session);
        redirectAttributes.addFlashAttribute("emailOtpMessage", "Đã hủy quy trình đổi email.");
        return "redirect:/account/settings";
    }

    @PostMapping("/account/change-password")
    public String changePassword(@ModelAttribute("changePasswordForm") ChangePasswordVm changePasswordForm,
                                 Authentication authentication,
                                 RedirectAttributes redirectAttributes) {
        var currentUserOpt = userService.resolveCurrentUser(authentication);
        if (currentUserOpt.isEmpty()) {
            return "redirect:/login";
        }
        try {
            userService.changePassword(
                    currentUserOpt.get().getUsername(),
                    changePasswordForm.getCurrentPassword(),
                    changePasswordForm.getNewPassword(),
                    changePasswordForm.getConfirmPassword()
            );
            redirectAttributes.addFlashAttribute("passwordMessage", "Đổi mật khẩu thành công.");
        } catch (IllegalArgumentException e) {
            redirectAttributes.addFlashAttribute("passwordError", e.getMessage());
        }
        return "redirect:/account/settings";
    }

    @GetMapping("/account/settings")
    public String settings(Authentication authentication, HttpSession session, Model model) {
        var currentUserOpt = userService.resolveCurrentUser(authentication);
        if (currentUserOpt.isEmpty()) {
            return "redirect:/login";
        }

        model.addAttribute("currentUser", currentUserOpt.get());
        model.addAttribute("profileForm", UserProfileVm.from(currentUserOpt.get()));
        model.addAttribute("changePasswordForm", new ChangePasswordVm());
        model.addAttribute("emailOtpSent", session.getAttribute(EMAIL_OTP_CODE_KEY) != null);
        model.addAttribute("emailOtpVerified", Boolean.TRUE.equals(session.getAttribute(EMAIL_OTP_VERIFIED_KEY)));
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

    private void clearEmailOtpSession(HttpSession session) {
        session.removeAttribute(EMAIL_OTP_CODE_KEY);
        session.removeAttribute(EMAIL_OTP_EXPIRE_AT_KEY);
        session.removeAttribute(EMAIL_OTP_VERIFIED_KEY);
    }
}
