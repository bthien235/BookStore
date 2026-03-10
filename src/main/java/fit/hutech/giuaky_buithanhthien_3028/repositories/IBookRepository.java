package fit.hutech.giuaky_buithanhthien_3028.repositories;

import fit.hutech.giuaky_buithanhthien_3028.entities.Book;

import java.util.List;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.repository.query.Param;
import org.springframework.data.repository.PagingAndSortingRepository;
import org.springframework.stereotype.Repository;

@SuppressWarnings("unused")
@Repository
public interface IBookRepository extends
        PagingAndSortingRepository<Book, Long>, JpaRepository<Book, Long>, JpaSpecificationExecutor<Book> {
    @Query("SELECT b FROM Book b WHERE b.active = true OR b.active IS NULL")
    Page<Book> findAllActive(Pageable pageable);

    @Query("SELECT b FROM Book b WHERE b.id = :id AND (b.active = true OR b.active IS NULL)")
    java.util.Optional<Book> findActiveById(@Param("id") Long id);

    default List<Book> findAllBooks(Integer pageNo,
            Integer pageSize,
            String sortBy) {
        return findAllActive(PageRequest.of(pageNo,
                pageSize,
                Sort.by(sortBy)))
                .getContent();
    }

    @Query("SELECT b FROM Book b WHERE (b.active = true OR b.active IS NULL) AND (b.title LIKE %:keyword% OR b.author LIKE %:keyword%)")
    List<Book> searchBook(String keyword);

    @Query("SELECT COUNT(b) FROM Book b WHERE b.active = true OR b.active IS NULL")
    long countActiveBooks();

    @Query("""
            SELECT b FROM Book b
            WHERE (b.active = true OR b.active IS NULL)
              AND b.category.id = :categoryId
              AND b.id <> :excludeBookId
            ORDER BY b.id DESC
            """)
    List<Book> findRelatedBooks(@Param("categoryId") Long categoryId,
                                @Param("excludeBookId") Long excludeBookId,
                                Pageable pageable);

    @Modifying
    @Query("""
            UPDATE Book b
            SET b.stock = b.stock - :quantity
            WHERE b.id = :bookId
              AND (b.active = true OR b.active IS NULL)
              AND b.stock >= :quantity
            """)
    int deductStockIfEnough(@Param("bookId") Long bookId, @Param("quantity") int quantity);

    @Modifying
    @Query("""
            UPDATE Book b
            SET b.stock = b.stock + :quantity
            WHERE b.id = :bookId
            """)
    int restoreStock(@Param("bookId") Long bookId, @Param("quantity") int quantity);
}
