package com.fashionapp.order.service;

import org.junit.jupiter.api.Test;
import org.springframework.test.util.ReflectionTestUtils;
import org.springframework.web.client.RestClient;

import javax.crypto.Mac;
import javax.crypto.spec.SecretKeySpec;
import java.nio.charset.StandardCharsets;
import java.util.HexFormat;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class RazorpayGatewayTest {

    @Test
    void acceptsOnlyTestKeyIdsAndRequiresBothCredentials() {
        RazorpayGateway gateway = new RazorpayGateway(RestClient.builder());
        ReflectionTestUtils.setField(gateway, "keyId", "rzp_test_example");
        ReflectionTestUtils.setField(gateway, "keySecret", "secret");
        assertTrue(gateway.isTestModeConfigured());

        ReflectionTestUtils.setField(gateway, "keyId", "rzp_live_example");
        assertFalse(gateway.isTestModeConfigured());

        ReflectionTestUtils.setField(gateway, "keyId", "rzp_test_example");
        ReflectionTestUtils.setField(gateway, "keySecret", "");
        assertFalse(gateway.isTestModeConfigured());
    }

    @Test
    void verifiesTheServerSideRazorpayOrderPaymentSignature() throws Exception {
        String secret = "test_secret";
        String orderId = "order_test_123";
        String paymentId = "pay_test_456";
        Mac mac = Mac.getInstance("HmacSHA256");
        mac.init(new SecretKeySpec(secret.getBytes(StandardCharsets.UTF_8), "HmacSHA256"));
        String signature = HexFormat.of().formatHex(
                mac.doFinal((orderId + "|" + paymentId).getBytes(StandardCharsets.UTF_8))
        );

        RazorpayGateway gateway = new RazorpayGateway(RestClient.builder());
        ReflectionTestUtils.setField(gateway, "keyId", "rzp_test_example");
        ReflectionTestUtils.setField(gateway, "keySecret", secret);

        assertTrue(gateway.isValidPaymentSignature(orderId, paymentId, signature));
        assertFalse(gateway.isValidPaymentSignature(orderId, paymentId, signature + "00"));
        assertFalse(gateway.isValidPaymentSignature(orderId, paymentId, "not-a-signature"));
    }
}
