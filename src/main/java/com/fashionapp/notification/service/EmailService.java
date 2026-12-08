package com.fashionapp.notification.service;

import com.fashionapp.common.AppException;
import com.fashionapp.notification.entity.OtpPurpose;
import com.fashionapp.order.dto.OrderItemResponse;
import com.fashionapp.order.entity.CustomerOrder;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpStatus;
import org.springframework.mail.MailException;
import org.springframework.mail.SimpleMailMessage;
import org.springframework.mail.javamail.JavaMailSender;
import org.springframework.stereotype.Service;
import org.springframework.util.StringUtils;

import java.util.List;
import java.util.Locale;
import java.util.stream.Collectors;

@Slf4j
@Service
@RequiredArgsConstructor
public class EmailService {

    private final ObjectProvider<JavaMailSender> mailSenderProvider;

    @Value("${spring.mail.username:}")
    private String mailUsername;

    @Value("${spring.mail.password:}")
    private String mailPassword;

    @Value("${app.mail.from:no-reply@shopeasy.local}")
    private String fromAddress;

    @Value("${app.otp.expiration-minutes:10}")
    private long otpExpirationMinutes;

    public boolean isMailConfigured() {
        return StringUtils.hasText(mailUsername)
                && StringUtils.hasText(mailPassword)
                && mailSenderProvider.getIfAvailable() != null;
    }

    public void sendOtpEmail(String toEmail, String fullName, String otp, OtpPurpose purpose) {
        String recipientName = StringUtils.hasText(fullName) ? fullName : "Customer";
        String actionLabel = purpose == OtpPurpose.LOGIN_OTP ? "Sign In" : "Password Reset";
        String subject = "ShopEasy " + actionLabel + " OTP Code";
        String body = String.format(
                "Hello %s,%n%n"
                        + "Your one-time verification code (OTP) for ShopEasy %s is: %s%n%n"
                        + "This code is valid for %d minutes. Do not share this code with anyone.%n%n"
                        + "Regards,%nShopEasy Team",
                recipientName,
                actionLabel.toLowerCase(Locale.ROOT),
                otp,
                otpExpirationMinutes
        );

        if (!isMailConfigured()) {
            log.warn("[DEV MAIL FALLBACK] SMTP credentials not configured in .env. {} OTP for {} is: {}",
                    purpose, toEmail, otp);
            return;
        }

        try {
            sendSimpleEmail(toEmail, subject, body);
            log.info("Sent {} OTP email to {}", purpose, toEmail);
        } catch (MailException ex) {
            log.error("Failed to send {} OTP email to {}: {}", purpose, toEmail, ex.getMessage());
            throw new AppException(
                    "Unable to send OTP email right now. Please verify your SMTP settings in .env.",
                    HttpStatus.BAD_GATEWAY
            );
        }
    }

    public void sendOrderStatusEmail(
            String toEmail,
            String customerName,
            CustomerOrder order,
            List<OrderItemResponse> items) {
        if (!StringUtils.hasText(toEmail)) {
            return;
        }

        String orderNumber = String.format(Locale.ROOT, "SE-%08d", order.getId());
        String status = order.getOrderStatus();
        String subject;
        String headline;

        switch (status) {
            case "PLACED" -> {
                subject = "Order Confirmed: " + orderNumber + " — ShopEasy";
                headline = "Your order has been confirmed and is being prepared!";
            }
            case "SHIPPED" -> {
                subject = "Order Shipped: " + orderNumber + " — ShopEasy";
                headline = "Good news! Your order has been shipped and is on its way.";
            }
            case "DELIVERED" -> {
                subject = "Order Delivered: " + orderNumber + " — ShopEasy";
                headline = "Your order has been delivered. Thank you for shopping with ShopEasy!";
            }
            default -> {
                subject = "Order Update (" + status + "): " + orderNumber + " — ShopEasy";
                headline = "Your order status has been updated to: " + status;
            }
        }

        String itemLines = items == null || items.isEmpty()
                ? "- Order items recorded"
                : items.stream()
                .map(item -> String.format("- %s x %d (₹%s)", item.getTitle(), item.getQuantity(), item.getLineTotal()))
                .collect(Collectors.joining("\n"));

        String otpSection = StringUtils.hasText(order.getDeliveryOtp()) && !"DELIVERED".equals(status)
                ? String.format("%nDelivery Verification OTP: %s%n(Share this OTP with the delivery partner when receiving your package.)%n", order.getDeliveryOtp())
                : "";

        String body = String.format(
                "Hello %s,%n%n"
                        + "%s%n%n"
                        + "Order Number: %s%n"
                        + "Order Status: %s%n"
                        + "Payment: %s (%s)%n"
                        + "Total Amount: ₹%s%n"
                        + "%s%n"
                        + "Items:%n%s%n%n"
                        + "Regards,%nShopEasy Team",
                StringUtils.hasText(customerName) ? customerName : "Customer",
                headline,
                orderNumber,
                status,
                order.getPaymentMethod(),
                order.getPaymentStatus(),
                order.getTotalAmount(),
                otpSection,
                itemLines
        );

        if (!isMailConfigured()) {
            log.info("[DEV MAIL FALLBACK] Order {} email ({}) for {} | Delivery OTP: {}",
                    orderNumber, status, toEmail, order.getDeliveryOtp());
            return;
        }

        try {
            sendSimpleEmail(toEmail, subject, body);
            log.info("Sent order {} ({}) notification email to {}", orderNumber, status, toEmail);
        } catch (MailException ex) {
            // Do not fail the order placement or status transition if SMTP is temporarily unreachable
            log.error("Failed to send order {} ({}) email to {}: {}", orderNumber, status, toEmail, ex.getMessage());
        }
    }

    private void sendSimpleEmail(String to, String subject, String body) {
        JavaMailSender sender = mailSenderProvider.getIfAvailable();
        if (sender == null) {
            throw new IllegalStateException("JavaMailSender is not available");
        }
        SimpleMailMessage message = new SimpleMailMessage();
        message.setFrom(fromAddress);
        message.setTo(to);
        message.setSubject(subject);
        message.setText(body);
        sender.send(message);
    }
}
