package fit.hutech.giuaky_buithanhthien_3028.services;

import fit.hutech.giuaky_buithanhthien_3028.daos.Cart;
import fit.hutech.giuaky_buithanhthien_3028.daos.Item;
import fit.hutech.giuaky_buithanhthien_3028.entities.Address;
import fit.hutech.giuaky_buithanhthien_3028.entities.Book;
import fit.hutech.giuaky_buithanhthien_3028.entities.Invoice;
import fit.hutech.giuaky_buithanhthien_3028.entities.ItemInvoice;
import fit.hutech.giuaky_buithanhthien_3028.entities.User;
import fit.hutech.giuaky_buithanhthien_3028.enums.OrderStatus;
import fit.hutech.giuaky_buithanhthien_3028.repositories.IBookRepository;
import fit.hutech.giuaky_buithanhthien_3028.repositories.IInvoiceRepository;
import fit.hutech.giuaky_buithanhthien_3028.repositories.IItemInvoiceRepository;
import jakarta.servlet.http.HttpSession;
import jakarta.validation.constraints.NotNull;
import lombok.RequiredArgsConstructor;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Isolation;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.Date;
import java.util.List;
import java.util.Optional;

@Service
@RequiredArgsConstructor
@Transactional(isolation = Isolation.SERIALIZABLE, rollbackFor = {Exception.class, Throwable.class})
public class CartService {
    private static final String CART_SESSION_KEY = "cart";

    private final IInvoiceRepository invoiceRepository;
    private final IItemInvoiceRepository itemInvoiceRepository;
    private final IBookRepository bookRepository;
    private final OrderService orderService;
    private final AddressService addressService;
    private final PricingService pricingService;

    public record CartQuantityUpdateResult(boolean adjusted, int appliedQuantity, String message) {
    }

    public Cart getCart(@NotNull HttpSession session) {
        return Optional.ofNullable((Cart) session.getAttribute(CART_SESSION_KEY))
                .orElseGet(() -> {
                    Cart cart = new Cart();
                    session.setAttribute(CART_SESSION_KEY, cart);
                    return cart;
                });
    }

    public void updateCart(@NotNull HttpSession session, Cart cart) {
        session.setAttribute(CART_SESSION_KEY, cart);
    }

    public void removeCart(@NotNull HttpSession session) {
        session.removeAttribute(CART_SESSION_KEY);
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
        Authentication authentication = SecurityContextHolder.getContext().getAuthentication();
        User currentUser = (User) authentication.getPrincipal();
        Address defaultAddress = addressService.getDefaultAddressOrNull(currentUser.getId());
        if (defaultAddress == null) {
            throw new IllegalArgumentException("Vui lòng thêm địa chỉ giao hàng trước khi đặt hàng.");
        }
        saveCart(session, currentUser, defaultAddress.getId(), null);
    }

    public Invoice saveCart(@NotNull HttpSession session, User currentUser, Long addressId, String voucherCode) {
        Cart cart = getCart(session);
        if (cart.getCartItems().isEmpty()) {
            throw new IllegalArgumentException("Giỏ hàng đang trống.");
        }

        validateCartStock(cart);
        Address selectedAddress = addressService.getAddressOfUser(addressId, currentUser.getId());
        PricingService.CheckoutPricing pricing = pricingService.calculateCheckout(cart, selectedAddress, voucherCode, currentUser.getId());

        cart.getCartItems().forEach(item -> deductStock(item.getBookId(), item.getQuantity()));

        Invoice invoice = buildInvoice(currentUser, selectedAddress, pricing, "CASH", "PAID", OrderStatus.CONFIRMED);
        invoice = invoiceRepository.save(invoice);
        saveInvoiceItems(cart, invoice);
        pricingService.consumeVoucher(pricing.voucher(), currentUser, invoice.getId());
        orderService.setInitialStatus(invoice, OrderStatus.CONFIRMED, currentUser.getUsername(), "Đơn hàng tiền mặt đã được tạo.");

        removeCart(session);
        return invoice;
    }

    public Invoice createPendingMomoInvoice(@NotNull HttpSession session, User currentUser, Long addressId, String voucherCode, String paymentMethod) {
        Cart cart = getCart(session);
        if (cart.getCartItems().isEmpty()) {
            throw new IllegalArgumentException("Giỏ hàng đang trống.");
        }

        validateCartStock(cart);
        Address selectedAddress = addressService.getAddressOfUser(addressId, currentUser.getId());
        PricingService.CheckoutPricing pricing = pricingService.calculateCheckout(cart, selectedAddress, voucherCode, currentUser.getId());

        Invoice invoice = buildInvoice(currentUser, selectedAddress, pricing, paymentMethod, "PENDING", OrderStatus.PENDING);
        invoice = invoiceRepository.save(invoice);
        saveInvoiceItems(cart, invoice);
        pricingService.consumeVoucher(pricing.voucher(), currentUser, invoice.getId());
        orderService.setInitialStatus(invoice, OrderStatus.PENDING, currentUser.getUsername(), "Đơn hàng MoMo đang chờ thanh toán.");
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
}
