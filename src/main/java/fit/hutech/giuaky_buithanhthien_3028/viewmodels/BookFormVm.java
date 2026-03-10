package fit.hutech.giuaky_buithanhthien_3028.viewmodels;

import fit.hutech.giuaky_buithanhthien_3028.entities.Book;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import lombok.Getter;
import lombok.Setter;

@Getter
@Setter
public class BookFormVm {
    private Long id;

    @NotBlank(message = "Tên sách không được để trống.")
    private String title;

    @NotBlank(message = "Tác giả không được để trống.")
    private String author;

    @NotNull(message = "Giá sách không được để trống.")
    @DecimalMin(value = "0", message = "Giá sách phải lớn hơn hoặc bằng 0.")
    private Double price;

    private String imageUrl;

    @Size(max = 500, message = "Mô tả ngắn không được vượt quá 500 ký tự.")
    private String shortDescription;

    @NotNull(message = "Tồn kho không được để trống.")
    @Min(value = 0, message = "Tồn kho không được âm.")
    private Integer stock;

    @NotNull(message = "Vui lòng chọn danh mục.")
    private Long categoryId;

    public static BookFormVm from(Book book) {
        BookFormVm vm = new BookFormVm();
        vm.setId(book.getId());
        vm.setTitle(book.getTitle());
        vm.setAuthor(book.getAuthor());
        vm.setPrice(book.getPrice());
        vm.setImageUrl(book.getImageUrl());
        vm.setShortDescription(book.getShortDescription());
        vm.setStock(book.getStock());
        if (book.getCategory() != null) {
            vm.setCategoryId(book.getCategory().getId());
        }
        return vm;
    }
}
