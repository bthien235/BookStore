package fit.hutech.giuaky_buithanhthien_3028.controllers;

import fit.hutech.giuaky_buithanhthien_3028.entities.Book;
import fit.hutech.giuaky_buithanhthien_3028.entities.Category;
import fit.hutech.giuaky_buithanhthien_3028.services.BookService;
import fit.hutech.giuaky_buithanhthien_3028.services.CategoryService;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.text.Normalizer;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.stream.Collectors;

@RestController
@RequestMapping("/api/landing")
@RequiredArgsConstructor
public class LandingApiController {
    private final BookService bookService;
    private final CategoryService categoryService;

    @GetMapping("/content")
    public LandingContentVm content() {
        List<Category> categories = categoryService.getAllCategories().stream()
                .sorted(Comparator.comparing(Category::getName, String.CASE_INSENSITIVE_ORDER))
                .toList();

        Long economyCategoryId = categories.stream()
                .filter(category -> normalize(category.getName()).contains("kinh te"))
                .map(Category::getId)
                .findFirst()
                .orElse(null);

        List<BookCardVm> newBooks = mapToCard(bookService.searchBooks("", null, null, null,
                "", 0, 10, "newest").getContent());
        List<BookCardVm> economyBooks = economyCategoryId == null
                ? List.of()
                : mapToCard(bookService.searchBooks("", economyCategoryId, null, null,
                "", 0, 10, "newest").getContent());
        List<BookCardVm> featuredBooks = mapToCard(bookService.searchBooks("", null, null, null,
                "IN_STOCK", 0, 10, "stock_desc").getContent());

        List<NavCategoryVm> navCategories = categories.stream()
                .limit(8)
                .map(category -> new NavCategoryVm(category.getId(), category.getName()))
                .toList();

        List<PublisherVm> publishers = List.of(
                new PublisherVm("NXB Trẻ", "https://dummyimage.com/160x56/111111/ffffff&text=NXB+TRE"),
                new PublisherVm("Nhã Nam", "https://dummyimage.com/160x56/2b2b2b/ffffff&text=NHA+NAM"),
                new PublisherVm("Kim Đồng", "https://dummyimage.com/160x56/3b3b3b/ffffff&text=KIM+DONG"),
                new PublisherVm("First News", "https://dummyimage.com/160x56/4a4a4a/ffffff&text=FIRST+NEWS"),
                new PublisherVm("Alphabooks", "https://dummyimage.com/160x56/5a5a5a/ffffff&text=ALPHABOOKS"),
                new PublisherVm("Thái Hà", "https://dummyimage.com/160x56/6a6a6a/ffffff&text=THAI+HA")
        );

        return new LandingContentVm(navCategories, newBooks, economyBooks, featuredBooks, publishers);
    }

    @GetMapping("/search-suggest")
    public List<Map<String, Object>> searchSuggestions(@RequestParam(defaultValue = "") String keyword) {
        String safeKeyword = keyword == null ? "" : keyword.trim();
        if (safeKeyword.isEmpty()) {
            return List.of();
        }
        return bookService.searchBook(safeKeyword).stream()
                .limit(8)
                .map(book -> {
                    Map<String, Object> item = new LinkedHashMap<>();
                    item.put("id", book.getId());
                    item.put("title", book.getTitle() == null ? "" : book.getTitle());
                    item.put("author", book.getAuthor() == null ? "" : book.getAuthor());
                    item.put("price", book.getPrice() == null ? 0D : book.getPrice());
                    item.put("category", book.getCategory() == null ? "" : book.getCategory().getName());
                    return item;
                })
                .collect(Collectors.toList());
    }

    private List<BookCardVm> mapToCard(List<Book> books) {
        return books.stream()
                .map(book -> new BookCardVm(
                        book.getId(),
                        safeText(book.getTitle()),
                        safeText(book.getAuthor()),
                        book.getPrice() == null ? 0D : book.getPrice(),
                        safeText(book.getImageUrl()),
                        book.getStock() == null ? 0 : Math.max(book.getStock(), 0),
                        book.getCategory() == null ? null : book.getCategory().getId(),
                        book.getCategory() == null ? "" : safeText(book.getCategory().getName())
                ))
                .toList();
    }

    private String normalize(String value) {
        if (value == null) {
            return "";
        }
        String normalized = Normalizer.normalize(value, Normalizer.Form.NFD);
        return normalized.replaceAll("\\p{M}+", "").toLowerCase(Locale.ROOT);
    }

    private String safeText(String value) {
        return value == null ? "" : value.trim();
    }

    public record LandingContentVm(
            List<NavCategoryVm> navigationCategories,
            List<BookCardVm> newBooks,
            List<BookCardVm> economyBooks,
            List<BookCardVm> featuredBooks,
            List<PublisherVm> publisherLogos) {
    }

    public record NavCategoryVm(Long id, String name) {
    }

    public record BookCardVm(Long id,
                             String title,
                             String author,
                             Double price,
                             String imageUrl,
                             Integer stock,
                             Long categoryId,
                             String category) {
    }

    public record PublisherVm(String name, String logoUrl) {
    }
}
