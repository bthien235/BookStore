package fit.hutech.giuaky_buithanhthien_3028.services;

import fit.hutech.giuaky_buithanhthien_3028.entities.Book;
import fit.hutech.giuaky_buithanhthien_3028.repositories.IBookRepository;
import jakarta.validation.constraints.NotNull;
import lombok.RequiredArgsConstructor;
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

    public Optional<Book> getBookById(Long id) {
        return bookRepository.findActiveById(id);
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
