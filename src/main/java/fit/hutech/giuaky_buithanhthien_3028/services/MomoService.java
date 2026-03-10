package fit.hutech.giuaky_buithanhthien_3028.services;

import fit.hutech.giuaky_buithanhthien_3028.config.MomoProperties;
import fit.hutech.giuaky_buithanhthien_3028.controllers.MomoApiClient;
import fit.hutech.giuaky_buithanhthien_3028.daos.Cart;
import fit.hutech.giuaky_buithanhthien_3028.entities.Invoice;
import fit.hutech.giuaky_buithanhthien_3028.entities.User;
import fit.hutech.giuaky_buithanhthien_3028.enums.OrderStatus;
import fit.hutech.giuaky_buithanhthien_3028.model.CreateMomoRequest;
import fit.hutech.giuaky_buithanhthien_3028.model.CreateMomoResponse;
import fit.hutech.giuaky_buithanhthien_3028.repositories.IInvoiceRepository;
import fit.hutech.giuaky_buithanhthien_3028.repositories.IUserRepository;
import jakarta.servlet.http.HttpSession;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.security.oauth2.core.user.OAuth2User;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import javax.crypto.Mac;
import javax.crypto.spec.SecretKeySpec;
import java.nio.charset.StandardCharsets;
import java.util.UUID;

@Service
@RequiredArgsConstructor
@Slf4j
public class MomoService {

    public static final String SESSION_CHECKOUT_MODE = "checkoutMode";
    public static final String SESSION_CHECKOUT_ADDRESS_ID = "checkoutAddressId";
    public static final String SESSION_CHECKOUT_VOUCHER_CODE = "checkoutVoucherCode";

    private final MomoProperties momoProperties;
    private final MomoApiClient momoApiClient;
    private final CartService cartService;
    private final IInvoiceRepository invoiceRepository;
    private final IUserRepository userRepository;
    private final OrderService orderService;
    private final PricingService pricingService;

    @Transactional(rollbackFor = {Exception.class, Throwable.class})
    public CreateMomoResponse createQR(HttpSession session, String paymentMethod) {
        String checkoutMode = resolveCheckoutMode(session.getAttribute(SESSION_CHECKOUT_MODE));
        Cart cart = isBuyNowMode(checkoutMode)
                ? cartService.getBuyNowCart(session)
                : cartService.getCart(session);
        if (cart.getCartItems().isEmpty()) {
            throw new IllegalArgumentException("Giỏ hàng đang trống.");
        }

        cartService.validateCartStock(cart);

        User currentUser = resolveCurrentUser();

        Long addressId = resolveAddressId(session.getAttribute(SESSION_CHECKOUT_ADDRESS_ID));
        String voucherCode = resolveVoucherCode(session.getAttribute(SESSION_CHECKOUT_VOUCHER_CODE));
        if (addressId == null) {
            throw new IllegalArgumentException("Vui lòng chọn địa chỉ giao hàng trước khi thanh toán MoMo.");
        }

        Invoice invoice = isBuyNowMode(checkoutMode)
                ? cartService.createPendingMomoInvoiceFromCheckoutCart(cart, currentUser, addressId, voucherCode, paymentMethod)
                : cartService.createPendingMomoInvoice(session, currentUser, addressId, voucherCode, paymentMethod);
        String orderId = invoice.getId();

        String orderInfo = "Thanh toán đơn hàng: " + orderId;
        String requestId = UUID.randomUUID().toString();
        String extraData = voucherCode == null ? "" : voucherCode;
        long amount = invoice.getFinalTotal() == null
                ? Math.round(invoice.getPrice())
                : Math.round(invoice.getFinalTotal());

        String rawSignature = String.format(
                "accessKey=%s&amount=%s&extraData=%s&ipnUrl=%s&orderId=%s&orderInfo=%s&partnerCode=%s&redirectUrl=%s&requestId=%s&requestType=%s",
                momoProperties.getAccessKey(),
                amount,
                extraData,
                momoProperties.getIpnUrl(),
                orderId,
                orderInfo,
                momoProperties.getPartnerCode(),
                momoProperties.getReturnUrl(),
                requestId,
                momoProperties.getRequestType()
        );

        String signature;
        try {
            signature = signHmacSHA256(rawSignature, momoProperties.getSecretKey());
        } catch (Exception e) {
            log.error("MoMo sign error", e);
            throw new RuntimeException("Cannot sign MoMo request");
        }

        CreateMomoRequest request = CreateMomoRequest.builder()
                .partnerCode(momoProperties.getPartnerCode())
                .requestType(momoProperties.getRequestType())
                .ipnUrl(momoProperties.getIpnUrl())
                .redirectUrl(momoProperties.getReturnUrl())
                .orderId(orderId)
                .orderInfo(orderInfo)
                .requestId(requestId)
                .extraData(extraData)
                .amount(amount)
                .signature(signature)
                .lang("vi")
                .build();

        CreateMomoResponse response = momoApiClient.createMomoQR(request);
        if (isBuyNowMode(checkoutMode)) {
            cartService.clearBuyNowCart(session);
        } else {
            cartService.removeCart(session);
        }
        session.removeAttribute(SESSION_CHECKOUT_MODE);
        session.removeAttribute(SESSION_CHECKOUT_ADDRESS_ID);
        session.removeAttribute(SESSION_CHECKOUT_VOUCHER_CODE);
        return response;
    }

    @Transactional(rollbackFor = {Exception.class, Throwable.class})
    public void processPaymentCallback(String orderId, int resultCode, String message) {
        log.info("Processing MoMo callback - orderId: {}, resultCode: {}, message: {}", orderId, resultCode, message);

        Invoice invoice = invoiceRepository.findById(orderId)
                .orElseThrow(() -> new IllegalArgumentException("Không tìm thấy đơn hàng: " + orderId));

        if ("PAID".equalsIgnoreCase(invoice.getPaymentStatus())) {
            log.info("Skip callback because invoice is already PAID: {}", orderId);
            return;
        }
        if (OrderStatus.CANCELED.equals(invoice.getOrderStatus())) {
            log.info("Skip callback because invoice is already CANCELED: {}", orderId);
            return;
        }

        if (resultCode == 0) {
            try {
                cartService.deductStockForInvoice(invoice);
            } catch (IllegalArgumentException e) {
                invoice.setPaymentStatus("FAILED");
                invoiceRepository.save(invoice);
                pricingService.releaseVoucherUsage(orderId);
                orderService.transitionStatus(invoice.getId(), OrderStatus.CANCELED, "SYSTEM", "Thanh toán thành công nhưng trừ kho thất bại.");
                log.error("Stock deduction failed for invoice: {}, reason: {}", orderId, e.getMessage());
                return;
            }

            invoice.setPaymentStatus("PAID");
            invoiceRepository.save(invoice);
            orderService.transitionStatus(invoice.getId(), OrderStatus.CONFIRMED, "SYSTEM", "Thanh toán MoMo thành công.");
            log.info("Payment successful for invoice: {}", orderId);
        } else {
            invoice.setPaymentStatus("FAILED");
            invoiceRepository.save(invoice);
            pricingService.releaseVoucherUsage(orderId);
            orderService.transitionStatus(invoice.getId(), OrderStatus.CANCELED, "SYSTEM", "Thanh toán MoMo thất bại: " + message);
            log.error("Payment failed for invoice: {}, reason: {}", orderId, message);
        }
    }

    private Long resolveAddressId(Object sessionValue) {
        if (sessionValue == null) {
            return null;
        }
        if (sessionValue instanceof Long value) {
            return value;
        }
        if (sessionValue instanceof Integer value) {
            return value.longValue();
        }
        try {
            return Long.parseLong(String.valueOf(sessionValue));
        } catch (NumberFormatException ignored) {
            return null;
        }
    }

    private String resolveVoucherCode(Object sessionValue) {
        if (sessionValue == null) {
            return null;
        }
        String value = String.valueOf(sessionValue).trim();
        return value.isEmpty() ? null : value;
    }

    private String resolveCheckoutMode(Object sessionValue) {
        if (sessionValue == null) {
            return "cart";
        }
        return String.valueOf(sessionValue).trim();
    }

    private User resolveCurrentUser() {
        Authentication authentication = SecurityContextHolder.getContext().getAuthentication();
        if (authentication == null || !authentication.isAuthenticated()) {
            throw new IllegalArgumentException("Khong xac dinh duoc nguoi dung hien tai.");
        }

        Object principal = authentication.getPrincipal();
        if (principal instanceof User user && user.getUsername() != null) {
            return userRepository.findByUsername(user.getUsername())
                    .orElseThrow(() -> new IllegalArgumentException("Khong tim thay tai khoan hien tai."));
        }
        if (principal instanceof UserDetails userDetails) {
            return userRepository.findByUsername(userDetails.getUsername())
                    .orElseThrow(() -> new IllegalArgumentException("Khong tim thay tai khoan hien tai."));
        }
        if (principal instanceof OAuth2User oAuth2User) {
            String email = oAuth2User.getAttribute("email");
            String username = (email != null && !email.isBlank()) ? email : oAuth2User.getName();
            return userRepository.findByUsername(username)
                    .orElseThrow(() -> new IllegalArgumentException("Khong tim thay tai khoan hien tai."));
        }
        if (principal instanceof String username && !"anonymousUser".equalsIgnoreCase(username)) {
            return userRepository.findByUsername(username)
                    .orElseThrow(() -> new IllegalArgumentException("Khong tim thay tai khoan hien tai."));
        }

        throw new IllegalArgumentException("Khong xac dinh duoc nguoi dung hien tai.");
    }

    private boolean isBuyNowMode(String checkoutMode) {
        return "buy-now".equalsIgnoreCase(checkoutMode);
    }

    private String signHmacSHA256(String data, String key) throws Exception {
        Mac hmacSHA256 = Mac.getInstance("HmacSHA256");
        SecretKeySpec secretKey = new SecretKeySpec(key.getBytes(StandardCharsets.UTF_8), "HmacSHA256");
        hmacSHA256.init(secretKey);

        byte[] hash = hmacSHA256.doFinal(data.getBytes(StandardCharsets.UTF_8));
        StringBuilder hexString = new StringBuilder();
        for (byte b : hash) {
            String hex = Integer.toHexString(0xff & b);
            if (hex.length() == 1) {
                hexString.append('0');
            }
            hexString.append(hex);
        }
        return hexString.toString();
    }
}
