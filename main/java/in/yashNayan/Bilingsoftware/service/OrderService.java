package in.yashNayan.Bilingsoftware.service;

import in.yashNayan.Bilingsoftware.dto.OrderRequest;
import in.yashNayan.Bilingsoftware.dto.OrderResponse;
import in.yashNayan.Bilingsoftware.dto.PaymentVerificationRequest;
import org.springframework.data.domain.Pageable;

import java.time.LocalDate;
import java.util.List;

public interface OrderService {

    OrderResponse createOrder(OrderRequest request);

    void deleteOrder(String orderId);

    List<OrderResponse> getLatestOrders();

    OrderResponse verifyPayment(PaymentVerificationRequest request);

    Double sumSalesByDate(LocalDate date);

    Long countByOrderDate(LocalDate date);

    List<OrderResponse> findRecentOrders();
}
