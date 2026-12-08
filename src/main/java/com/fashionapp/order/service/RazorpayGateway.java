package com.fashionapp.order.service;

import com.fasterxml.jackson.databind.JsonNode;
import com.fashionapp.common.AppException;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientException;

import javax.crypto.Mac;
import javax.crypto.spec.SecretKeySpec;
import java.nio.charset.StandardCharsets;
import java.security.GeneralSecurityException;
import java.security.MessageDigest;
import java.util.HexFormat;
import java.util.Map;

@Slf4j
@Component
public class RazorpayGateway {

    private static final String API_BASE_URL = "https://api.razorpay.com/v1";
    private final RestClient restClient;

    @Value("${razorpay.key-id:}")
    private String keyId;

    @Value("${razorpay.key-secret:}")
    private String keySecret;

    public RazorpayGateway(RestClient.Builder restClientBuilder) {
        this.restClient = restClientBuilder.build();
    }

    public boolean isTestModeConfigured() {
        return keyId != null
                && keyId.startsWith("rzp_test_")
                && keySecret != null
                && !keySecret.isBlank();
    }

    public String getTestKeyId() {
        return isTestModeConfigured() ? keyId : null;
    }

    public JsonNode createOrder(long amountPaise, String receipt) {
        requireTestMode();
        try {
            JsonNode response = restClient.post()
                    .uri(API_BASE_URL + "/orders")
                    .headers(headers -> headers.setBasicAuth(keyId, keySecret))
                    .contentType(MediaType.APPLICATION_JSON)
                    .body(Map.of(
                            "amount", amountPaise,
                            "currency", "INR",
                            "receipt", receipt,
                            "partial_payment", false
                    ))
                    .retrieve()
                    .body(JsonNode.class);
            if (response == null || !response.path("id").isTextual()) {
                throw new AppException("Razorpay did not return an order ID. Please try again.", HttpStatus.BAD_GATEWAY);
            }
            return response;
        } catch (RestClientException exception) {
            log.error("Razorpay Test Mode order creation failed: {}", exception.getMessage());
            throw new AppException("Razorpay Test Mode is unavailable. Cash on Delivery is still available.", HttpStatus.BAD_GATEWAY);
        }
    }

    public boolean isValidPaymentSignature(String razorpayOrderId, String razorpayPaymentId, String signature) {
        if (!isTestModeConfigured() || razorpayOrderId == null || razorpayPaymentId == null || signature == null) {
            return false;
        }
        try {
            Mac mac = Mac.getInstance("HmacSHA256");
            mac.init(new SecretKeySpec(keySecret.getBytes(StandardCharsets.UTF_8), "HmacSHA256"));
            byte[] expected = mac.doFinal(
                    (razorpayOrderId + "|" + razorpayPaymentId).getBytes(StandardCharsets.UTF_8)
            );
            byte[] supplied;
            try {
                supplied = HexFormat.of().parseHex(signature);
            } catch (IllegalArgumentException exception) {
                return false;
            }
            return MessageDigest.isEqual(expected, supplied);
        } catch (GeneralSecurityException exception) {
            log.error("Could not verify Razorpay payment signature.", exception);
            throw new AppException("Payment verification is unavailable. Please contact support.", HttpStatus.INTERNAL_SERVER_ERROR);
        }
    }

    public JsonNode fetchPayment(String paymentId) {
        requireTestMode();
        try {
            JsonNode response = restClient.get()
                    .uri(API_BASE_URL + "/payments/{paymentId}", paymentId)
                    .headers(headers -> headers.setBasicAuth(keyId, keySecret))
                    .retrieve()
                    .body(JsonNode.class);
            if (response == null) {
                throw new AppException("Razorpay did not return payment details.", HttpStatus.BAD_GATEWAY);
            }
            return response;
        } catch (RestClientException exception) {
            log.error("Razorpay Test Mode payment lookup failed: {}", exception.getMessage());
            throw new AppException("Payment status could not be confirmed with Razorpay. Please retry verification.", HttpStatus.BAD_GATEWAY);
        }
    }

    private void requireTestMode() {
        if (!isTestModeConfigured()) {
            throw new AppException(
                    "Razorpay Test Mode is not configured. Cash on Delivery is still available.",
                    HttpStatus.SERVICE_UNAVAILABLE
            );
        }
    }
}
