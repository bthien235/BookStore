package fit.hutech.giuaky_buithanhthien_3028.controllers;

import fit.hutech.giuaky_buithanhthien_3028.entities.Invoice;
import fit.hutech.giuaky_buithanhthien_3028.entities.User;
import fit.hutech.giuaky_buithanhthien_3028.enums.OrderStatus;
import fit.hutech.giuaky_buithanhthien_3028.services.OrderService;
import fit.hutech.giuaky_buithanhthien_3028.services.UserService;
import lombok.RequiredArgsConstructor;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.security.oauth2.core.user.OAuth2User;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

import java.time.LocalDate;

@Controller
@RequestMapping("/admin/orders")
@RequiredArgsConstructor
@PreAuthorize("hasAuthority('ADMIN')")
public class AdminOrderController {

    private final OrderService orderService;
    private final UserService userService;

    @GetMapping
    public String listOrders(@RequestParam(required = false) OrderStatus status,
                             @RequestParam(required = false) LocalDate fromDate,
                             @RequestParam(required = false) LocalDate toDate,
                             @RequestParam(required = false, defaultValue = "") String username,
                             Model model) {
        model.addAttribute("selectedStatus", status);
        model.addAttribute("fromDate", fromDate);
        model.addAttribute("toDate", toDate);
        model.addAttribute("username", username);
        model.addAttribute("orderStatuses", OrderStatus.values());
        return "book/admin-order-list";
    }

    @GetMapping("/{id}")
    public String orderDetail(@PathVariable String id, Model model) {
        Invoice invoice = orderService.getOrderForAdmin(id);
        model.addAttribute("invoice", invoice);
        model.addAttribute("timeline", orderService.getStatusTimeline(id));
        model.addAttribute("allowedTransitions", orderService.getAllowedTransitions(invoice));
        model.addAttribute("orderStatuses", OrderStatus.values());
        return "book/admin-order-detail";
    }

    @PostMapping("/{id}/status")
    public String updateOrderStatus(@PathVariable String id,
                                    @RequestParam OrderStatus targetStatus,
                                    @RequestParam(required = false, defaultValue = "") String note,
                                    RedirectAttributes redirectAttributes) {
        User admin = getCurrentUser();
        try {
            orderService.transitionStatus(id, targetStatus, admin.getUsername(), note);
            redirectAttributes.addFlashAttribute("orderMessage", "Cap nhat trang thai don hang thanh cong.");
        } catch (IllegalArgumentException e) {
            redirectAttributes.addFlashAttribute("orderError", e.getMessage());
        }
        return "redirect:/admin/orders/" + id;
    }

    private User getCurrentUser() {
        Authentication authentication = SecurityContextHolder.getContext().getAuthentication();
        Object principal = authentication.getPrincipal();

        if (principal instanceof User user) {
            return user;
        }

        if (principal instanceof UserDetails userDetails) {
            return userService.findByUsername(userDetails.getUsername())
                    .orElseThrow(() -> new IllegalArgumentException("Khong tim thay tai khoan hien tai."));
        }

        if (principal instanceof OAuth2User oAuth2User) {
            String email = oAuth2User.getAttribute("email");
            String username = (email != null && !email.isBlank()) ? email : oAuth2User.getName();
            return userService.findByUsername(username)
                    .orElseThrow(() -> new IllegalArgumentException("Khong tim thay tai khoan hien tai."));
        }

        if (principal instanceof String username && !"anonymousUser".equals(username)) {
            return userService.findByUsername(username)
                    .orElseThrow(() -> new IllegalArgumentException("Khong tim thay tai khoan hien tai."));
        }

        throw new IllegalArgumentException("Khong xac dinh duoc nguoi dung hien tai.");
    }
}
