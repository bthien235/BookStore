package fit.hutech.giuaky_buithanhthien_3028.services;

import fit.hutech.giuaky_buithanhthien_3028.entities.Book;
import fit.hutech.giuaky_buithanhthien_3028.repositories.IBookRepository;
import jakarta.validation.constraints.NotNull;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Isolation;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.Optional;

@Service
@RequiredArgsConstructor
@Transactional(isolation = Isolation.READ_COMMITTED, rollbackFor = {Exception.class, Throwable.class})
public class BookService {
    private final IBookRepository bookRepository;

    public List<Book> getAllBooks(Integer pageNo,
                                  Integer pageSize,
                                  String sortBy) {
        return bookRepository.findAllBooks(pageNo, pageSize, sortBy);
    }

    public Page<Book> searchBooks(String keyword,
                                  Long categoryId,
                                  Double minPrice,
                                  Double maxPrice,
                                  String stockState,
                                  Integer pageNo,
                                  Integer pageSize,
                                  String sortBy) {
        Specification<Book> specification = Specification.where(activeSpec());
        specification = appendSpec(specification, keywordSpec(keyword));
        specification = appendSpec(specification, categorySpec(categoryId));
        specification = appendSpec(specification, minPriceSpec(minPrice));
        specification = appendSpec(specification, maxPriceSpec(maxPrice));
        specification = appendSpec(specification, stockStateSpec(stockState));

        PageRequest pageRequest = PageRequest.of(
                Math.max(pageNo, 0),
                Math.max(pageSize, 1),
                resolveSort(sortBy)
        );

        return bookRepository.findAll(specification, pageRequest);
    }

    private Specification<Book> appendSpec(Specification<Book> current, Specification<Book> next) {
        if (next == null) {
            return current;
        }
        return current.and(next);
    }

    public Optional<Book> getBookById(Long id) {
        return bookRepository.findActiveById(id);
    }

    public List<Book> getRelatedBooks(Long categoryId, Long excludeBookId, int limit) {
        if (categoryId == null || excludeBookId == null || limit <= 0) {
            return List.of();
        }
        return bookRepository.findRelatedBooks(categoryId, excludeBookId, PageRequest.of(0, limit));
    }

    public void addBook(Book book) {
        if (book.getActive() == null) {
            book.setActive(true);
        }
        book.setStock(sanitizeStock(book.getStock()));
        bookRepository.save(book);
    }

    public void updateBook(@NotNull Book book) {
        Book existingBook = bookRepository.findActiveById(book.getId())
                .orElseThrow(() -> new IllegalArgumentException("ID sách không hợp lệ: " + book.getId()));
        existingBook.setTitle(book.getTitle());
        existingBook.setAuthor(book.getAuthor());
        existingBook.setPrice(book.getPrice());
        existingBook.setStock(sanitizeStock(book.getStock()));
        existingBook.setImageUrl(book.getImageUrl());
        existingBook.setShortDescription(book.getShortDescription());
        existingBook.setCategory(book.getCategory());
        bookRepository.save(existingBook);
    }

    public void deleteBookById(Long id) {
        Book existingBook = bookRepository.findById(id)
                .orElseThrow(() -> new IllegalArgumentException("ID sách không hợp lệ: " + id));
        existingBook.setActive(false);
        bookRepository.save(existingBook);
    }

    public List<Book> searchBook(String keyword) {
        return bookRepository.searchBook(keyword);
    }

    public long getTotalBooks() {
        return bookRepository.countActiveBooks();
    }

    private Specification<Book> activeSpec() {
        return (root, query, cb) -> cb.or(
                cb.isTrue(root.get("active")),
                cb.isNull(root.get("active"))
        );
    }

    private Specification<Book> keywordSpec(String keyword) {
        if (keyword == null || keyword.isBlank()) {
            return null;
        }
        String normalizedKeyword = "%" + keyword.trim().toLowerCase() + "%";
        return (root, query, cb) -> cb.or(
                cb.like(cb.lower(root.get("title")), normalizedKeyword),
                cb.like(cb.lower(root.get("author")), normalizedKeyword)
        );
    }

    private Specification<Book> categorySpec(Long categoryId) {
        if (categoryId == null) {
            return null;
        }
        return (root, query, cb) -> cb.equal(root.get("category").get("id"), categoryId);
    }

    private Specification<Book> minPriceSpec(Double minPrice) {
        if (minPrice == null) {
            return null;
        }
        return (root, query, cb) -> cb.greaterThanOrEqualTo(root.get("price"), minPrice);
    }

    private Specification<Book> maxPriceSpec(Double maxPrice) {
        if (maxPrice == null) {
            return null;
        }
        return (root, query, cb) -> cb.lessThanOrEqualTo(root.get("price"), maxPrice);
    }

    private Specification<Book> stockStateSpec(String stockState) {
        if (stockState == null || stockState.isBlank()) {
            return null;
        }
        return switch (stockState.trim().toUpperCase()) {
            case "IN_STOCK" -> (root, query, cb) -> cb.greaterThan(root.get("stock"), 5);
            case "LOW_STOCK" -> (root, query, cb) -> cb.and(
                    cb.greaterThan(root.get("stock"), 0),
                    cb.lessThanOrEqualTo(root.get("stock"), 5)
            );
            case "OUT_OF_STOCK" -> (root, query, cb) -> cb.or(
                    cb.lessThanOrEqualTo(root.get("stock"), 0),
                    cb.isNull(root.get("stock"))
            );
            default -> null;
        };
    }

    private Sort resolveSort(String sortBy) {
        if (sortBy == null || sortBy.isBlank()) {
            return Sort.by(Sort.Direction.DESC, "id");
        }
        return switch (sortBy.trim().toLowerCase()) {
            case "price_asc" -> Sort.by(Sort.Direction.ASC, "price");
            case "price_desc" -> Sort.by(Sort.Direction.DESC, "price");
            case "title_asc" -> Sort.by(Sort.Direction.ASC, "title");
            case "stock_desc" -> Sort.by(Sort.Direction.DESC, "stock");
            case "oldest" -> Sort.by(Sort.Direction.ASC, "id");
            default -> Sort.by(Sort.Direction.DESC, "id");
        };
    }

    private int sanitizeStock(Integer stock) {
        if (stock == null) {
            return 0;
        }
        if (stock < 0) {
            throw new IllegalArgumentException("Tồn kho không được âm.");
        }
        return stock;
    }
}
