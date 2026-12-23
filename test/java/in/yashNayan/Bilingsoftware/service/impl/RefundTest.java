package in.yashNayan.Bilingsoftware.service.impl;
import java.math.BigDecimal;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.assertEquals;
class RefundTest {
    @Test void partialRefundsReconcile() {
        BigDecimal sum = BigDecimal.ZERO;
        for(int i=0;i<3;i++)
            sum=sum.add(CustomerSalesServiceImpl.portion(BigDecimal.TEN,BigDecimal.valueOf(i),BigDecimal.ONE,BigDecimal.valueOf(3)));
        assertEquals(new BigDecimal("10.00"),sum);
    }
}
