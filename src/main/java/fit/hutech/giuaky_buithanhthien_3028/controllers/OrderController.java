package fit.hutech.giuaky_buithanhthien_3028.controllers;

import fit.hutech.giuaky_buithanhthien_3028.entities.Invoice;
import fit.hutech.giuaky_buithanhthien_3028.entities.User;
import fit.hutech.giuaky_buithanhthien_3028.enums.OrderStatus;
import fit.hutech.giuaky_buithanhthien_3028.services.OrderService;
import fit.hutech.giuaky_buithanhthien_3028.services.UserService;
import lombok.RequiredArgsConstructor;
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
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

import java.util.List;

@Controller
@RequestMapping("/orders")
@RequiredArgsConstructor
public class OrderController {

    private final OrderService orderService;
    private final UserService userService;

    @GetMapping
    public String listOrders(Model model) {
        User currentUser = getCurrentUser();
        List<Invoice> invoices = orderService.getOrdersByUser(currentUser.getId());
        model.addAttribute("invoices", invoices);
        model.addAttribute("orderStatuses", OrderStatus.values());
        return "book/order-list";
    }

    @GetMapping("/{id}")
    public String viewOrderDetail(@PathVariable String id, Model model) {
        User currentUser = getCurrentUser();
        Invoice invoice = orderService.getOrderOfUser(id, currentUser.getId());
        model.addAttribute("invoice", invoice);
        model.addAttribute("timeline", orderService.getStatusTimeline(id));
        model.addAttribute("canCancel", orderService.getAllowedTransitions(invoice).contains(OrderStatus.CANCELED));
        return "book/order-detail";
    }

    @PostMapping("/{id}/cancel")
    public String cancelOrder(@PathVariable String id, RedirectAttributes redirectAttributes) {
        User currentUser = getCurrentUser();
        try {
            orderService.cancelOrderByUser(id, currentUser.getId(), currentUser.getUsername());
            redirectAttributes.addFlashAttribute("orderMessage", "Da huy don hang thanh cong.");
        } catch (IllegalArgumentException e) {
            redirectAttributes.addFlashAttribute("orderError", e.getMessage());
        }
        return "redirect:/orders/" + id;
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
