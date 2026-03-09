package fit.hutech.giuaky_buithanhthien_3028.repositories;

import fit.hutech.giuaky_buithanhthien_3028.entities.VoucherUsage;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;

@Repository
public interface IVoucherUsageRepository extends JpaRepository<VoucherUsage, Long> {
    long countByVoucherIdAndUserId(Long voucherId, Long userId);

    List<VoucherUsage> findByInvoiceId(String invoiceId);

    void deleteByInvoiceId(String invoiceId);
}
