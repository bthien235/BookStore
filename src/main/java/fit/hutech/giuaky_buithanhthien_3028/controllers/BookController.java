package fit.hutech.giuaky_buithanhthien_3028.controllers;

import fit.hutech.giuaky_buithanhthien_3028.daos.Item;
import fit.hutech.giuaky_buithanhthien_3028.entities.Book;
import fit.hutech.giuaky_buithanhthien_3028.services.BookService;
import fit.hutech.giuaky_buithanhthien_3028.services.CartService;
import fit.hutech.giuaky_buithanhthien_3028.services.CategoryService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;

import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.validation.BindingResult;
import org.springframework.web.bind.annotation.*;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.multipart.MultipartFile;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

import jakarta.servlet.http.HttpSession;
import jakarta.validation.constraints.NotNull;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.nio.file.StandardCopyOption;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.stream.Collectors;

@Controller
@RequestMapping("/books")
@RequiredArgsConstructor
public class BookController {
        private final BookService bookService;
        private final CategoryService categoryService;
        private final CartService cartService;

        @GetMapping
        public String showAllBooks(
                        @NotNull Model model,
                        @RequestParam(defaultValue = "0") Integer pageNo,
                        @RequestParam(defaultValue = "10") Integer pageSize,
                        @RequestParam(defaultValue = "id") String sortBy) {
                model.addAttribute("books", bookService.getAllBooks(pageNo,
                                pageSize, sortBy));
                model.addAttribute("currentPage", pageNo);
                model.addAttribute("categories",
                                categoryService.getAllCategories());
                model.addAttribute("totalPages",
                                (int) Math.ceil((double) bookService.getTotalBooks() / pageSize));
                model.addAttribute("keyword", "");
                return "book/list";
        }

        @PostMapping("/add-to-cart")
        public Object addToCart(HttpSession session,
                        @RequestParam long id,
                        @RequestParam(defaultValue = "1") int quantity,
                        @RequestHeader(value = "X-Requested-With", required = false) String requestedWith,
                        RedirectAttributes redirectAttributes) {
                boolean isAjax = "XMLHttpRequest".equalsIgnoreCase(requestedWith);
                int safeQuantity = Math.max(1, quantity);

                var bookOpt = bookService.getBookById(id);
                if (bookOpt.isEmpty()) {
                        if (isAjax) {
                                Map<String, Object> body = new HashMap<>();
                                body.put("success", false);
                                body.put("message", "Không tìm thấy sách.");
                                return ResponseEntity.status(HttpStatus.NOT_FOUND).body(body);
                        }
                        redirectAttributes.addFlashAttribute("cartError", "Không tìm thấy sách.");
                        return "redirect:/books";
                }

                var book = bookOpt.get();
                var cart = cartService.getCart(session);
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
                return "redirect:/books";
        }

        @GetMapping("/add")
        public String showAddForm(Model model) {
                model.addAttribute("book", new Book());
                model.addAttribute("categories", categoryService.getAllCategories());
                return "book/add";
        }

        @PostMapping("/add")
        public String addBook(@Valid @ModelAttribute Book book,
                        BindingResult result,
                        @RequestParam(value = "imageMode", defaultValue = "URL") String imageMode,
                        @RequestParam(value = "imageFile", required = false) MultipartFile imageFile,
                        Model model) {
                if (result.hasErrors()) {
                        model.addAttribute("categories", categoryService.getAllCategories());
                        return "book/add";
                }

                String resolvedImageUrl = resolveImageSource(book.getImageUrl(), imageFile, imageMode, null);
                book.setImageUrl(resolvedImageUrl);
                bookService.addBook(book);
                return "redirect:/books";
        }

        @GetMapping("/edit/{id}")
        public String showEditForm(@PathVariable Long id, Model model) {
                Book book = bookService.getBookById(id)
                                .orElseThrow(() -> new IllegalArgumentException("ID sách không hợp lệ: " + id));
                model.addAttribute("book", book);
                model.addAttribute("categories", categoryService.getAllCategories());
                return "book/edit";
        }

        @PostMapping("/edit")
        public String updateBook(@Valid @ModelAttribute Book book,
                        BindingResult result,
                        @RequestParam(value = "imageMode", defaultValue = "URL") String imageMode,
                        @RequestParam(value = "imageFile", required = false) MultipartFile imageFile,
                        Model model) {
                if (result.hasErrors()) {
                        model.addAttribute("categories", categoryService.getAllCategories());
                        return "book/edit";
                }

                String existingImageUrl = bookService.getBookById(book.getId())
                                .map(Book::getImageUrl)
                                .orElse(null);
                String resolvedImageUrl = resolveImageSource(book.getImageUrl(), imageFile, imageMode, existingImageUrl);
                book.setImageUrl(resolvedImageUrl);
                bookService.updateBook(book);
                return "redirect:/books";
        }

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
        public String searchBooks(
                        @RequestParam String keyword,
                        @NotNull Model model) {
                model.addAttribute("books", bookService.searchBook(keyword));
                model.addAttribute("categories", categoryService.getAllCategories());
                model.addAttribute("currentPage", 0);
                model.addAttribute("totalPages", 1);
                model.addAttribute("keyword", keyword);
                return "book/list";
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
                try {
                        Path uploadDir = Paths.get("uploads");
                        if (!Files.exists(uploadDir)) {
                                Files.createDirectories(uploadDir);
                        }

                        String originalName = imageFile.getOriginalFilename();
                        String extension = "";
                        if (originalName != null && originalName.contains(".")) {
                                extension = originalName.substring(originalName.lastIndexOf('.'));
                        }

                        String generatedName = UUID.randomUUID() + extension;
                        Path targetPath = uploadDir.resolve(generatedName);
                        Files.copy(imageFile.getInputStream(), targetPath, StandardCopyOption.REPLACE_EXISTING);
                        return "/uploads/" + generatedName;
                } catch (IOException e) {
                        throw new RuntimeException("Không thể tải ảnh lên", e);
                }
        }
}
