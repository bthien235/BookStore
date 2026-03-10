package fit.hutech.giuaky_buithanhthien_3028.controllers;

import fit.hutech.giuaky_buithanhthien_3028.entities.Book;
import fit.hutech.giuaky_buithanhthien_3028.entities.Category;
import fit.hutech.giuaky_buithanhthien_3028.services.BookService;
import fit.hutech.giuaky_buithanhthien_3028.services.CategoryService;
import fit.hutech.giuaky_buithanhthien_3028.viewmodels.BookFormVm;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.validation.BindingResult;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.ModelAttribute;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.multipart.MultipartFile;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.nio.file.StandardCopyOption;
import java.util.Set;
import java.util.UUID;

@Controller
@RequestMapping("/admin/books")
@RequiredArgsConstructor
@PreAuthorize("hasAuthority('ADMIN')")
public class AdminBookController {
    private static final long MAX_IMAGE_SIZE_BYTES = 5L * 1024 * 1024;
    private static final Set<String> ALLOWED_IMAGE_TYPES = Set.of(
            "image/jpeg",
            "image/png",
            "image/gif",
            "image/webp"
    );

    private final BookService bookService;
    private final CategoryService categoryService;

    @GetMapping
    public String showAllBooks(
            Model model,
            @RequestParam(defaultValue = "0") Integer pageNo,
            @RequestParam(defaultValue = "12") Integer pageSize,
            @RequestParam(defaultValue = "newest") String sortBy,
            @RequestParam(required = false, defaultValue = "") String keyword,
            @RequestParam(required = false) Long categoryId,
            @RequestParam(required = false) Double minPrice,
            @RequestParam(required = false) Double maxPrice,
            @RequestParam(required = false, defaultValue = "") String stockState) {
        var page = bookService.searchBooks(keyword, categoryId, minPrice, maxPrice, stockState, pageNo, pageSize, sortBy);
        model.addAttribute("books", page.getContent());
        model.addAttribute("currentPage", pageNo);
        model.addAttribute("categories", categoryService.getAllCategories());
        model.addAttribute("totalPages", page.getTotalPages());
        model.addAttribute("keyword", keyword == null ? "" : keyword.trim());
        model.addAttribute("categoryId", categoryId);
        model.addAttribute("minPrice", minPrice);
        model.addAttribute("maxPrice", maxPrice);
        model.addAttribute("stockState", stockState == null ? "" : stockState.trim().toUpperCase());
        model.addAttribute("sortBy", sortBy);
        model.addAttribute("pageSize", pageSize);
        return "book/admin-list";
    }

    @GetMapping("/add")
    public String showAddForm(Model model) {
        model.addAttribute("bookForm", new BookFormVm());
        model.addAttribute("categories", categoryService.getAllCategories());
        return "book/add";
    }

    @PostMapping("/add")
    public String addBook(@Valid @ModelAttribute("bookForm") BookFormVm bookForm,
                          BindingResult result,
                          @RequestParam(value = "imageMode", defaultValue = "URL") String imageMode,
                          @RequestParam(value = "imageFile", required = false) MultipartFile imageFile,
                          Model model) {
        if (result.hasErrors()) {
            model.addAttribute("categories", categoryService.getAllCategories());
            return "book/add";
        }

        try {
            Book book = toBookEntity(bookForm);
            String resolvedImageUrl = resolveImageSource(bookForm.getImageUrl(), imageFile, imageMode, null);
            book.setImageUrl(resolvedImageUrl);
            bookService.addBook(book);
            return "redirect:/admin/books";
        } catch (IllegalArgumentException e) {
            bindBusinessError(result, e.getMessage());
            model.addAttribute("categories", categoryService.getAllCategories());
            return "book/add";
        }
    }

    @GetMapping("/edit/{id}")
    public String showEditForm(@PathVariable Long id, Model model) {
        Book book = bookService.getBookById(id)
                .orElseThrow(() -> new IllegalArgumentException("Invalid book id: " + id));
        model.addAttribute("bookForm", BookFormVm.from(book));
        model.addAttribute("categories", categoryService.getAllCategories());
        return "book/edit";
    }

    @PostMapping("/edit")
    public String updateBook(@Valid @ModelAttribute("bookForm") BookFormVm bookForm,
                             BindingResult result,
                             @RequestParam(value = "imageMode", defaultValue = "URL") String imageMode,
                             @RequestParam(value = "imageFile", required = false) MultipartFile imageFile,
                             Model model) {
        if (result.hasErrors()) {
            model.addAttribute("categories", categoryService.getAllCategories());
            return "book/edit";
        }

        try {
            Book book = toBookEntity(bookForm);
            String existingImageUrl = bookService.getBookById(bookForm.getId())
                    .map(Book::getImageUrl)
                    .orElse(null);
            String resolvedImageUrl = resolveImageSource(bookForm.getImageUrl(), imageFile, imageMode, existingImageUrl);
            book.setImageUrl(resolvedImageUrl);
            bookService.updateBook(book);
            return "redirect:/admin/books";
        } catch (IllegalArgumentException e) {
            bindBusinessError(result, e.getMessage());
            model.addAttribute("categories", categoryService.getAllCategories());
            return "book/edit";
        }
    }

    @GetMapping("/delete/{id}")
    public String deleteBook(@PathVariable Long id, RedirectAttributes redirectAttributes) {
        try {
            bookService.deleteBookById(id);
            redirectAttributes.addFlashAttribute("bookMessage", "Da an sach khoi danh sach ban.");
        } catch (IllegalArgumentException e) {
            redirectAttributes.addFlashAttribute("bookError", e.getMessage());
        }
        return "redirect:/admin/books";
    }

    @GetMapping("/{id}")
    public String showBookDetail(@PathVariable Long id, Model model, RedirectAttributes redirectAttributes) {
        var bookOpt = bookService.getBookById(id);
        if (bookOpt.isEmpty()) {
            redirectAttributes.addFlashAttribute("bookError", "Khong tim thay sach.");
            return "redirect:/admin/books";
        }

        Book book = bookOpt.get();
        Long categoryId = book.getCategory() != null ? book.getCategory().getId() : null;
        model.addAttribute("book", book);
        model.addAttribute("relatedBooks", bookService.getRelatedBooks(categoryId, book.getId(), 4));
        return "book/admin-detail";
    }

    private Book toBookEntity(BookFormVm form) {
        if (form.getCategoryId() == null) {
            throw new IllegalArgumentException("Please select category.");
        }
        Category category = categoryService.getCategoryById(form.getCategoryId())
                .orElseThrow(() -> new IllegalArgumentException("Invalid category."));

        return Book.builder()
                .id(form.getId())
                .title(form.getTitle())
                .author(form.getAuthor())
                .price(form.getPrice())
                .shortDescription(form.getShortDescription())
                .stock(form.getStock())
                .category(category)
                .build();
    }

    private void bindBusinessError(BindingResult result, String message) {
        if (message == null || message.isBlank()) {
            result.reject("book.invalid", "Invalid book data.");
            return;
        }

        String lower = message.toLowerCase();
        if (lower.contains("ton kho") || lower.contains("stock")) {
            result.rejectValue("stock", "stock.invalid", message);
            return;
        }
        if (lower.contains("danh muc") || lower.contains("category")) {
            result.rejectValue("categoryId", "category.invalid", message);
            return;
        }
        if (lower.contains("anh") || lower.contains("tep") || lower.contains("image") || lower.contains("file")) {
            result.rejectValue("imageUrl", "image.invalid", message);
            return;
        }
        result.reject("book.invalid", message);
    }

    private String resolveImageSource(String imageUrl, MultipartFile imageFile, String imageMode, String fallbackImageUrl) {
        String mode = imageMode == null ? "URL" : imageMode.trim().toUpperCase();
        boolean hasUpload = imageFile != null && !imageFile.isEmpty();
        boolean hasUrl = imageUrl != null && !imageUrl.trim().isEmpty();

        if ("UPLOAD".equals(mode)) {
            if (hasUpload) {
                return saveImage(imageFile);
            }
            return fallbackImageUrl;
        }

        if (hasUrl) {
            return imageUrl.trim();
        }
        return fallbackImageUrl;
    }

    private String saveImage(MultipartFile imageFile) {
        validateImageFile(imageFile);
        try {
            Path uploadDir = Paths.get("uploads");
            if (!Files.exists(uploadDir)) {
                Files.createDirectories(uploadDir);
            }

            String extension = resolveSafeExtension(imageFile);
            String generatedName = UUID.randomUUID() + extension;
            Path targetPath = uploadDir.resolve(generatedName);
            Files.copy(imageFile.getInputStream(), targetPath, StandardCopyOption.REPLACE_EXISTING);
            return "/uploads/" + generatedName;
        } catch (IOException e) {
            throw new IllegalArgumentException("Cannot upload image.");
        }
    }

    private void validateImageFile(MultipartFile imageFile) {
        if (imageFile == null || imageFile.isEmpty()) {
            throw new IllegalArgumentException("Please select image file.");
        }
        if (imageFile.getSize() > MAX_IMAGE_SIZE_BYTES) {
            throw new IllegalArgumentException("Image file cannot exceed 5MB.");
        }

        String contentType = imageFile.getContentType();
        if (contentType == null || !ALLOWED_IMAGE_TYPES.contains(contentType.toLowerCase())) {
            throw new IllegalArgumentException("Only JPG, PNG, GIF, WEBP files are allowed.");
        }
    }

    private String resolveSafeExtension(MultipartFile imageFile) {
        String originalName = imageFile.getOriginalFilename();
        if (originalName != null) {
            String lowered = originalName.toLowerCase();
            if (lowered.endsWith(".jpg") || lowered.endsWith(".jpeg")) {
                return ".jpg";
            }
            if (lowered.endsWith(".png")) {
                return ".png";
            }
            if (lowered.endsWith(".gif")) {
                return ".gif";
            }
            if (lowered.endsWith(".webp")) {
                return ".webp";
            }
        }

        String contentType = imageFile.getContentType();
        if ("image/png".equalsIgnoreCase(contentType)) {
            return ".png";
        }
        if ("image/gif".equalsIgnoreCase(contentType)) {
            return ".gif";
        }
        if ("image/webp".equalsIgnoreCase(contentType)) {
            return ".webp";
        }
        return ".jpg";
    }
}
