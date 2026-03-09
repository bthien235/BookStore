package fit.hutech.giuaky_buithanhthien_3028.controllers;

import fit.hutech.giuaky_buithanhthien_3028.enums.PaymentMethod;
import fit.hutech.giuaky_buithanhthien_3028.services.CartService;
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
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

import java.util.HashMap;
import java.util.Map;

@Controller
@RequestMapping("/cart")
@RequiredArgsConstructor
public class CartController {
    private final CartService cartService;

    @GetMapping
    public String showCart(HttpSession session,
            @NotNull Model model) {
        model.addAttribute("cart", cartService.getCart(session));
        model.addAttribute("totalPrice",
                cartService.getSumPrice(session));
        model.addAttribute("totalQuantity",
                cartService.getSumQuantity(session));
        return "book/cart";
    }

    @GetMapping("/removeFromCart/{id}")
    public String removeFromCart(HttpSession session,
            @PathVariable Long id) {
        var cart = cartService.getCart(session);
        cart.removeItems(id);
        return "redirect:/cart";
    }

    @GetMapping("/updateCart/{id}/{quantity}")
    public Object updateCart(HttpSession session,
                             @PathVariable Long id,
                             @PathVariable int quantity,
                             @RequestHeader(value = "X-Requested-With", required = false) String requestedWith,
                             RedirectAttributes redirectAttributes) {
        boolean isAjax = "XMLHttpRequest".equalsIgnoreCase(requestedWith);
        try {
            CartService.CartQuantityUpdateResult updateResult = cartService.updateCartQuantity(session, id, quantity);
            if (isAjax) {
                Map<String, Object> body = new HashMap<>();
                body.put("success", true);
                body.put("adjusted", updateResult.adjusted());
                body.put("appliedQuantity", updateResult.appliedQuantity());
                body.put("message", updateResult.message());
                body.put("totalPrice", cartService.getSumPrice(session));
                body.put("totalQuantity", cartService.getSumQuantity(session));
                return ResponseEntity.ok(body);
            }
            redirectAttributes.addFlashAttribute(updateResult.adjusted() ? "cartError" : "cartMessage", updateResult.message());
            return "redirect:/cart";
        } catch (IllegalArgumentException e) {
            if (isAjax) {
                Map<String, Object> body = new HashMap<>();
                body.put("success", false);
                body.put("message", e.getMessage());
                return ResponseEntity.status(HttpStatus.BAD_REQUEST).body(body);
            }
            redirectAttributes.addFlashAttribute("cartError", e.getMessage());
            return "redirect:/cart";
        }
    }

    @GetMapping("/clearCart")
    public String clearCart(HttpSession session) {
        cartService.removeCart(session);
        return "redirect:/cart";
    }

    @GetMapping("/checkout")
    public String showCheckoutPage(HttpSession session,
                                   @NotNull Model model,
                                   RedirectAttributes redirectAttributes) {
        try {
            var cart = cartService.getCart(session);
            if (cart.getCartItems().isEmpty()) {
                return "redirect:/cart";
            }
            cartService.validateCartStock(cart);
            model.addAttribute("cart", cart);
            model.addAttribute("totalPrice", cartService.getSumPrice(session));
            model.addAttribute("paymentMethods", PaymentMethod.values());
            return "book/checkout";
        } catch (IllegalArgumentException e) {
            redirectAttributes.addFlashAttribute("cartError", e.getMessage());
            return "redirect:/cart";
        }
    }

    @PostMapping("/checkout")
    public String processCheckout(HttpSession session,
                                  @RequestParam PaymentMethod paymentMethod,
                                  RedirectAttributes redirectAttributes) {
        try {
            cartService.validateCartStock(session);
            if (paymentMethod == PaymentMethod.MOMO) {
                session.setAttribute("paymentMethod", paymentMethod.name());
                return "redirect:/api/momo/create";
            }
            cartService.saveCart(session);
            redirectAttributes.addFlashAttribute("cartMessage", "Đặt hàng thành công.");
            return "redirect:/orders";
        } catch (IllegalArgumentException e) {
            redirectAttributes.addFlashAttribute("cartError", e.getMessage());
            return "redirect:/cart";
        }
    }
}
