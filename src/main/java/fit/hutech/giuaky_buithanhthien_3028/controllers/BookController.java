package fit.hutech.giuaky_buithanhthien_3028.controllers;

import fit.hutech.giuaky_buithanhthien_3028.daos.Cart;
import fit.hutech.giuaky_buithanhthien_3028.daos.Item;
import fit.hutech.giuaky_buithanhthien_3028.entities.Book;
import fit.hutech.giuaky_buithanhthien_3028.services.BookService;
import fit.hutech.giuaky_buithanhthien_3028.services.CartService;
import fit.hutech.giuaky_buithanhthien_3028.services.CategoryService;
import fit.hutech.giuaky_buithanhthien_3028.services.MomoService;
import jakarta.servlet.http.HttpSession;
import jakarta.validation.constraints.NotNull;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseBody;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;
import org.springframework.web.util.UriUtils;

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
                body.put("message", "Khong tim thay sach.");
                return ResponseEntity.status(HttpStatus.NOT_FOUND).body(body);
            }
            redirectAttributes.addFlashAttribute("cartError", "Khong tim thay sach.");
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
            String message = "Sach hien da het hang.";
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
                    ? "So luong vuot ton kho. Ban chi co the them toi da " + maxCanAdd + " quyen nua."
                    : "So luong trong gio da dat gioi han ton kho.";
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
            body.put("message", "Da them vao gio hang.");
            body.put("totalQuantity", cartService.getSumQuantity(session));
            return ResponseEntity.ok(body);
        }

        redirectAttributes.addFlashAttribute("cartMessage", "Da them sach vao gio hang.");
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

    @GetMapping("/search")
    public String searchBooks(@RequestParam String keyword) {
        return "redirect:/books?keyword=" + UriUtils.encodeQueryParam(keyword, java.nio.charset.StandardCharsets.UTF_8);
    }

    @GetMapping("/{id}")
    public String showBookDetail(@PathVariable Long id, Model model, RedirectAttributes redirectAttributes) {
        var bookOpt = bookService.getBookById(id);
        if (bookOpt.isEmpty()) {
            redirectAttributes.addFlashAttribute("bookError", "Khong tim thay sach.");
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
