package fit.hutech.giuaky_buithanhthien_3028.controllers;

import fit.hutech.giuaky_buithanhthien_3028.constants.MomoParameter;
import fit.hutech.giuaky_buithanhthien_3028.model.CreateMomoResponse;
import fit.hutech.giuaky_buithanhthien_3028.services.MomoService;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.servlet.http.HttpSession;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.*;

import java.io.IOException;
import java.util.Map;

@RequiredArgsConstructor
@RestController
@RequestMapping("/api/momo")
public class MomoController {

    private final MomoService momoService;

    @PostMapping("create")
    public void createQR(HttpSession session, HttpServletResponse response) throws IOException {
        String paymentMethod = (String) session.getAttribute("paymentMethod");
        if (paymentMethod == null) {
            paymentMethod = "MOMO";
        }
        CreateMomoResponse momoResponse = momoService.createQR(session, paymentMethod);
        // Redirect đến trang thanh toán MoMo
        response.sendRedirect(momoResponse.getPayUrl());
    }
    
    @GetMapping("create")
    public void createQRGet(HttpSession session, HttpServletResponse response) throws IOException {
        String paymentMethod = (String) session.getAttribute("paymentMethod");
        if (paymentMethod == null) {
            paymentMethod = "MOMO";
        }
        CreateMomoResponse momoResponse = momoService.createQR(session, paymentMethod);
        // Redirect đến trang thanh toán MoMo
        response.sendRedirect(momoResponse.getPayUrl());
    }
    
    @PostMapping("ipn-handler")
    public void handleMomoCallback(@RequestBody Map<String, Object> payload) {
        String orderId = (String) payload.get("orderId");
        Integer resultCode = (Integer) payload.get("resultCode");
        String message = (String) payload.get("message");
        
        momoService.processPaymentCallback(orderId, resultCode, message);
    }
    
    @GetMapping("/return")
    public void handleReturn(@RequestParam Map<String, String> request, HttpServletResponse response) throws IOException {
        String orderId = request.get(MomoParameter.ORDER_ID);
        Integer resultCode = Integer.valueOf(request.get(MomoParameter.RESULT_CODE));
        String message = request.get(MomoParameter.MESSAGE);
        
        // Xử lý kết quả thanh toán
        momoService.processPaymentCallback(orderId, resultCode, message);
        
        // Redirect về trang chi tiết đơn hàng
        response.sendRedirect("/orders/" + orderId);
    }
    
    @ExceptionHandler(Exception.class)
    public String handleException(Exception e) {
        e.printStackTrace();
        return "Error: " + e.getMessage();
    }
}
