package fit.hutech.giuaky_buithanhthien_3028.controllers;

import fit.hutech.giuaky_buithanhthien_3028.entities.Invoice;
import fit.hutech.giuaky_buithanhthien_3028.entities.User;
import fit.hutech.giuaky_buithanhthien_3028.enums.OrderStatus;
import fit.hutech.giuaky_buithanhthien_3028.services.OrderService;
import lombok.RequiredArgsConstructor;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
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

    @GetMapping
    public String listOrders(Model model) {
        Authentication authentication = SecurityContextHolder.getContext().getAuthentication();
        User currentUser = (User) authentication.getPrincipal();

        List<Invoice> invoices = orderService.getOrdersByUser(currentUser.getId());
        model.addAttribute("invoices", invoices);
        model.addAttribute("orderStatuses", OrderStatus.values());
        return "book/order-list";
    }

    @GetMapping("/{id}")
    public String viewOrderDetail(@PathVariable String id, Model model) {
        Authentication authentication = SecurityContextHolder.getContext().getAuthentication();
        User currentUser = (User) authentication.getPrincipal();

        Invoice invoice = orderService.getOrderOfUser(id, currentUser.getId());
        model.addAttribute("invoice", invoice);
        model.addAttribute("timeline", orderService.getStatusTimeline(id));
        model.addAttribute("canCancel", orderService.getAllowedTransitions(invoice).contains(OrderStatus.CANCELED));
        return "book/order-detail";
    }

    @PostMapping("/{id}/cancel")
    public String cancelOrder(@PathVariable String id, RedirectAttributes redirectAttributes) {
        Authentication authentication = SecurityContextHolder.getContext().getAuthentication();
        User currentUser = (User) authentication.getPrincipal();
        try {
            orderService.cancelOrderByUser(id, currentUser.getId(), currentUser.getUsername());
            redirectAttributes.addFlashAttribute("orderMessage", "Đã hủy đơn hàng thành công.");
        } catch (IllegalArgumentException e) {
            redirectAttributes.addFlashAttribute("orderError", e.getMessage());
        }
        return "redirect:/orders/" + id;
    }
}
