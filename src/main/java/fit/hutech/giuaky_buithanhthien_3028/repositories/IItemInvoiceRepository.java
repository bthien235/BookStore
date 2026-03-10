package fit.hutech.giuaky_buithanhthien_3028.repositories;

import fit.hutech.giuaky_buithanhthien_3028.entities.ItemInvoice;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.util.Date;
import java.util.List;

@Repository
public interface IItemInvoiceRepository extends
JpaRepository<ItemInvoice, Long> {
    interface TopBookSalesProjection {
        Long getBookId();

        String getTitle();

        Long getSoldQuantity();

        Double getRevenue();
    }

    @Query("""
            SELECT ii.book.id AS bookId,
                   ii.book.title AS title,
                   SUM(ii.quantity) AS soldQuantity,
                   SUM(ii.quantity * COALESCE(ii.unitPrice, 0)) AS revenue
            FROM ItemInvoice ii
            JOIN ii.invoice inv
            WHERE inv.orderStatus = fit.hutech.giuaky_buithanhthien_3028.enums.OrderStatus.DELIVERED
              AND (:fromDate IS NULL OR inv.invoiceDate >= :fromDate)
              AND (:toDate IS NULL OR inv.invoiceDate < :toDate)
            GROUP BY ii.book.id, ii.book.title
            ORDER BY SUM(ii.quantity * COALESCE(ii.unitPrice, 0)) DESC
            """)
    List<TopBookSalesProjection> findTopSellingBooks(@Param("fromDate") Date fromDate,
                                                     @Param("toDate") Date toDate,
                                                     Pageable pageable);

    @Query("""
            SELECT COALESCE(SUM(ii.quantity), 0)
            FROM ItemInvoice ii
            JOIN ii.invoice inv
            WHERE inv.orderStatus = fit.hutech.giuaky_buithanhthien_3028.enums.OrderStatus.DELIVERED
              AND (:fromDate IS NULL OR inv.invoiceDate >= :fromDate)
              AND (:toDate IS NULL OR inv.invoiceDate < :toDate)
            """)
    Long sumDeliveredSoldQuantity(@Param("fromDate") Date fromDate,
                                  @Param("toDate") Date toDate);
}
