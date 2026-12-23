package in.yashNayan.Bilingsoftware;

import com.razorpay.Utils;
import in.yashNayan.Bilingsoftware.dto.PaymentDetails;
import in.yashNayan.Bilingsoftware.dto.PaymentVerificationRequest;
import in.yashNayan.Bilingsoftware.entity.OrderEntity;
import in.yashNayan.Bilingsoftware.repository.OrderEntityRepository;
import in.yashNayan.Bilingsoftware.service.impl.OrderServiceImpl;
import java.util.Optional;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.springframework.test.util.ReflectionTestUtils;
import org.springframework.web.server.ResponseStatusException;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

class PaymentTest {
    @Test void verificationRequiresMatchingOrderAndProviderApproval() throws Exception {
        var repo = mock(OrderEntityRepository.class);
        var service = new OrderServiceImpl(repo);
        String secret = UUID.randomUUID().toString();
        ReflectionTestUtils.setField(service, "paymentKey", "fixture");
        ReflectionTestUtils.setField(service, "paymentSecret", secret);
        var details = PaymentDetails.builder().status(PaymentDetails.PaymentStatus.PENDING)
                .razorpayOrderId("provider-order").build();
        var order = OrderEntity.builder().paymentDetails(details).items(java.util.List.of()).build();
        when(repo.findByOrderId("erp-order")).thenReturn(Optional.of(order));
        when(repo.save(order)).thenReturn(order);
        var request = new PaymentVerificationRequest("other", "payment", "fixture", "erp-order");
        try (var provider = mockStatic(Utils.class)) {
            assertThrows(ResponseStatusException.class, () -> service.verifyPayment(request));
            provider.verifyNoInteractions();
            request.setRazorpayOrderId("provider-order");
            assertThrows(ResponseStatusException.class, () -> service.verifyPayment(request));
            verify(repo, never()).save(any());
            provider.when(() -> Utils.verifyPaymentSignature(any(), eq(secret))).thenReturn(true);
            service.verifyPayment(request);
            assertEquals(PaymentDetails.PaymentStatus.COMPLETED, details.getStatus());
            verify(repo).save(order);
        }
    }
}
