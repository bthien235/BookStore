package fit.hutech.giuaky_buithanhthien_3028.controllers;

import fit.hutech.giuaky_buithanhthien_3028.entities.Invoice;
import fit.hutech.giuaky_buithanhthien_3028.entities.User;
import fit.hutech.giuaky_buithanhthien_3028.repositories.IInvoiceRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;

import java.util.List;

@Controller
@RequestMapping("/orders")
@RequiredArgsConstructor
public class OrderController {

    private final IInvoiceRepository invoiceRepository;

    @GetMapping
    public String listOrders(Model model) {
        // Lấy user hiện tại từ SecurityContext
        Authentication authentication = SecurityContextHolder.getContext().getAuthentication();
        User currentUser = (User) authentication.getPrincipal();
        
        // Chỉ lấy đơn hàng của user hiện tại
        List<Invoice> invoices = invoiceRepository.findByUserIdOrderByInvoiceDateDesc(currentUser.getId());
        model.addAttribute("invoices", invoices);
        return "book/order-list";
    }

    @GetMapping("/{id}")
    public String viewOrderDetail(@PathVariable String id, Model model) {
        Authentication authentication = SecurityContextHolder.getContext().getAuthentication();
        User currentUser = (User) authentication.getPrincipal();
        
        Invoice invoice = invoiceRepository.findById(id)
                .orElseThrow(() -> new RuntimeException("Order not found"));
        
        // Kiểm tra đơn hàng có thuộc về user hiện tại không
        if (invoice.getUser() == null || !invoice.getUser().getId().equals(currentUser.getId())) {
            throw new RuntimeException("You don't have permission to view this order");
        }
        
        model.addAttribute("invoice", invoice);
        return "book/order-detail";
    }
}
