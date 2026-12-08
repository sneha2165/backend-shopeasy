package com.fashionapp.order.service;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fashionapp.common.AppException;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.stereotype.Component;
import org.springframework.util.LinkedMultiValueMap;
import org.springframework.util.MultiValueMap;
import org.springframework.util.StringUtils;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientException;

import java.math.BigDecimal;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.HexFormat;

@Slf4j
@Component
public class PayUGateway {

    private static final String TEST_PAYMENT_URL = "https://test.payu.in/_payment";
    private static final String TEST_VERIFY_URL = "https://test.payu.in/merchant/postservice.php?form=2";
    private static final String LIVE_PAYMENT_URL = "https://secure.payu.in/_payment";
    private static final String LIVE_VERIFY_URL = "https://info.payu.in/merchant/postservice.php?form=2";

    private final RestClient restClient;
    private final ObjectMapper objectMapper;

    @Value("${payu.merchant-key:}")
    private String merchantKey;

    @Value("${payu.merchant-salt:}")
    private String merchantSalt;

    @Value("${payu.mode:TEST}")
    private String mode;

    public PayUGateway(RestClient.Builder restClientBuilder, ObjectMapper objectMapper) {
        this.restClient = restClientBuilder.build();
        this.objectMapper = objectMapper;
    }

    public boolean isConfigured() {
        return StringUtils.hasText(merchantKey) && StringUtils.hasText(merchantSalt);
    }

    public String getMerchantKey() {
        return isConfigured() ? merchantKey.trim() : null;
    }

    public String getMode() {
        return "LIVE".equalsIgnoreCase(mode) ? "LIVE" : "TEST";
    }

    public String getPaymentActionUrl() {
        return "LIVE".equals(getMode()) ? LIVE_PAYMENT_URL : TEST_PAYMENT_URL;
    }

    /**
     * PayU SHA-512 Request Hash:
     * sha512(key|txnid|amount|productinfo|firstname|email|udf1|udf2|udf3|udf4|udf5||||||SALT)
     */
    public String computeRequestHash(
            String txnid,
            String amount,
            String productinfo,
            String firstname,
            String email) {
        requireConfigured();
        String hashSequence = String.join("|",
                merchantKey.trim(),
                safe(txnid),
                safe(amount),
                safe(productinfo),
                safe(firstname),
                safe(email),
                "", "", "", "", "", // udf1..udf5
                "", "", "", "", "", // 5 reserved empty fields
                merchantSalt.trim()
        );
        return sha512Hex(hashSequence);
    }

    /**
     * PayU SHA-512 Reverse Hash Verification:
     * sha512([additionalCharges|]SALT|status||||||udf5|udf4|udf3|udf2|udf1|email|firstname|productinfo|amount|txnid|key)
     */
    public boolean isValidResponseHash(
            String status,
            String txnid,
            String amount,
            String productinfo,
            String firstname,
            String email,
            String additionalCharges,
            String suppliedHash) {
        if (!isConfigured() || !StringUtils.hasText(suppliedHash) || !StringUtils.hasText(status)) {
            return false;
        }

        String baseSequence = String.join("|",
                merchantSalt.trim(),
                safe(status),
                "", "", "", "", "", // 5 reserved empty fields
                "", "", "", "", "", // udf5..udf1
                safe(email),
                safe(firstname),
                safe(productinfo),
                safe(amount),
                safe(txnid),
                merchantKey.trim()
        );

        String fullSequence = StringUtils.hasText(additionalCharges)
                ? additionalCharges.trim() + "|" + baseSequence
                : baseSequence;

        byte[] expectedBytes = sha512Bytes(fullSequence);
        byte[] suppliedBytes;
        try {
            suppliedBytes = HexFormat.of().parseHex(suppliedHash.trim());
        } catch (IllegalArgumentException ex) {
            return false;
        }
        return MessageDigest.isEqual(expectedBytes, suppliedBytes);
    }

    /**
     * Calls PayU verify_payment API to confirm transaction status and captured amount on the server.
     */
    public boolean verifyTransactionWithPayU(String txnid, BigDecimal expectedAmount) {
        requireConfigured();
        String command = "verify_payment";
        String verifyHash = sha512Hex(merchantKey.trim() + "|" + command + "|" + txnid + "|" + merchantSalt.trim());
        String verifyUrl = "LIVE".equals(getMode()) ? LIVE_VERIFY_URL : TEST_VERIFY_URL;

        MultiValueMap<String, String> formData = new LinkedMultiValueMap<>();
        formData.add("key", merchantKey.trim());
        formData.add("command", command);
        formData.add("var1", txnid);
        formData.add("hash", verifyHash);

        try {
            String rawResponse = restClient.post()
                    .uri(verifyUrl)
                    .contentType(MediaType.APPLICATION_FORM_URLENCODED)
                    .body(formData)
                    .retrieve()
                    .body(String.class);

            if (!StringUtils.hasText(rawResponse)) {
                return false;
            }
            JsonNode root = objectMapper.readTree(rawResponse);
            if (root.path("status").asInt(0) != 1) {
                return false;
            }
            JsonNode txnNode = root.path("transaction_details").path(txnid);
            String txnStatus = txnNode.path("status").asText("");
            String amtText = txnNode.path("amt").asText("");
            if (!"success".equalsIgnoreCase(txnStatus) || !StringUtils.hasText(amtText)) {
                return false;
            }
            BigDecimal capturedAmount = new BigDecimal(amtText);
            return capturedAmount.compareTo(expectedAmount) == 0;
        } catch (RestClientException | IllegalArgumentException | com.fasterxml.jackson.core.JsonProcessingException ex) {
            log.error("PayU verify_payment API call failed for txnid {}: {}", txnid, ex.getMessage());
            return false;
        }
    }

    private void requireConfigured() {
        if (!isConfigured()) {
            throw new AppException(
                    "PayU Test Mode is not configured in .env. Cash on Delivery is still available.",
                    HttpStatus.SERVICE_UNAVAILABLE
            );
        }
    }

    private String safe(String val) {
        return val == null ? "" : val.trim();
    }

    private String sha512Hex(String input) {
        return HexFormat.of().formatHex(sha512Bytes(input));
    }

    private byte[] sha512Bytes(String input) {
        try {
            MessageDigest md = MessageDigest.getInstance("SHA-512");
            return md.digest(input.getBytes(StandardCharsets.UTF_8));
        } catch (NoSuchAlgorithmException ex) {
            throw new IllegalStateException("SHA-512 algorithm unavailable", ex);
        }
    }
}
