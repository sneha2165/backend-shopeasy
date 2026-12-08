package com.fashionapp.order.service;

import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.Test;
import org.springframework.test.util.ReflectionTestUtils;
import org.springframework.web.client.RestClient;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.util.HexFormat;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class PayUGatewayTest {

    @Test
    void computesAndVerifiesPayUSha512Hashes() throws Exception {
        PayUGateway gateway = new PayUGateway(RestClient.builder(), new ObjectMapper());
        ReflectionTestUtils.setField(gateway, "merchantKey", "gtKFFx");
        ReflectionTestUtils.setField(gateway, "merchantSalt", "eCwWELxi");
        ReflectionTestUtils.setField(gateway, "mode", "TEST");

        assertTrue(gateway.isConfigured());
        assertEquals("https://test.payu.in/_payment", gateway.getPaymentActionUrl());

        String reqHash = gateway.computeRequestHash("TXN123", "799.00", "ShopEasy Order SE-00000001", "Asha", "asha@example.com");
        assertEquals(128, reqHash.length());

        String reverseSequence = "eCwWELxi|success|||||||||||asha@example.com|Asha|ShopEasy Order SE-00000001|799.00|TXN123|gtKFFx";
        MessageDigest md = MessageDigest.getInstance("SHA-512");
        String validRespHash = HexFormat.of().formatHex(md.digest(reverseSequence.getBytes(StandardCharsets.UTF_8)));

        assertTrue(gateway.isValidResponseHash(
                "success", "TXN123", "799.00", "ShopEasy Order SE-00000001", "Asha", "asha@example.com", null, validRespHash
        ));
        assertFalse(gateway.isValidResponseHash(
                "success", "TXN123", "799.00", "ShopEasy Order SE-00000001", "Asha", "asha@example.com", null, "tampered"
        ));
    }
}
