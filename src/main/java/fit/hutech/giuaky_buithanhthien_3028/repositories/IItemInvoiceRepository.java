package fit.hutech.giuaky_buithanhthien_3028.repositories;

import fit.hutech.giuaky_buithanhthien_3028.entities.ItemInvoice;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.stereotype.Repository;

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
            WHERE UPPER(inv.paymentStatus) = 'PAID'
            GROUP BY ii.book.id, ii.book.title
            ORDER BY SUM(ii.quantity) DESC
            """)
    List<TopBookSalesProjection> findTopSellingBooks(Pageable pageable);
}
