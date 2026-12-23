package in.yashNayan.Bilingsoftware.service;

import com.razorpay.RazorpayException;
import in.yashNayan.Bilingsoftware.dto.RazorpayOrderResponse;

public interface RazorpayService {

    RazorpayOrderResponse createOrder(Double amount, String currency) throws RazorpayException;
}
