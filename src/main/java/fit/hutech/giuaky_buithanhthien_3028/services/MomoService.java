package fit.hutech.giuaky_buithanhthien_3028.services;

import java.nio.charset.StandardCharsets;
import java.util.Date;
import java.util.UUID;

import javax.crypto.Mac;
import javax.crypto.spec.SecretKeySpec;

import org.springframework.stereotype.Service;

import fit.hutech.giuaky_buithanhthien_3028.config.MomoProperties;
import fit.hutech.giuaky_buithanhthien_3028.controllers.MomoApiClient;
import fit.hutech.giuaky_buithanhthien_3028.daos.Item;
import fit.hutech.giuaky_buithanhthien_3028.entities.Invoice;
import fit.hutech.giuaky_buithanhthien_3028.entities.ItemInvoice;
import fit.hutech.giuaky_buithanhthien_3028.entities.User;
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

    public CreateMomoResponse createQR(HttpSession session, String paymentMethod) {
        var cart = cartService.getCart(session);
        if (cart.getCartItems().isEmpty()) {
            throw new RuntimeException("Cart is empty");
        }
        
        // Lấy user hiện tại
        Authentication authentication = SecurityContextHolder.getContext().getAuthentication();
        User currentUser = (User) authentication.getPrincipal();
        
        // Tạo invoice với UUID tự động
        double amountDouble = cartService.getSumPrice(session);
        Invoice invoice = Invoice.builder()
                .invoiceDate(new Date())
                .price(amountDouble)
                .paymentStatus("PENDING")
                .paymentMethod(paymentMethod)
                .user(currentUser)
                .build();
        invoice = invoiceRepository.save(invoice);
        
        // Lưu chi tiết đơn hàng
        for (Item item : cart.getCartItems()) {
            var itemInvoice = new ItemInvoice();
            itemInvoice.setInvoice(invoice);
            itemInvoice.setQuantity(item.getQuantity());
            itemInvoice.setUnitPrice(item.getPrice());
            itemInvoice.setBook(bookRepository.findById(item.getBookId()).orElse(null));
            itemInvoiceRepository.save(itemInvoice);
        }
        
        // Dùng invoice.id (UUID) làm orderId
        String orderId = invoice.getId();
        
        String orderInfo = "Thanh toan don hang: " + orderId;
        String requestId = UUID.randomUUID().toString();
        String extraData = "Khong co khuyen mai gi het";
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
        
        // Xóa giỏ hàng sau khi tạo đơn hàng
        cartService.removeCart(session);
        
        return response;
    }
    
    public void processPaymentCallback(String orderId, int resultCode, String message) {
        log.info("Processing MoMo callback - orderId: {}, resultCode: {}, message: {}", orderId, resultCode, message);
        
        Invoice invoice = invoiceRepository.findById(orderId)
                .orElseThrow(() -> new RuntimeException("Invoice not found: " + orderId));
        
        if (resultCode == 0) {
            invoice.setPaymentStatus("PAID");
            log.info("Payment successful for invoice: {}", orderId);
        } else {
            invoice.setPaymentStatus("FAILED");
            log.error("Payment failed for invoice: {}, reason: {}", orderId, message);
        }
        
        invoiceRepository.save(invoice);
    }

    // ===== HMAC SHA256 =====
    private String signHmacSHA256(String data, String key) throws Exception {
        Mac hmacSHA256 = Mac.getInstance("HmacSHA256");
        SecretKeySpec secretKey =
                new SecretKeySpec(key.getBytes(StandardCharsets.UTF_8), "HmacSHA256");
        hmacSHA256.init(secretKey);

        byte[] hash = hmacSHA256.doFinal(data.getBytes(StandardCharsets.UTF_8));
        StringBuilder hexString = new StringBuilder();
        for (byte b : hash) {
            String hex = Integer.toHexString(0xff & b);
            if (hex.length() == 1) hexString.append('0');
            hexString.append(hex);
        }
        return hexString.toString();
    }
}
