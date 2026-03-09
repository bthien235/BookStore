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
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

import jakarta.servlet.http.HttpSession;
import jakarta.validation.constraints.NotNull;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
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
                                body.put("message", "Khong tim thay sach.");
                                return ResponseEntity.status(HttpStatus.NOT_FOUND).body(body);
                        }
                        redirectAttributes.addFlashAttribute("cartError", "Khong tim thay sach.");
                        return "redirect:/books";
                }

                var book = bookOpt.get();
                var cart = cartService.getCart(session);
                cart.addItems(new Item(book.getId(), book.getTitle(), book.getPrice(), safeQuantity));
                cartService.updateCart(session, cart);

                if (isAjax) {
                        Map<String, Object> body = new HashMap<>();
                        body.put("success", true);
                        body.put("message", "Da them vao gio hang.");
                        body.put("totalQuantity", cartService.getSumQuantity(session));
                        return ResponseEntity.ok(body);
                }

                redirectAttributes.addFlashAttribute("cartMessage", "Da them sach vao gio hang.");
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
                        Model model) {
                if (result.hasErrors()) {
                        model.addAttribute("categories", categoryService.getAllCategories());
                        return "book/add";
                }
                bookService.addBook(book);
                return "redirect:/books";
        }

        @GetMapping("/edit/{id}")
        public String showEditForm(@PathVariable Long id, Model model) {
                Book book = bookService.getBookById(id)
                                .orElseThrow(() -> new IllegalArgumentException("Invalid book Id:" + id));
                model.addAttribute("book", book);
                model.addAttribute("categories", categoryService.getAllCategories());
                return "book/edit";
        }

        @PostMapping("/edit")
        public String updateBook(@Valid @ModelAttribute Book book,
                        BindingResult result,
                        Model model) {
                if (result.hasErrors()) {
                        model.addAttribute("categories", categoryService.getAllCategories());
                        return "book/edit";
                }
                bookService.updateBook(book);
                return "redirect:/books";
        }

        @GetMapping("/delete/{id}")
        public String deleteBook(@PathVariable Long id) {
                bookService.deleteBookById(id);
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
}
