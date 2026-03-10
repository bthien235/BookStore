package fit.hutech.giuaky_buithanhthien_3028.repositories;

import fit.hutech.giuaky_buithanhthien_3028.entities.Invoice;
import fit.hutech.giuaky_buithanhthien_3028.enums.OrderStatus;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.util.Date;
import java.util.List;
import java.util.Optional;

@Repository
public interface IInvoiceRepository extends JpaRepository<Invoice, String> {
    List<Invoice> findByUserIdOrderByInvoiceDateDesc(Long userId);

    Optional<Invoice> findByIdAndUserId(String id, Long userId);

    @Query("""
            SELECT i FROM Invoice i
            JOIN FETCH i.user u
            WHERE (:status IS NULL OR i.orderStatus = :status)
              AND (:fromDate IS NULL OR i.invoiceDate >= :fromDate)
              AND (:toDate IS NULL OR i.invoiceDate < :toDate)
              AND (:keyword IS NULL OR :keyword = '' OR LOWER(u.username) LIKE LOWER(CONCAT('%', :keyword, '%')))
            ORDER BY i.invoiceDate DESC
            """)
    List<Invoice> searchAdminOrders(@Param("status") OrderStatus status,
                                    @Param("fromDate") Date fromDate,
                                    @Param("toDate") Date toDate,
                                    @Param("keyword") String keyword);

    @Query("""
            SELECT COALESCE(SUM(COALESCE(i.finalTotal, i.price)), 0)
            FROM Invoice i
            WHERE UPPER(i.paymentStatus) = 'PAID'
            """)
    Double sumPaidRevenue();

    @Query("""
            SELECT COUNT(i)
            FROM Invoice i
            WHERE UPPER(i.paymentStatus) = 'PAID'
            """)
    long countPaidOrders();
}
