package fit.hutech.giuaky_buithanhthien_3028.controllers;

import fit.hutech.giuaky_buithanhthien_3028.daos.Cart;
import fit.hutech.giuaky_buithanhthien_3028.daos.Item;
import fit.hutech.giuaky_buithanhthien_3028.entities.Book;
import fit.hutech.giuaky_buithanhthien_3028.entities.Category;
import fit.hutech.giuaky_buithanhthien_3028.services.BookService;
import fit.hutech.giuaky_buithanhthien_3028.services.CartService;
import fit.hutech.giuaky_buithanhthien_3028.services.CategoryService;
import fit.hutech.giuaky_buithanhthien_3028.services.MomoService;
import fit.hutech.giuaky_buithanhthien_3028.viewmodels.BookFormVm;
import jakarta.servlet.http.HttpSession;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotNull;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.validation.BindingResult;
import org.springframework.web.util.UriUtils;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.ModelAttribute;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseBody;
import org.springframework.web.multipart.MultipartFile;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.nio.file.StandardCopyOption;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.stream.Collectors;

@Controller
@RequestMapping("/books")
@RequiredArgsConstructor
public class BookController {
    private static final long MAX_IMAGE_SIZE_BYTES = 5L * 1024 * 1024;
    private static final Set<String> ALLOWED_IMAGE_TYPES = Set.of(
            "image/jpeg",
            "image/png",
            "image/gif",
            "image/webp"
    );

    private final BookService bookService;
    private final CategoryService categoryService;
    private final CartService cartService;

    @GetMapping
    public String showAllBooks(
            @NotNull Model model,
            @RequestParam(defaultValue = "0") Integer pageNo,
            @RequestParam(defaultValue = "10") Integer pageSize,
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
        return "book/list";
    }

    @PostMapping("/add-to-cart")
    public Object addToCart(HttpSession session,
                            @RequestParam long id,
                            @RequestParam(defaultValue = "1") int quantity,
                            @RequestParam(required = false) String returnUrl,
                            @RequestHeader(value = "X-Requested-With", required = false) String requestedWith,
                            RedirectAttributes redirectAttributes) {
        boolean isAjax = "XMLHttpRequest".equalsIgnoreCase(requestedWith);
        int safeQuantity = Math.max(1, quantity);
        String redirectTarget = resolveRedirectTarget(returnUrl);

        var bookOpt = bookService.getBookById(id);
        if (bookOpt.isEmpty()) {
            if (isAjax) {
                Map<String, Object> body = new HashMap<>();
                body.put("success", false);
                body.put("message", "Không tìm thấy sách.");
                return ResponseEntity.status(HttpStatus.NOT_FOUND).body(body);
            }
            redirectAttributes.addFlashAttribute("cartError", "Không tìm thấy sách.");
            return "redirect:" + redirectTarget;
        }

        var book = bookOpt.get();
        var cart = cartService.getCart(session);
        int stock = book.getStock() == null ? 0 : book.getStock();
        int currentQuantityInCart = cart.getCartItems().stream()
                .filter(item -> Long.valueOf(id).equals(item.getBookId()))
                .mapToInt(Item::getQuantity)
                .sum();

        if (stock <= 0) {
            String message = "Sách hiện đã hết hàng.";
            if (isAjax) {
                Map<String, Object> body = new HashMap<>();
                body.put("success", false);
                body.put("message", message);
                return ResponseEntity.status(HttpStatus.BAD_REQUEST).body(body);
            }
            redirectAttributes.addFlashAttribute("cartError", message);
            return "redirect:" + redirectTarget;
        }

        if (currentQuantityInCart + safeQuantity > stock) {
            int maxCanAdd = Math.max(stock - currentQuantityInCart, 0);
            String message = maxCanAdd > 0
                    ? "Số lượng vượt tồn kho. Bạn chỉ có thể thêm tối đa " + maxCanAdd + " quyển nữa."
                    : "Số lượng trong giỏ đã đạt giới hạn tồn kho.";
            if (isAjax) {
                Map<String, Object> body = new HashMap<>();
                body.put("success", false);
                body.put("message", message);
                return ResponseEntity.status(HttpStatus.BAD_REQUEST).body(body);
            }
            redirectAttributes.addFlashAttribute("cartError", message);
            return "redirect:" + redirectTarget;
        }

        cart.addItems(new Item(book.getId(), book.getTitle(), book.getPrice(), safeQuantity));
        cartService.updateCart(session, cart);

        if (isAjax) {
            Map<String, Object> body = new HashMap<>();
            body.put("success", true);
            body.put("message", "Đã thêm vào giỏ hàng.");
            body.put("totalQuantity", cartService.getSumQuantity(session));
            return ResponseEntity.ok(body);
        }

        redirectAttributes.addFlashAttribute("cartMessage", "Đã thêm sách vào giỏ hàng.");
        return "redirect:" + redirectTarget;
    }

    @PostMapping("/buy-now")
    public String buyNow(HttpSession session,
                         @RequestParam long id,
                         @RequestParam(defaultValue = "1") int quantity,
                         @RequestParam(required = false) String returnUrl,
                         RedirectAttributes redirectAttributes) {
        int safeQuantity = Math.max(1, quantity);
        String redirectTarget = resolveRedirectTarget(returnUrl);

        var bookOpt = bookService.getBookById(id);
        if (bookOpt.isEmpty()) {
            redirectAttributes.addFlashAttribute("cartError", "Khong tim thay sach.");
            return "redirect:" + redirectTarget;
        }

        var book = bookOpt.get();
        int stock = book.getStock() == null ? 0 : book.getStock();
        if (stock <= 0) {
            redirectAttributes.addFlashAttribute("cartError", "Sach hien da het hang.");
            return "redirect:" + redirectTarget;
        }
        if (safeQuantity > stock) {
            redirectAttributes.addFlashAttribute("cartError", "So luong vuot ton kho. Toi da: " + stock + ".");
            return "redirect:" + redirectTarget;
        }

        Cart buyNowCart = new Cart();
        buyNowCart.addItems(new Item(book.getId(), book.getTitle(), book.getPrice(), safeQuantity));
        cartService.setBuyNowCart(session, buyNowCart);
        session.setAttribute(MomoService.SESSION_CHECKOUT_MODE, "buy-now");

        return "redirect:/cart/checkout?mode=buy-now";
    }

    @PreAuthorize("hasAuthority('ADMIN')")
    @GetMapping("/add")
    public String showAddForm(Model model) {
        model.addAttribute("bookForm", new BookFormVm());
        model.addAttribute("categories", categoryService.getAllCategories());
        return "book/add";
    }

    @PreAuthorize("hasAuthority('ADMIN')")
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
            return "redirect:/books";
        } catch (IllegalArgumentException e) {
            bindBusinessError(result, e.getMessage());
            model.addAttribute("categories", categoryService.getAllCategories());
            return "book/add";
        }
    }

    @PreAuthorize("hasAuthority('ADMIN')")
    @GetMapping("/edit/{id}")
    public String showEditForm(@PathVariable Long id, Model model) {
        Book book = bookService.getBookById(id)
                .orElseThrow(() -> new IllegalArgumentException("ID sách không hợp lệ: " + id));
        model.addAttribute("bookForm", BookFormVm.from(book));
        model.addAttribute("categories", categoryService.getAllCategories());
        return "book/edit";
    }

    @PreAuthorize("hasAuthority('ADMIN')")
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
            return "redirect:/books";
        } catch (IllegalArgumentException e) {
            bindBusinessError(result, e.getMessage());
            model.addAttribute("categories", categoryService.getAllCategories());
            return "book/edit";
        }
    }

    @PreAuthorize("hasAuthority('ADMIN')")
    @GetMapping("/delete/{id}")
    public String deleteBook(@PathVariable Long id, RedirectAttributes redirectAttributes) {
        try {
            bookService.deleteBookById(id);
            redirectAttributes.addFlashAttribute("bookMessage", "Đã ẩn sách khỏi danh sách bán.");
        } catch (IllegalArgumentException e) {
            redirectAttributes.addFlashAttribute("bookError", e.getMessage());
        }
        return "redirect:/books";
    }

    @GetMapping("/search")
    public String searchBooks(@RequestParam String keyword) {
        return "redirect:/books?keyword=" + UriUtils.encodeQueryParam(keyword, java.nio.charset.StandardCharsets.UTF_8);
    }

    @GetMapping("/{id}")
    public String showBookDetail(@PathVariable Long id, Model model, RedirectAttributes redirectAttributes) {
        var bookOpt = bookService.getBookById(id);
        if (bookOpt.isEmpty()) {
            redirectAttributes.addFlashAttribute("bookError", "Không tìm thấy sách.");
            return "redirect:/books";
        }

        Book book = bookOpt.get();
        Long categoryId = book.getCategory() != null ? book.getCategory().getId() : null;
        model.addAttribute("book", book);
        model.addAttribute("relatedBooks", bookService.getRelatedBooks(categoryId, book.getId(), 4));
        return "book/detail";
    }

    @GetMapping("/search-suggest")
    @ResponseBody
    public List<Map<String, Object>> searchSuggestions(@RequestParam(defaultValue = "") String keyword) {
        String safeKeyword = keyword == null ? "" : keyword.trim();
        if (safeKeyword.isEmpty()) {
            return List.of();
        }

        return bookService.searchBook(safeKeyword).stream()
                .limit(8)
                .map(book -> {
                    Map<String, Object> item = new HashMap<>();
                    item.put("id", book.getId());
                    item.put("title", book.getTitle());
                    item.put("author", book.getAuthor());
                    item.put("price", book.getPrice());
                    item.put("category", book.getCategory() != null ? book.getCategory().getName() : "");
                    return item;
                })
                .collect(Collectors.toList());
    }

    private Book toBookEntity(BookFormVm form) {
        if (form.getCategoryId() == null) {
            throw new IllegalArgumentException("Vui lòng chọn danh mục.");
        }
        Category category = categoryService.getCategoryById(form.getCategoryId())
                .orElseThrow(() -> new IllegalArgumentException("Danh mục không hợp lệ."));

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
            result.reject("book.invalid", "Dữ liệu sách không hợp lệ.");
            return;
        }

        String lower = message.toLowerCase();
        if (lower.contains("tồn kho")) {
            result.rejectValue("stock", "stock.invalid", message);
            return;
        }
        if (lower.contains("danh mục")) {
            result.rejectValue("categoryId", "category.invalid", message);
            return;
        }
        if (lower.contains("ảnh") || lower.contains("tệp")) {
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
            throw new IllegalArgumentException("Không thể tải ảnh lên.");
        }
    }

    private void validateImageFile(MultipartFile imageFile) {
        if (imageFile == null || imageFile.isEmpty()) {
            throw new IllegalArgumentException("Vui lòng chọn tệp ảnh.");
        }
        if (imageFile.getSize() > MAX_IMAGE_SIZE_BYTES) {
            throw new IllegalArgumentException("Ảnh tải lên không được vượt quá 5MB.");
        }

        String contentType = imageFile.getContentType();
        if (contentType == null || !ALLOWED_IMAGE_TYPES.contains(contentType.toLowerCase())) {
            throw new IllegalArgumentException("Chỉ chấp nhận tệp ảnh JPG, PNG, GIF hoặc WEBP.");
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

    private String resolveRedirectTarget(String returnUrl) {
        if (returnUrl == null || returnUrl.isBlank()) {
            return "/books";
        }
        String trimmed = returnUrl.trim();
        if (trimmed.startsWith("/books")) {
            return trimmed;
        }
        return "/books";
    }
}
