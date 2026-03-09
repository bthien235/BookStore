package fit.hutech.giuaky_buithanhthien_3028.viewmodels;

import fit.hutech.giuaky_buithanhthien_3028.entities.Book;
import jakarta.validation.constraints.NotNull;
import lombok.Builder;

@Builder
public record BookGetVm(Long id, String title, String author, Double price, String imageUrl, Integer stock,
        String category) {
    public static BookGetVm from(@NotNull Book book) {
        return BookGetVm.builder()
                .id(book.getId())
                .title(book.getTitle())
                .author(book.getAuthor())
                .price(book.getPrice())
                .imageUrl(book.getImageUrl())
                .stock(book.getStock())
                .category(book.getCategory().getName())
                .build();
    }
}
