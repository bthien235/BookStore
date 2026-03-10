package fit.hutech.giuaky_buithanhthien_3028.services;

import fit.hutech.giuaky_buithanhthien_3028.repositories.IInvoiceRepository;
import fit.hutech.giuaky_buithanhthien_3028.repositories.IItemInvoiceRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.PageRequest;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;
import java.time.ZoneId;
import java.util.Date;
import java.util.List;

@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class DashboardService {
    private final IInvoiceRepository invoiceRepository;
    private final IItemInvoiceRepository itemInvoiceRepository;

    public record TopBookVm(Long bookId, String title, long soldQuantity, double revenue) {
    }

    public record TopCustomerVm(Long userId, String username, long completedOrderCount, double revenue) {
    }

    public record DashboardVm(double completedRevenue,
                              long completedOrderCount,
                              long canceledOrderCount,
                              long totalOrderCount,
                              long deliveredSoldQuantity,
                              double revenuePerBook,
                              List<TopBookVm> topBooks,
                              List<TopCustomerVm> topCustomers) {
    }

    public DashboardVm getDashboardMetrics() {
        return getDashboardMetrics(null, null);
    }

    public DashboardVm getDashboardMetrics(LocalDate fromDate, LocalDate toDate) {
        if (fromDate != null && toDate != null && fromDate.isAfter(toDate)) {
            LocalDate temp = fromDate;
            fromDate = toDate;
            toDate = temp;
        }
        Date from = fromDate == null ? null : Date.from(fromDate.atStartOfDay(ZoneId.systemDefault()).toInstant());
        Date to = toDate == null ? null : Date.from(toDate.plusDays(1).atStartOfDay(ZoneId.systemDefault()).toInstant());

        Double rawCompletedRevenue = invoiceRepository.sumDeliveredRevenue(from, to);
        double completedRevenue = rawCompletedRevenue == null ? 0D : rawCompletedRevenue;
        long completedOrderCount = invoiceRepository.countDeliveredOrders(from, to);
        long canceledOrderCount = invoiceRepository.countCanceledOrders(from, to);
        long totalOrderCount = invoiceRepository.countAllOrders(from, to);
        Long rawDeliveredSoldQuantity = itemInvoiceRepository.sumDeliveredSoldQuantity(from, to);
        long deliveredSoldQuantity = rawDeliveredSoldQuantity == null ? 0L : rawDeliveredSoldQuantity;
        double revenuePerBook = deliveredSoldQuantity <= 0
                ? 0D
                : completedRevenue / deliveredSoldQuantity;

        List<TopBookVm> topBooks = itemInvoiceRepository.findTopSellingBooks(from, to, PageRequest.of(0, 5)).stream()
                .map(item -> new TopBookVm(
                        item.getBookId(),
                        item.getTitle(),
                        item.getSoldQuantity() == null ? 0L : item.getSoldQuantity(),
                        item.getRevenue() == null ? 0D : item.getRevenue()
                ))
                .toList();

        List<TopCustomerVm> topCustomers = invoiceRepository.findTopCustomersByRevenue(from, to, PageRequest.of(0, 5)).stream()
                .map(item -> new TopCustomerVm(
                        item.getUserId(),
                        item.getUsername(),
                        item.getCompletedOrderCount() == null ? 0L : item.getCompletedOrderCount(),
                        item.getRevenue() == null ? 0D : item.getRevenue()
                ))
                .toList();

        return new DashboardVm(
                completedRevenue,
                completedOrderCount,
                canceledOrderCount,
                totalOrderCount,
                deliveredSoldQuantity,
                revenuePerBook,
                topBooks,
                topCustomers
        );
    }
}
