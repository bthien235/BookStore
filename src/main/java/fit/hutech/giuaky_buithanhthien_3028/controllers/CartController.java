package fit.hutech.giuaky_buithanhthien_3028.controllers;

import fit.hutech.giuaky_buithanhthien_3028.daos.Cart;
import fit.hutech.giuaky_buithanhthien_3028.entities.Address;
import fit.hutech.giuaky_buithanhthien_3028.entities.User;
import fit.hutech.giuaky_buithanhthien_3028.enums.PaymentMethod;
import fit.hutech.giuaky_buithanhthien_3028.services.AddressService;
import fit.hutech.giuaky_buithanhthien_3028.services.CartService;
import fit.hutech.giuaky_buithanhthien_3028.services.MomoService;
import fit.hutech.giuaky_buithanhthien_3028.services.PricingService;
import fit.hutech.giuaky_buithanhthien_3028.services.UserService;
import jakarta.servlet.http.HttpSession;
import jakarta.validation.constraints.NotNull;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.security.oauth2.core.user.OAuth2User;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

@Controller
@RequestMapping("/cart")
@RequiredArgsConstructor
public class CartController {
    private static final String CHECKOUT_MODE_CART = "cart";
    private static final String CHECKOUT_MODE_BUY_NOW = "buy-now";

    private final CartService cartService;
    private final AddressService addressService;
    private final PricingService pricingService;
    private final UserService userService;

    @GetMapping
    public String showCart(HttpSession session, @NotNull Model model) {
        session.removeAttribute(MomoService.SESSION_CHECKOUT_MODE);
        var cart = cartService.getCart(session);
        int totalQuantity = cart.getCartItems().stream()
                .mapToInt(item -> item.getQuantity())
                .sum();
        double totalPrice = BigDecimal.valueOf(cart.getCartItems().stream()
                        .mapToDouble(item -> item.getPrice() * item.getQuantity())
                        .sum())
                .setScale(0, RoundingMode.HALF_UP)
                .doubleValue();

        model.addAttribute("cart", cart);
        model.addAttribute("totalPrice", totalPrice);
        model.addAttribute("totalQuantity", totalQuantity);
        return "book/cart";
    }

    @GetMapping("/removeFromCart/{id}")
    public String removeFromCart(HttpSession session, @PathVariable Long id) {
        var cart = cartService.getCart(session);
        cart.removeItems(id);
        cartService.updateCart(session, cart);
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
                                   @RequestParam(value = "mode", required = false) String checkoutMode,
                                   @RequestParam(value = "addressId", required = false) Long addressId,
                                   @RequestParam(value = "voucherCode", required = false) String voucherCode,
                                   @NotNull Model model,
                                   RedirectAttributes redirectAttributes) {
        String normalizedMode = resolveRequestedCheckoutMode(session, checkoutMode);
        session.setAttribute(MomoService.SESSION_CHECKOUT_MODE, normalizedMode);
        try {
            Cart cart = resolveCheckoutCart(session, normalizedMode);
            if (cart.getCartItems().isEmpty()) {
                return CHECKOUT_MODE_BUY_NOW.equals(normalizedMode) ? "redirect:/books" : "redirect:/cart";
            }
            cartService.validateCartStock(cart);

            User currentUser = getCurrentUser();
            List<Address> addresses = addressService.getAddressesByUser(currentUser.getId());
            if (addresses.isEmpty()) {
                redirectAttributes.addFlashAttribute("addressError", "Vui lòng thêm địa chỉ giao hàng trước khi thanh toán.");
                return "redirect:/addresses?fromCheckout=true";
            }

            Address selectedAddress = resolveSelectedAddress(addresses, currentUser.getId(), addressId);
            PricingService.CheckoutPricing pricing = pricingService.calculateCheckout(
                    cart,
                    selectedAddress,
                    voucherCode,
                    currentUser.getId()
            );

            model.addAttribute("cart", cart);
            model.addAttribute("paymentMethods", PaymentMethod.values());
            model.addAttribute("addresses", addresses);
            model.addAttribute("selectedAddressId", selectedAddress.getId());
            model.addAttribute("voucherCode", voucherCode == null ? "" : voucherCode);
            model.addAttribute("checkoutSummary", pricing);
            model.addAttribute("checkoutMode", normalizedMode);
            return "book/checkout";
        } catch (IllegalArgumentException e) {
            redirectAttributes.addFlashAttribute("cartError", e.getMessage());
            return "redirect:/cart/checkout?mode=" + normalizedMode;
        }
    }

    @PostMapping("/checkout")
    public String processCheckout(HttpSession session,
                                  @RequestParam PaymentMethod paymentMethod,
                                  @RequestParam Long addressId,
                                  @RequestParam(value = "checkoutMode", required = false) String checkoutMode,
                                  @RequestParam(required = false) String voucherCode,
                                  RedirectAttributes redirectAttributes) {
        String normalizedMode = resolveRequestedCheckoutMode(session, checkoutMode);
        try {
            Cart checkoutCart = resolveCheckoutCart(session, normalizedMode);
            if (checkoutCart.getCartItems().isEmpty()) {
                throw new IllegalArgumentException("Gio hang dang trong.");
            }

            User currentUser = getCurrentUser();
            cartService.validateCartStock(checkoutCart);
            if (paymentMethod == PaymentMethod.MOMO) {
                session.setAttribute("paymentMethod", paymentMethod.name());
                session.setAttribute(MomoService.SESSION_CHECKOUT_MODE, normalizedMode);
                session.setAttribute(MomoService.SESSION_CHECKOUT_ADDRESS_ID, addressId);
                session.setAttribute(MomoService.SESSION_CHECKOUT_VOUCHER_CODE, normalizeVoucher(voucherCode));
                return "redirect:/api/momo/create";
            }
            if (CHECKOUT_MODE_BUY_NOW.equals(normalizedMode)) {
                cartService.saveCartFromCheckoutCart(checkoutCart, currentUser, addressId, normalizeVoucher(voucherCode));
                cartService.clearBuyNowCart(session);
            } else {
                cartService.saveCart(session, currentUser, addressId, normalizeVoucher(voucherCode));
            }
            session.removeAttribute(MomoService.SESSION_CHECKOUT_MODE);
            redirectAttributes.addFlashAttribute("cartMessage", "Dat hang thanh cong.");
            return "redirect:/orders";
        } catch (IllegalArgumentException e) {
            redirectAttributes.addFlashAttribute("cartError", e.getMessage());
            return "redirect:/cart/checkout?mode=" + normalizedMode + "&addressId=" + addressId;
        }
    }

    @PostMapping("/checkout/summary")
    @ResponseBody
    public ResponseEntity<Map<String, Object>> recalculateCheckout(HttpSession session,
                                                                   @RequestParam Long addressId,
                                                                   @RequestParam(value = "checkoutMode", required = false) String checkoutMode,
                                                                   @RequestParam(required = false) String voucherCode) {
        Map<String, Object> body = new HashMap<>();
        try {
            String normalizedMode = resolveRequestedCheckoutMode(session, checkoutMode);
            Cart cart = resolveCheckoutCart(session, normalizedMode);
            cartService.validateCartStock(cart);

            User currentUser = getCurrentUser();
            Address selectedAddress = addressService.getAddressOfUser(addressId, currentUser.getId());
            PricingService.CheckoutPricing pricing = pricingService.calculateCheckout(
                    cart,
                    selectedAddress,
                    normalizeVoucher(voucherCode),
                    currentUser.getId()
            );

            body.put("success", true);
            body.put("subtotal", pricing.subtotalAsDouble());
            body.put("shippingFee", pricing.shippingFeeAsDouble());
            body.put("discountAmount", pricing.discountAmountAsDouble());
            body.put("finalTotal", pricing.finalTotalAsDouble());
            body.put("appliedVoucherCode", pricing.appliedVoucherCode());
            return ResponseEntity.ok(body);
        } catch (IllegalArgumentException e) {
            body.put("success", false);
            body.put("message", e.getMessage());
            return ResponseEntity.status(HttpStatus.BAD_REQUEST).body(body);
        }
    }

    private User getCurrentUser() {
        Authentication authentication = SecurityContextHolder.getContext().getAuthentication();
        Object principal = authentication.getPrincipal();

        if (principal instanceof User user) {
            return user;
        }

        if (principal instanceof UserDetails userDetails) {
            return userService.findByUsername(userDetails.getUsername())
                    .orElseThrow(() -> new IllegalArgumentException("Khong tim thay tai khoan hien tai."));
        }

        if (principal instanceof OAuth2User oAuth2User) {
            String email = oAuth2User.getAttribute("email");
            String username = (email != null && !email.isBlank()) ? email : oAuth2User.getName();
            return userService.findByUsername(username)
                    .orElseThrow(() -> new IllegalArgumentException("Khong tim thay tai khoan hien tai."));
        }

        if (principal instanceof String username && !"anonymousUser".equals(username)) {
            return userService.findByUsername(username)
                    .orElseThrow(() -> new IllegalArgumentException("Khong tim thay tai khoan hien tai."));
        }

        throw new IllegalArgumentException("Khong xac dinh duoc nguoi dung hien tai.");
    }

    private Address resolveSelectedAddress(List<Address> addresses, Long userId, Long requestedAddressId) {
        if (requestedAddressId != null) {
            return addressService.getAddressOfUser(requestedAddressId, userId);
        }
        return addresses.stream()
                .filter(address -> Boolean.TRUE.equals(address.getIsDefault()))
                .findFirst()
                .orElse(addresses.get(0));
    }

    private String normalizeVoucher(String voucherCode) {
        if (voucherCode == null) {
            return null;
        }
        String normalized = voucherCode.trim();
        return normalized.isEmpty() ? null : normalized;
    }

    private String normalizeCheckoutMode(String checkoutMode) {
        return CHECKOUT_MODE_BUY_NOW.equalsIgnoreCase(checkoutMode) ? CHECKOUT_MODE_BUY_NOW : CHECKOUT_MODE_CART;
    }

    private String resolveRequestedCheckoutMode(HttpSession session, String checkoutMode) {
        if (checkoutMode != null && !checkoutMode.isBlank()) {
            return normalizeCheckoutMode(checkoutMode);
        }
        Object sessionMode = session.getAttribute(MomoService.SESSION_CHECKOUT_MODE);
        if (sessionMode == null) {
            return CHECKOUT_MODE_CART;
        }
        return normalizeCheckoutMode(String.valueOf(sessionMode));
    }

    private Cart resolveCheckoutCart(HttpSession session, String checkoutMode) {
        if (CHECKOUT_MODE_BUY_NOW.equals(checkoutMode)) {
            return cartService.getBuyNowCart(session);
        }
        return cartService.getCart(session);
    }
}
