package in.yashNayan.Bilingsoftware.controller;

import com.razorpay.RazorpayException;
import in.yashNayan.Bilingsoftware.dto.OrderResponse;
import in.yashNayan.Bilingsoftware.dto.PaymentRequest;
import in.yashNayan.Bilingsoftware.dto.PaymentVerificationRequest;
import in.yashNayan.Bilingsoftware.dto.RazorpayOrderResponse;
import in.yashNayan.Bilingsoftware.service.OrderService;
import in.yashNayan.Bilingsoftware.service.RazorpayService;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/payments")
@RequiredArgsConstructor
public class PaymentController {

    private final RazorpayService razorpayService;
    private final OrderService orderService;

    @PostMapping("/create-order")
    @ResponseStatus(HttpStatus.CREATED)
    public RazorpayOrderResponse createRazorpayOrder(@RequestBody PaymentRequest request) throws RazorpayException {
        return razorpayService.createOrder(request.getAmount(), request.getCurrency());
    }

    @PostMapping("/verify")
    public OrderResponse verifyPayment(@RequestBody PaymentVerificationRequest request) {
        return orderService.verifyPayment(request);
    }
}
