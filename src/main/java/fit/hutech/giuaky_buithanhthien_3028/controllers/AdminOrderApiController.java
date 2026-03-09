package fit.hutech.giuaky_buithanhthien_3028.controllers;

import fit.hutech.giuaky_buithanhthien_3028.enums.OrderStatus;
import fit.hutech.giuaky_buithanhthien_3028.services.OrderService;
import fit.hutech.giuaky_buithanhthien_3028.viewmodels.AdminOrderListItemVm;
import lombok.RequiredArgsConstructor;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.time.LocalDate;
import java.util.List;

@RestController
@RequestMapping("/api/admin/orders")
@RequiredArgsConstructor
@PreAuthorize("hasAuthority('ADMIN')")
public class AdminOrderApiController {
    private final OrderService orderService;

    @GetMapping
    public List<AdminOrderListItemVm> getOrders(@RequestParam(required = false) OrderStatus status,
                                                @RequestParam(required = false) LocalDate fromDate,
                                                @RequestParam(required = false) LocalDate toDate,
                                                @RequestParam(required = false, defaultValue = "") String username) {
        return orderService.searchAdminOrders(status, fromDate, toDate, username).stream()
                .map(AdminOrderListItemVm::from)
                .toList();
    }
}
