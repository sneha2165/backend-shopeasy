package com.fashionapp.order.service;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.node.ObjectNode;
import com.fashionapp.auth.entity.User;
import com.fashionapp.auth.repository.UserRepository;
import com.fashionapp.common.BadRequestException;
import com.fashionapp.notification.service.EmailService;
import com.fashionapp.order.dto.CreateOrderRequest;
import com.fashionapp.order.dto.DeliveryAddressRequest;
import com.fashionapp.order.dto.OrderItemRequest;
import com.fashionapp.order.dto.RazorpayPaymentVerificationRequest;
import com.fashionapp.order.entity.CustomerOrder;
import com.fashionapp.order.repository.OrderRepository;
import com.fashionapp.security.UserPrincipal;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.math.BigDecimal;
import java.util.List;
import java.util.Map;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class OrderServiceTest {

    @Mock
    private OrderRepository orderRepository;

    @Mock
    private RazorpayGateway razorpayGateway;

    @Mock
    private PayUGateway payUGateway;

    @Mock
    private UserRepository userRepository;

    @Mock
    private EmailService emailService;

    private ObjectMapper objectMapper;
    private OrderService orderService;

    @BeforeEach
    void setUp() {
        objectMapper = new ObjectMapper();
        orderService = new OrderService(orderRepository, objectMapper, razorpayGateway, payUGateway, userRepository, emailService);
    }

    @Test
    void createsOrderPersistsSnapshotGeneratesDeliveryOtpAndSendsConfirmationEmail() throws Exception {
        when(orderRepository.save(any(CustomerOrder.class))).thenAnswer(invocation -> {
            CustomerOrder order = invocation.getArgument(0);
            order.setId(42L);
            return order;
        });

        var response = orderService.createOrder(validRequest(), customer());

        ArgumentCaptor<CustomerOrder> orderCaptor = ArgumentCaptor.forClass(CustomerOrder.class);
        verify(orderRepository).save(orderCaptor.capture());
        CustomerOrder savedOrder = orderCaptor.getValue();
        JsonNode savedAddress = objectMapper.readTree(savedOrder.getShippingAddress());
        JsonNode savedItems = objectMapper.readTree(savedOrder.getItemsJson());

        assertEquals(12L, savedOrder.getUserId());
        assertEquals(new BigDecimal("49.98"), savedOrder.getTotalAmount());
        assertEquals("COD", savedOrder.getPaymentMethod());
        assertEquals("PENDING", savedOrder.getPaymentStatus());
        assertNotNull(savedOrder.getDeliveryOtp());
        assertEquals(6, savedOrder.getDeliveryOtp().length());
        assertEquals("123 Example Street", savedAddress.get("houseAddress").asText());
        assertEquals("Soft Cotton T-Shirt", savedItems.get(0).get("title").asText());
        assertEquals("SE-00000042", response.getOrderNumber());
        assertEquals(new BigDecimal("49.98"), response.getTotal());
        assertEquals("COD", response.getPaymentMethod());
        assertEquals(new BigDecimal("49.98"), response.getItems().get(0).getLineTotal());
        verify(emailService).sendOrderStatusEmail(eq("asha@example.com"), eq("Asha Customer"), eq(savedOrder), any());
    }

    @Test
    void rejectsOrderWhenSubmittedTotalDoesNotMatchItems() {
        CreateOrderRequest request = validRequest();
        request.setTotal(new BigDecimal("50.00"));

        assertThrows(BadRequestException.class, () -> orderService.createOrder(request, customer()));
        verify(orderRepository, never()).save(any(CustomerOrder.class));
    }

    @Test
    void createsGatewayOrderOnlyUsingBackendTestConfiguration() throws Exception {
        when(razorpayGateway.isTestModeConfigured()).thenReturn(true);
        when(razorpayGateway.getTestKeyId()).thenReturn("rzp_test_public");
        when(orderRepository.saveAndFlush(any(CustomerOrder.class))).thenAnswer(invocation -> {
            CustomerOrder order = invocation.getArgument(0);
            order.setId(42L);
            return order;
        });
        ObjectNode gatewayOrder = objectMapper.createObjectNode()
                .put("id", "order_test_123")
                .put("amount", 4998)
                .put("currency", "INR");
        when(razorpayGateway.createOrder(4998L, "SE-00000042")).thenReturn(gatewayOrder);

        CreateOrderRequest request = validRequest();
        request.setPaymentMethod("RAZORPAY_TEST");
        var response = orderService.createRazorpayOrder(request, customer());

        ArgumentCaptor<CustomerOrder> orderCaptor = ArgumentCaptor.forClass(CustomerOrder.class);
        verify(orderRepository).saveAndFlush(orderCaptor.capture());
        assertEquals("RAZORPAY_TEST", orderCaptor.getValue().getPaymentMethod());
        assertEquals("PAYMENT_PENDING", orderCaptor.getValue().getOrderStatus());
        assertEquals("PENDING", orderCaptor.getValue().getPaymentStatus());
        assertEquals("order_test_123", orderCaptor.getValue().getRazorpayOrderId());
        assertEquals("rzp_test_public", response.getKeyId());
        assertEquals(4998L, response.getAmount());
        assertEquals("order_test_123", response.getRazorpayOrderId());
    }

    @Test
    void marksRazorpayOrderPaidOnlyAfterCapturedPaymentIsConfirmed() throws Exception {
        CustomerOrder order = CustomerOrder.builder()
                .id(42L)
                .userId(12L)
                .totalAmount(new BigDecimal("49.98"))
                .orderStatus("PAYMENT_PENDING")
                .paymentMethod("RAZORPAY_TEST")
                .paymentStatus("PENDING")
                .razorpayOrderId("order_test_123")
                .shippingAddress(objectMapper.writeValueAsString(validRequest().getDeliveryAddress()))
                .itemsJson(objectMapper.writeValueAsString(validRequest().getItems()))
                .build();
        when(orderRepository.findByIdAndUserId(42L, 12L)).thenReturn(Optional.of(order));
        when(razorpayGateway.isValidPaymentSignature("order_test_123", "pay_test_123", "valid_signature"))
                .thenReturn(true);
        ObjectNode payment = objectMapper.createObjectNode()
                .put("order_id", "order_test_123")
                .put("amount", 4998)
                .put("currency", "INR")
                .put("status", "captured");
        when(razorpayGateway.fetchPayment("pay_test_123")).thenReturn(payment);
        when(orderRepository.save(any(CustomerOrder.class))).thenAnswer(invocation -> invocation.getArgument(0));
        RazorpayPaymentVerificationRequest request = new RazorpayPaymentVerificationRequest();
        request.setRazorpayOrderId("order_test_123");
        request.setRazorpayPaymentId("pay_test_123");
        request.setRazorpaySignature("valid_signature");

        var response = orderService.verifyRazorpayPayment(42L, request, customer());

        assertEquals("PAID", response.getPaymentStatus());
        assertEquals("PLACED", response.getOrderStatus());
        assertEquals("RAZORPAY_TEST", response.getPaymentMethod());
        verify(orderRepository).save(order);
        verify(emailService).sendOrderStatusEmail(eq("asha@example.com"), eq("Asha Customer"), eq(order), any());
    }

    @Test
    void doesNotMarkRazorpayOrderPaidForUncapturedPayment() throws Exception {
        CustomerOrder order = CustomerOrder.builder()
                .id(42L)
                .userId(12L)
                .totalAmount(new BigDecimal("49.98"))
                .orderStatus("PAYMENT_PENDING")
                .paymentMethod("RAZORPAY_TEST")
                .paymentStatus("PENDING")
                .razorpayOrderId("order_test_123")
                .shippingAddress(objectMapper.writeValueAsString(validRequest().getDeliveryAddress()))
                .itemsJson(objectMapper.writeValueAsString(validRequest().getItems()))
                .build();
        when(orderRepository.findByIdAndUserId(42L, 12L)).thenReturn(Optional.of(order));
        when(razorpayGateway.isValidPaymentSignature("order_test_123", "pay_test_123", "valid_signature"))
                .thenReturn(true);
        ObjectNode payment = objectMapper.createObjectNode()
                .put("order_id", "order_test_123")
                .put("amount", 4998)
                .put("currency", "INR")
                .put("status", "authorized");
        when(razorpayGateway.fetchPayment("pay_test_123")).thenReturn(payment);
        RazorpayPaymentVerificationRequest request = new RazorpayPaymentVerificationRequest();
        request.setRazorpayOrderId("order_test_123");
        request.setRazorpayPaymentId("pay_test_123");
        request.setRazorpaySignature("valid_signature");

        assertThrows(BadRequestException.class, () -> orderService.verifyRazorpayPayment(42L, request, customer()));
        assertEquals("PENDING", order.getPaymentStatus());
        verify(orderRepository, never()).save(any(CustomerOrder.class));
    }

    @Test
    void createsPayUOrderAndVerifiesCallback() throws Exception {
        when(payUGateway.isConfigured()).thenReturn(true);
        when(payUGateway.getMerchantKey()).thenReturn("payu_test_key");
        when(payUGateway.getPaymentActionUrl()).thenReturn("https://test.payu.in/_payment");
        when(payUGateway.computeRequestHash(any(), eq("49.98"), eq("ShopEasy Order SE-00000042"), eq("Asha Customer"), eq("asha@example.com")))
                .thenReturn("signed_hash");
        when(orderRepository.saveAndFlush(any(CustomerOrder.class))).thenAnswer(invocation -> {
            CustomerOrder order = invocation.getArgument(0);
            order.setId(42L);
            return order;
        });

        CreateOrderRequest request = validRequest();
        request.setPaymentMethod("PAYU_TEST");
        var checkout = orderService.createPayUOrder(request, customer(), "http://localhost:8080/api/payments/payu/callback");

        assertEquals(42L, checkout.getShopEasyOrderId());
        assertEquals("signed_hash", checkout.getHash());
        assertEquals("https://test.payu.in/_payment", checkout.getActionUrl());

        CustomerOrder savedOrder = CustomerOrder.builder()
                .id(42L)
                .userId(12L)
                .totalAmount(new BigDecimal("49.98"))
                .orderStatus("PAYMENT_PENDING")
                .paymentMethod("PAYU_TEST")
                .paymentStatus("PENDING")
                .payuTxnId(checkout.getTxnid())
                .shippingAddress(objectMapper.writeValueAsString(validRequest().getDeliveryAddress()))
                .itemsJson(objectMapper.writeValueAsString(validRequest().getItems()))
                .build();

        when(orderRepository.findByPayuTxnId(checkout.getTxnid())).thenReturn(Optional.of(savedOrder));
        when(payUGateway.isValidResponseHash("success", checkout.getTxnid(), "49.98", "ShopEasy Order SE-00000042",
                "Asha Customer", "asha@example.com", null, "resp_hash")).thenReturn(true);
        when(payUGateway.verifyTransactionWithPayU(checkout.getTxnid(), new BigDecimal("49.98"))).thenReturn(true);
        when(orderRepository.save(any(CustomerOrder.class))).thenAnswer(inv -> inv.getArgument(0));
        when(userRepository.findById(12L)).thenReturn(Optional.of(User.builder().id(12L).email("asha@example.com").fullName("Asha Customer").build()));

        var callbackResult = orderService.handlePayUCallback(Map.of(
                "txnid", checkout.getTxnid(),
                "status", "success",
                "amount", "49.98",
                "productinfo", "ShopEasy Order SE-00000042",
                "firstname", "Asha Customer",
                "email", "asha@example.com",
                "mihpayid", "mih_123",
                "hash", "resp_hash"
        ));

        assertTrue(callbackResult.success());
        assertEquals("PAID", savedOrder.getPaymentStatus());
        assertEquals("PLACED", savedOrder.getOrderStatus());
        verify(emailService).sendOrderStatusEmail(eq("asha@example.com"), eq("Asha Customer"), eq(savedOrder), any());
    }

    private CreateOrderRequest validRequest() {
        OrderItemRequest item = new OrderItemRequest();
        item.setProductId(19L);
        item.setTitle(" Soft Cotton T-Shirt ");
        item.setUnitPrice(new BigDecimal("24.99"));
        item.setQuantity(2);

        CreateOrderRequest request = new CreateOrderRequest();
        request.setItems(List.of(item));
        request.setTotal(new BigDecimal("49.98"));
        request.setPaymentMethod("COD");
        request.setDeliveryAddress(new DeliveryAddressRequest(
                "Asha Customer",
                "9876543210",
                " 123 Example Street ",
                "Central Area",
                "Bengaluru",
                "Karnataka",
                "560001",
                ""
        ));
        return request;
    }

    private UserPrincipal customer() {
        return UserPrincipal.builder()
                .id(12L)
                .username("asha")
                .fullName("Asha Customer")
                .email("asha@example.com")
                .build();
    }
}
