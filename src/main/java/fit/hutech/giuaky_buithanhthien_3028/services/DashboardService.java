package fit.hutech.giuaky_buithanhthien_3028.services;

import fit.hutech.giuaky_buithanhthien_3028.repositories.IInvoiceRepository;
import fit.hutech.giuaky_buithanhthien_3028.repositories.IItemInvoiceRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.PageRequest;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class DashboardService {
    private final IInvoiceRepository invoiceRepository;
    private final IItemInvoiceRepository itemInvoiceRepository;

    public record TopBookVm(Long bookId, String title, long soldQuantity, double revenue) {
    }

    public record DashboardVm(double paidRevenue, long paidOrderCount, long totalOrderCount, List<TopBookVm> topBooks) {
    }

    public DashboardVm getDashboardMetrics() {
        Double rawPaidRevenue = invoiceRepository.sumPaidRevenue();
        double paidRevenue = rawPaidRevenue == null ? 0D : rawPaidRevenue;
        long paidOrderCount = invoiceRepository.countPaidOrders();
        long totalOrderCount = invoiceRepository.count();

        List<TopBookVm> topBooks = itemInvoiceRepository.findTopSellingBooks(PageRequest.of(0, 5)).stream()
                .map(item -> new TopBookVm(
                        item.getBookId(),
                        item.getTitle(),
                        item.getSoldQuantity() == null ? 0L : item.getSoldQuantity(),
                        item.getRevenue() == null ? 0D : item.getRevenue()
                ))
                .toList();

        return new DashboardVm(paidRevenue, paidOrderCount, totalOrderCount, topBooks);
    }
}
