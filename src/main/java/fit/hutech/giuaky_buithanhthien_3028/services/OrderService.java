package fit.hutech.giuaky_buithanhthien_3028.services;

import fit.hutech.giuaky_buithanhthien_3028.entities.Invoice;
import fit.hutech.giuaky_buithanhthien_3028.entities.InvoiceStatusHistory;
import fit.hutech.giuaky_buithanhthien_3028.entities.ItemInvoice;
import fit.hutech.giuaky_buithanhthien_3028.enums.OrderStatus;
import fit.hutech.giuaky_buithanhthien_3028.repositories.IBookRepository;
import fit.hutech.giuaky_buithanhthien_3028.repositories.IInvoiceRepository;
import fit.hutech.giuaky_buithanhthien_3028.repositories.IInvoiceStatusHistoryRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.util.Date;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

@Service
@RequiredArgsConstructor
@Transactional(rollbackFor = {Exception.class, Throwable.class})
public class OrderService {
    private static final Map<OrderStatus, Set<OrderStatus>> ALLOWED_TRANSITIONS = new EnumMap<>(OrderStatus.class);

    static {
        ALLOWED_TRANSITIONS.put(OrderStatus.PENDING, Set.of(OrderStatus.CONFIRMED, OrderStatus.CANCELED));
        ALLOWED_TRANSITIONS.put(OrderStatus.CONFIRMED, Set.of(OrderStatus.PROCESSING, OrderStatus.CANCELED));
        ALLOWED_TRANSITIONS.put(OrderStatus.PROCESSING, Set.of(OrderStatus.SHIPPING, OrderStatus.CANCELED));
        ALLOWED_TRANSITIONS.put(OrderStatus.SHIPPING, Set.of(OrderStatus.DELIVERED));
        ALLOWED_TRANSITIONS.put(OrderStatus.DELIVERED, Set.of());
        ALLOWED_TRANSITIONS.put(OrderStatus.CANCELED, Set.of());
    }

    private final IInvoiceRepository invoiceRepository;
    private final IInvoiceStatusHistoryRepository historyRepository;
    private final IBookRepository bookRepository;

    @Transactional(readOnly = true)
    public List<Invoice> getOrdersByUser(Long userId) {
        return invoiceRepository.findByUserIdOrderByInvoiceDateDesc(userId);
    }

    @Transactional(readOnly = true)
    public Invoice getOrderOfUser(String invoiceId, Long userId) {
        return invoiceRepository.findByIdAndUserId(invoiceId, userId)
                .orElseThrow(() -> new IllegalArgumentException("Không tìm thấy đơn hàng."));
    }

    @Transactional(readOnly = true)
    public List<Invoice> searchAdminOrders(OrderStatus status, LocalDate fromDate, LocalDate toDate, String username) {
        Date from = fromDate == null ? null : Date.from(fromDate.atStartOfDay(ZoneId.systemDefault()).toInstant());
        Date to = toDate == null ? null : Date.from(toDate.plusDays(1).atStartOfDay(ZoneId.systemDefault()).toInstant());
        return invoiceRepository.searchAdminOrders(status, from, to, username == null ? null : username.trim());
    }

    @Transactional(readOnly = true)
    public Invoice getOrderForAdmin(String invoiceId) {
        return invoiceRepository.findById(invoiceId)
                .orElseThrow(() -> new IllegalArgumentException("Không tìm thấy đơn hàng."));
    }

    @Transactional(readOnly = true)
    public List<InvoiceStatusHistory> getStatusTimeline(String invoiceId) {
        return historyRepository.findByInvoiceIdOrderByChangedAtAsc(invoiceId);
    }

    @Transactional(readOnly = true)
    public Set<OrderStatus> getAllowedTransitions(Invoice invoice) {
        OrderStatus current = normalizeStatus(invoice);
        return ALLOWED_TRANSITIONS.getOrDefault(current, Set.of());
    }

    public void setInitialStatus(Invoice invoice, OrderStatus status, String changedBy, String note) {
        if (invoice == null) {
            return;
        }
        OrderStatus initial = status == null ? OrderStatus.PENDING : status;
        invoice.setOrderStatus(initial);
        invoiceRepository.save(invoice);
        appendHistory(invoice, initial, changedBy, note);
    }

    public Invoice transitionStatus(String invoiceId, OrderStatus targetStatus, String changedBy, String note) {
        Invoice invoice = getOrderForAdmin(invoiceId);
        OrderStatus current = normalizeStatus(invoice);

        if (targetStatus == null) {
            throw new IllegalArgumentException("Trạng thái đơn hàng không hợp lệ.");
        }
        if (current == targetStatus) {
            return invoice;
        }
        if (!ALLOWED_TRANSITIONS.getOrDefault(current, Set.of()).contains(targetStatus)) {
            throw new IllegalArgumentException("Không thể chuyển trạng thái từ " + current + " sang " + targetStatus + ".");
        }

        if (targetStatus == OrderStatus.CANCELED && shouldRestoreStock(invoice)) {
            restoreStock(invoice);
        }

        invoice.setOrderStatus(targetStatus);
        invoiceRepository.save(invoice);
        appendHistory(invoice, targetStatus, changedBy, note);
        return invoice;
    }

    public void cancelOrderByUser(String invoiceId, Long userId, String username) {
        Invoice invoice = getOrderOfUser(invoiceId, userId);
        transitionStatus(invoice.getId(), OrderStatus.CANCELED, username, "Người dùng tự hủy đơn.");
    }

    private OrderStatus normalizeStatus(Invoice invoice) {
        if (invoice.getOrderStatus() != null) {
            return invoice.getOrderStatus();
        }
        if ("PAID".equalsIgnoreCase(invoice.getPaymentStatus())) {
            return OrderStatus.CONFIRMED;
        }
        if ("FAILED".equalsIgnoreCase(invoice.getPaymentStatus())) {
            return OrderStatus.CANCELED;
        }
        return OrderStatus.PENDING;
    }

    private void appendHistory(Invoice invoice, OrderStatus status, String changedBy, String note) {
        InvoiceStatusHistory history = InvoiceStatusHistory.builder()
                .invoice(invoice)
                .status(status)
                .changedBy(changedBy)
                .note(note)
                .changedAt(LocalDateTime.now())
                .build();
        historyRepository.save(history);
    }

    private boolean shouldRestoreStock(Invoice invoice) {
        return "PAID".equalsIgnoreCase(invoice.getPaymentStatus())
                && (invoice.getItemInvoices() != null && !invoice.getItemInvoices().isEmpty());
    }

    private void restoreStock(Invoice invoice) {
        for (ItemInvoice item : invoice.getItemInvoices()) {
            if (item.getBook() == null || item.getBook().getId() == null) {
                continue;
            }
            bookRepository.restoreStock(item.getBook().getId(), item.getQuantity());
        }
    }
}
