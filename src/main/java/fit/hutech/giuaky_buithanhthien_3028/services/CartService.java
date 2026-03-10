package fit.hutech.giuaky_buithanhthien_3028.services;

import fit.hutech.giuaky_buithanhthien_3028.daos.Cart;
import fit.hutech.giuaky_buithanhthien_3028.daos.Item;
import fit.hutech.giuaky_buithanhthien_3028.entities.Address;
import fit.hutech.giuaky_buithanhthien_3028.entities.Book;
import fit.hutech.giuaky_buithanhthien_3028.entities.CartItemSnapshot;
import fit.hutech.giuaky_buithanhthien_3028.entities.Invoice;
import fit.hutech.giuaky_buithanhthien_3028.entities.ItemInvoice;
import fit.hutech.giuaky_buithanhthien_3028.entities.User;
import fit.hutech.giuaky_buithanhthien_3028.enums.OrderStatus;
import fit.hutech.giuaky_buithanhthien_3028.repositories.IBookRepository;
import fit.hutech.giuaky_buithanhthien_3028.repositories.ICartItemSnapshotRepository;
import fit.hutech.giuaky_buithanhthien_3028.repositories.IInvoiceRepository;
import fit.hutech.giuaky_buithanhthien_3028.repositories.IItemInvoiceRepository;
import fit.hutech.giuaky_buithanhthien_3028.repositories.IUserRepository;
import jakarta.servlet.http.HttpSession;
import jakarta.validation.constraints.NotNull;
import lombok.RequiredArgsConstructor;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.oauth2.core.user.OAuth2User;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.ArrayList;
import java.util.Date;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;

@Service
@RequiredArgsConstructor
@Transactional(rollbackFor = {Exception.class, Throwable.class})
public class CartService {
    private static final String CART_SESSION_KEY = "cart";
    private static final String BUY_NOW_CART_SESSION_KEY = "buyNowCart";

    private final IInvoiceRepository invoiceRepository;
    private final IItemInvoiceRepository itemInvoiceRepository;
    private final IBookRepository bookRepository;
    private final ICartItemSnapshotRepository cartItemSnapshotRepository;
    private final IUserRepository userRepository;
    private final OrderService orderService;
    private final AddressService addressService;
    private final PricingService pricingService;

    public record CartQuantityUpdateResult(boolean adjusted, int appliedQuantity, String message) {
    }

    public Cart getCart(@NotNull HttpSession session) {
        Cart sessionCart = (Cart) session.getAttribute(CART_SESSION_KEY);
        if (sessionCart != null) {
            return sessionCart;
        }

        Cart cart = loadCartFromCurrentUser().orElseGet(Cart::new);
        session.setAttribute(CART_SESSION_KEY, cart);
        return cart;
    }

    public void updateCart(@NotNull HttpSession session, Cart cart) {
        session.setAttribute(CART_SESSION_KEY, cart);
        persistCartToCurrentUser(cart);
    }

    public void removeCart(@NotNull HttpSession session) {
        session.removeAttribute(CART_SESSION_KEY);
        persistCartToCurrentUser(new Cart());
    }

    public void setBuyNowCart(@NotNull HttpSession session, @NotNull Cart buyNowCart) {
        session.setAttribute(BUY_NOW_CART_SESSION_KEY, buyNowCart);
    }

    public Cart getBuyNowCart(@NotNull HttpSession session) {
        Cart buyNowCart = (Cart) session.getAttribute(BUY_NOW_CART_SESSION_KEY);
        return buyNowCart == null ? new Cart() : buyNowCart;
    }

    public void clearBuyNowCart(@NotNull HttpSession session) {
        session.removeAttribute(BUY_NOW_CART_SESSION_KEY);
    }

    public int getSumQuantity(@NotNull HttpSession session) {
        return getCart(session).getCartItems().stream()
                .mapToInt(Item::getQuantity)
                .sum();
    }

    public double getSumPrice(@NotNull HttpSession session) {
        double sum = getCart(session).getCartItems().stream()
                .mapToDouble(item -> item.getPrice() * item.getQuantity())
                .sum();

        return BigDecimal.valueOf(sum)
                .setScale(0, RoundingMode.HALF_UP)
                .doubleValue();
    }

    public CartQuantityUpdateResult updateCartQuantity(@NotNull HttpSession session, Long bookId, int requestedQuantity) {
        Cart cart = getCart(session);
        Item targetItem = cart.getCartItems().stream()
                .filter(item -> bookId.equals(item.getBookId()))
                .findFirst()
                .orElseThrow(() -> new IllegalArgumentException("Không tìm thấy sách trong giỏ hàng."));

        int safeRequestedQuantity = Math.max(1, requestedQuantity);
        Book book = getRequiredActiveBook(bookId);
        int stock = safeStock(book.getStock());

        if (stock <= 0) {
            cart.removeItems(bookId);
            updateCart(session, cart);
            return new CartQuantityUpdateResult(true, 0, "Sách đã hết hàng và đã được xóa khỏi giỏ.");
        }

        int appliedQuantity = Math.min(safeRequestedQuantity, stock);
        targetItem.setQuantity(appliedQuantity);
        updateCart(session, cart);

        if (appliedQuantity < safeRequestedQuantity) {
            return new CartQuantityUpdateResult(
                    true,
                    appliedQuantity,
                    "Số lượng vượt tồn kho. Đã tự động cập nhật về " + appliedQuantity + "."
            );
        }

        return new CartQuantityUpdateResult(false, appliedQuantity, "Đã cập nhật số lượng.");
    }

    public void validateCartStock(@NotNull Cart cart) {
        for (Item item : cart.getCartItems()) {
            Book book = getRequiredActiveBook(item.getBookId());
            int stock = safeStock(book.getStock());
            if (item.getQuantity() > stock) {
                throw new IllegalArgumentException(
                        "Sách \"" + book.getTitle() + "\" chỉ còn " + stock + " quyển trong kho."
                );
            }
        }
    }

    public void validateCartStock(@NotNull HttpSession session) {
        validateCartStock(getCart(session));
    }

    public void deductStockForInvoice(@NotNull Invoice invoice) {
        List<ItemInvoice> itemInvoices = invoice.getItemInvoices();
        if (itemInvoices == null || itemInvoices.isEmpty()) {
            return;
        }

        for (ItemInvoice itemInvoice : itemInvoices) {
            if (itemInvoice.getBook() == null || itemInvoice.getBook().getId() == null) {
                throw new IllegalArgumentException("Không thể trừ kho vì dữ liệu sách không hợp lệ.");
            }
            deductStock(itemInvoice.getBook().getId(), itemInvoice.getQuantity());
        }
    }

    public void saveCart(@NotNull HttpSession session) {
        User currentUser = resolveCurrentUser()
                .orElseThrow(() -> new IllegalArgumentException("Khong xac dinh duoc nguoi dung hien tai."));
        Address defaultAddress = addressService.getDefaultAddressOrNull(currentUser.getId());
        if (defaultAddress == null) {
            throw new IllegalArgumentException("Vui lòng thêm địa chỉ giao hàng trước khi đặt hàng.");
        }
        saveCart(session, currentUser, defaultAddress.getId(), null);
    }

    public Invoice saveCart(@NotNull HttpSession session, User currentUser, Long addressId, String voucherCode) {
        Cart cart = getCart(session);
        Invoice invoice = saveCartFromCheckoutCart(cart, currentUser, addressId, voucherCode);
        removeCart(session);
        return invoice;
    }

    public Invoice saveCartFromCheckoutCart(@NotNull Cart checkoutCart, User currentUser, Long addressId, String voucherCode) {
        validateCheckoutCart(checkoutCart);
        validateCartStock(checkoutCart);
        Address selectedAddress = addressService.getAddressOfUser(addressId, currentUser.getId());
        PricingService.CheckoutPricing pricing = pricingService.calculateCheckout(checkoutCart, selectedAddress, voucherCode, currentUser.getId());

        checkoutCart.getCartItems().forEach(item -> deductStock(item.getBookId(), item.getQuantity()));

        Invoice invoice = buildInvoice(currentUser, selectedAddress, pricing, "CASH", "PAID", OrderStatus.CONFIRMED);
        invoice = invoiceRepository.save(invoice);
        saveInvoiceItems(checkoutCart, invoice);
        pricingService.consumeVoucher(pricing.voucher(), currentUser, invoice.getId());
        orderService.setInitialStatus(invoice, OrderStatus.CONFIRMED, currentUser.getUsername(), "Don hang tien mat da duoc tao.");
        return invoice;
    }

    public Invoice createPendingMomoInvoice(@NotNull HttpSession session, User currentUser, Long addressId, String voucherCode, String paymentMethod) {
        Cart cart = getCart(session);
        return createPendingMomoInvoiceFromCheckoutCart(cart, currentUser, addressId, voucherCode, paymentMethod);
    }

    public Invoice createPendingMomoInvoiceFromCheckoutCart(@NotNull Cart checkoutCart,
                                                            User currentUser,
                                                            Long addressId,
                                                            String voucherCode,
                                                            String paymentMethod) {
        validateCheckoutCart(checkoutCart);
        validateCartStock(checkoutCart);
        Address selectedAddress = addressService.getAddressOfUser(addressId, currentUser.getId());
        PricingService.CheckoutPricing pricing = pricingService.calculateCheckout(checkoutCart, selectedAddress, voucherCode, currentUser.getId());

        Invoice invoice = buildInvoice(currentUser, selectedAddress, pricing, paymentMethod, "PENDING", OrderStatus.PENDING);
        invoice = invoiceRepository.save(invoice);
        saveInvoiceItems(checkoutCart, invoice);
        pricingService.consumeVoucher(pricing.voucher(), currentUser, invoice.getId());
        orderService.setInitialStatus(invoice, OrderStatus.PENDING, currentUser.getUsername(), "Don hang MoMo dang cho thanh toan.");
        return invoice;
    }

    private Book getRequiredActiveBook(Long bookId) {
        return bookRepository.findActiveById(bookId)
                .orElseThrow(() -> new IllegalArgumentException("Sách không tồn tại hoặc đã ngừng kinh doanh."));
    }

    private void deductStock(Long bookId, int quantity) {
        if (quantity <= 0) {
            throw new IllegalArgumentException("Số lượng không hợp lệ.");
        }

        int affectedRows = bookRepository.deductStockIfEnough(bookId, quantity);
        if (affectedRows == 0) {
            Book currentBook = getRequiredActiveBook(bookId);
            throw new IllegalArgumentException(
                    "Sách \"" + currentBook.getTitle() + "\" không đủ tồn kho (còn " + safeStock(currentBook.getStock()) + ")."
            );
        }
    }

    private int safeStock(Integer stock) {
        return stock == null ? 0 : Math.max(stock, 0);
    }

    private void validateCheckoutCart(Cart checkoutCart) {
        if (checkoutCart == null || checkoutCart.getCartItems() == null || checkoutCart.getCartItems().isEmpty()) {
            throw new IllegalArgumentException("Gio hang dang trong.");
        }
    }

    private Invoice buildInvoice(User currentUser,
                                 Address selectedAddress,
                                 PricingService.CheckoutPricing pricing,
                                 String paymentMethod,
                                 String paymentStatus,
                                 OrderStatus orderStatus) {
        Invoice invoice = new Invoice();
        invoice.setInvoiceDate(new Date());
        invoice.setSubtotal(pricing.subtotalAsDouble());
        invoice.setShippingFee(pricing.shippingFeeAsDouble());
        invoice.setDiscountAmount(pricing.discountAmountAsDouble());
        invoice.setFinalTotal(pricing.finalTotalAsDouble());
        invoice.setPrice(pricing.finalTotalAsDouble());
        invoice.setVoucherCode(pricing.appliedVoucherCode());
        invoice.setReceiverName(selectedAddress.getReceiverName());
        invoice.setReceiverPhone(selectedAddress.getPhone());
        invoice.setReceiverAddress(selectedAddress.toCompactAddress());
        invoice.setPaymentMethod(paymentMethod);
        invoice.setPaymentStatus(paymentStatus);
        invoice.setOrderStatus(orderStatus);
        invoice.setUser(currentUser);
        return invoice;
    }

    private void saveInvoiceItems(Cart cart, Invoice invoice) {
        cart.getCartItems().forEach(item -> {
            ItemInvoice itemInvoice = new ItemInvoice();
            itemInvoice.setInvoice(invoice);
            itemInvoice.setQuantity(item.getQuantity());
            itemInvoice.setUnitPrice(item.getPrice());
            itemInvoice.setBook(getRequiredActiveBook(item.getBookId()));
            itemInvoiceRepository.save(itemInvoice);
        });
    }

    private Optional<Cart> loadCartFromCurrentUser() {
        return resolveCurrentUser().map(user -> {
            Cart loadedCart = new Cart();
            List<Item> normalizedItems = new ArrayList<>();
            List<CartItemSnapshot> snapshots = cartItemSnapshotRepository.findByUserId(user.getId());
            for (CartItemSnapshot snapshotItem : snapshots) {
                if (snapshotItem == null || snapshotItem.getBook() == null || snapshotItem.getBook().getId() == null) {
                    continue;
                }
                Long bookId = snapshotItem.getBook().getId();
                Optional<Book> bookOpt = bookRepository.findActiveById(bookId);
                if (bookOpt.isEmpty()) {
                    continue;
                }

                Book book = bookOpt.get();
                int stock = safeStock(book.getStock());
                if (stock <= 0) {
                    continue;
                }

                int quantity = Math.min(Math.max(Optional.ofNullable(snapshotItem.getQuantity()).orElse(1), 1), stock);
                normalizedItems.add(new Item(book.getId(), book.getTitle(), book.getPrice(), quantity));
            }

            loadedCart.setCartItems(normalizedItems);
            persistCartToUser(user, loadedCart);
            return loadedCart;
        });
    }

    private void persistCartToCurrentUser(Cart cart) {
        resolveCurrentUser().ifPresent(user -> persistCartToUser(user, cart));
    }

    private void persistCartToUser(User user, Cart cart) {
        if (user == null) {
            return;
        }

        List<Item> cartItems = cart == null ? List.of() : cart.getCartItems();
        cartItemSnapshotRepository.deleteAllByUserId(user.getId());
        cartItemSnapshotRepository.flush();

        Map<Long, Integer> quantityByBookId = new LinkedHashMap<>();
        for (Item item : cartItems) {
            if (item == null || item.getBookId() == null || item.getQuantity() <= 0) {
                continue;
            }
            quantityByBookId.merge(item.getBookId(), item.getQuantity(), Integer::sum);
        }

        List<CartItemSnapshot> snapshots = quantityByBookId.entrySet().stream()
                .map(entry -> bookRepository.findById(entry.getKey())
                        .map(book -> CartItemSnapshot.builder()
                                .user(user)
                                .book(book)
                                .quantity(entry.getValue())
                                .build())
                        .orElse(null))
                .filter(snapshot -> snapshot != null)
                .toList();

        if (!snapshots.isEmpty()) {
            cartItemSnapshotRepository.saveAll(snapshots);
        }
    }

    private Optional<User> resolveCurrentUser() {
        Authentication authentication = SecurityContextHolder.getContext().getAuthentication();
        if (authentication == null || !authentication.isAuthenticated()) {
            return Optional.empty();
        }

        Object principal = authentication.getPrincipal();
        if (principal instanceof User user && user.getUsername() != null) {
            return userRepository.findByUsername(user.getUsername());
        }

        if (principal instanceof org.springframework.security.core.userdetails.UserDetails userDetails) {
            return userRepository.findByUsername(userDetails.getUsername());
        }

        if (principal instanceof OAuth2User oAuth2User) {
            String email = oAuth2User.getAttribute("email");
            if (email != null && !email.isBlank()) {
                return userRepository.findByUsername(email);
            }
            return userRepository.findByUsername(oAuth2User.getName());
        }

        if (principal instanceof String principalName && !"anonymousUser".equalsIgnoreCase(principalName)) {
            return userRepository.findByUsername(principalName);
        }

        return Optional.empty();
    }
}


