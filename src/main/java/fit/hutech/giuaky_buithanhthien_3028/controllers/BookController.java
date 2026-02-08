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

import jakarta.servlet.http.HttpSession;
import jakarta.validation.constraints.NotNull;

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
                        @RequestParam(defaultValue = "20") Integer pageSize,
                        @RequestParam(defaultValue = "id") String sortBy) {
                model.addAttribute("books", bookService.getAllBooks(pageNo,
                                pageSize, sortBy));
                model.addAttribute("currentPage", pageNo);
                model.addAttribute("categories",
                                categoryService.getAllCategories());
                model.addAttribute("totalPages",
                                bookService.getAllBooks(pageNo, pageSize, sortBy).size() / pageSize);
                return "book/list";
        }

        @PostMapping("/add-to-cart")
        public String addToCart(HttpSession session,
                        @RequestParam long id,
                        @RequestParam String name,
                        @RequestParam double price,
                        @RequestParam(defaultValue = "1") int quantity) {
                var cart = cartService.getCart(session);
                cart.addItems(new Item(id, name, price, quantity));
                cartService.updateCart(session, cart);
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
                return "book/list";
        }
}