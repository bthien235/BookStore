package fit.hutech.giuaky_buithanhthien_3028.viewmodels;

import fit.hutech.giuaky_buithanhthien_3028.entities.Invoice;
import fit.hutech.giuaky_buithanhthien_3028.enums.OrderStatus;

import java.util.Date;

public record AdminOrderListItemVm(
        String id,
        String username,
        Date invoiceDate,
        String paymentMethod,
        String paymentStatus,
        OrderStatus orderStatus,
        Double totalPrice
) {
    public static AdminOrderListItemVm from(Invoice invoice) {
        String username = invoice.getUser() != null ? invoice.getUser().getUsername() : null;
        return new AdminOrderListItemVm(
                invoice.getId(),
                username,
                invoice.getInvoiceDate(),
                invoice.getPaymentMethod(),
                invoice.getPaymentStatus(),
                invoice.getOrderStatus(),
                invoice.getPrice()
        );
    }
}
