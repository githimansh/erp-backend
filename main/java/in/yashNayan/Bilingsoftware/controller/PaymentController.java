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
    private final in.yashNayan.Bilingsoftware.repository.OrderEntityRepository orders;

    @PostMapping("/create-order")
    @ResponseStatus(HttpStatus.CREATED)
    public RazorpayOrderResponse createRazorpayOrder(@RequestBody PaymentRequest request) throws RazorpayException {
        if (request.getOrderId() == null) {
            throw new org.springframework.web.server.ResponseStatusException(HttpStatus.BAD_REQUEST, "Order ID required");
        }
        var order = orders.findByOrderId(request.getOrderId()).orElseThrow(() ->
                new org.springframework.web.server.ResponseStatusException(HttpStatus.NOT_FOUND));
        var details = order.getPaymentDetails();
        if (details == null || details.getStatus() != in.yashNayan.Bilingsoftware.dto.PaymentDetails.PaymentStatus.PENDING
                || !"INR".equals(request.getCurrency()) || !order.getGrandTotal().equals(request.getAmount())) {
            throw new org.springframework.web.server.ResponseStatusException(HttpStatus.BAD_REQUEST);
        }
        var result = razorpayService.createOrder(order.getGrandTotal(), request.getCurrency());
        details.setRazorpayOrderId(result.getId());
        orders.save(order);
        return result;
    }

    @PostMapping("/verify")
    public OrderResponse verifyPayment(@RequestBody PaymentVerificationRequest request) {
        return orderService.verifyPayment(request);
    }
}
