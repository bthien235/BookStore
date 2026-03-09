package fit.hutech.giuaky_buithanhthien_3028.services;

import fit.hutech.giuaky_buithanhthien_3028.config.MomoProperties;
import fit.hutech.giuaky_buithanhthien_3028.controllers.MomoApiClient;
import fit.hutech.giuaky_buithanhthien_3028.daos.Item;
import fit.hutech.giuaky_buithanhthien_3028.entities.Invoice;
import fit.hutech.giuaky_buithanhthien_3028.entities.ItemInvoice;
import fit.hutech.giuaky_buithanhthien_3028.entities.User;
import fit.hutech.giuaky_buithanhthien_3028.enums.OrderStatus;
import fit.hutech.giuaky_buithanhthien_3028.model.CreateMomoRequest;
import fit.hutech.giuaky_buithanhthien_3028.model.CreateMomoResponse;
import fit.hutech.giuaky_buithanhthien_3028.repositories.IBookRepository;
import fit.hutech.giuaky_buithanhthien_3028.repositories.IInvoiceRepository;
import fit.hutech.giuaky_buithanhthien_3028.repositories.IItemInvoiceRepository;
import jakarta.servlet.http.HttpSession;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import javax.crypto.Mac;
import javax.crypto.spec.SecretKeySpec;
import java.nio.charset.StandardCharsets;
import java.util.Date;
import java.util.UUID;

@Service
@RequiredArgsConstructor
@Slf4j
public class MomoService {

    private final MomoProperties momoProperties;
    private final MomoApiClient momoApiClient;
    private final CartService cartService;
    private final IInvoiceRepository invoiceRepository;
    private final IItemInvoiceRepository itemInvoiceRepository;
    private final IBookRepository bookRepository;
    private final OrderService orderService;

    @Transactional(rollbackFor = {Exception.class, Throwable.class})
    public CreateMomoResponse createQR(HttpSession session, String paymentMethod) {
        var cart = cartService.getCart(session);
        if (cart.getCartItems().isEmpty()) {
            throw new IllegalArgumentException("Giỏ hàng đang trống.");
        }

        cartService.validateCartStock(cart);

        Authentication authentication = SecurityContextHolder.getContext().getAuthentication();
        User currentUser = (User) authentication.getPrincipal();

        double amountDouble = cartService.getSumPrice(session);
        Invoice invoice = Invoice.builder()
                .invoiceDate(new Date())
                .price(amountDouble)
                .paymentStatus("PENDING")
                .paymentMethod(paymentMethod)
                .orderStatus(OrderStatus.PENDING)
                .user(currentUser)
                .build();
        invoice = invoiceRepository.save(invoice);
        orderService.setInitialStatus(invoice, OrderStatus.PENDING, currentUser.getUsername(), "Đơn hàng MoMo đang chờ thanh toán.");

        for (Item item : cart.getCartItems()) {
            var itemInvoice = new ItemInvoice();
            itemInvoice.setInvoice(invoice);
            itemInvoice.setQuantity(item.getQuantity());
            itemInvoice.setUnitPrice(item.getPrice());
            itemInvoice.setBook(bookRepository.findActiveById(item.getBookId())
                    .orElseThrow(() -> new IllegalArgumentException("Sách không tồn tại hoặc đã ngừng kinh doanh.")));
            itemInvoiceRepository.save(itemInvoice);
        }

        String orderId = invoice.getId();

        String orderInfo = "Thanh toán đơn hàng: " + orderId;
        String requestId = UUID.randomUUID().toString();
        String extraData = "Không có khuyến mãi";
        long amount = (long) amountDouble;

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
        cartService.removeCart(session);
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
            orderService.transitionStatus(invoice.getId(), OrderStatus.CANCELED, "SYSTEM", "Thanh toán MoMo thất bại: " + message);
            log.error("Payment failed for invoice: {}, reason: {}", orderId, message);
        }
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
