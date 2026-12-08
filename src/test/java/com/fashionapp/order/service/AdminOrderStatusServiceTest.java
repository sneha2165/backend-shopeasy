package com.fashionapp.order.service;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.fashionapp.auth.entity.User;
import com.fashionapp.auth.repository.UserRepository;
import com.fashionapp.common.BadRequestException;
import com.fashionapp.notification.service.EmailService;
import com.fashionapp.order.entity.CustomerOrder;
import com.fashionapp.order.repository.OrderRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.math.BigDecimal;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class AdminOrderStatusServiceTest {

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

    private OrderService orderService;

    @BeforeEach
    void setUp() {
        orderService = new OrderService(orderRepository, new ObjectMapper(), razorpayGateway, payUGateway, userRepository, emailService);
    }

    @Test
    void advancesPlacedCashOnDeliveryOrderToShippedAndEmailsCustomer() {
        CustomerOrder order = order("PLACED", "COD", "PENDING");
        when(orderRepository.findById(1L)).thenReturn(Optional.of(order));
        when(orderRepository.save(order)).thenReturn(order);
        when(userRepository.findById(2L)).thenReturn(Optional.of(User.builder().id(2L).email("cust@example.com").fullName("Test Customer").build()));

        var response = orderService.updateOrderStatusForAdmin(1L, "SHIPPED");

        assertEquals("SHIPPED", response.getOrderStatus());
        verify(orderRepository).save(order);
        verify(emailService).sendOrderStatusEmail(eq("cust@example.com"), eq("Test Customer"), eq(order), any());
    }

    @Test
    void rejectsSkippingOrderStatuses() {
        CustomerOrder order = order("PLACED", "COD", "PENDING");
        when(orderRepository.findById(1L)).thenReturn(Optional.of(order));

        assertThrows(BadRequestException.class, () -> orderService.updateOrderStatusForAdmin(1L, "DELIVERED"));

        verify(orderRepository, never()).save(any());
    }

    @Test
    void doesNotShipAnUnpaidRazorpayOrder() {
        CustomerOrder order = order("PLACED", "RAZORPAY_TEST", "PENDING");
        when(orderRepository.findById(1L)).thenReturn(Optional.of(order));

        assertThrows(BadRequestException.class, () -> orderService.updateOrderStatusForAdmin(1L, "SHIPPED"));

        verify(orderRepository, never()).save(any());
    }

    @Test
    void doesNotCancelAnUnconfirmedPaymentOrder() {
        CustomerOrder order = order("PAYMENT_PENDING", "RAZORPAY_TEST", "PENDING");
        when(orderRepository.findById(1L)).thenReturn(Optional.of(order));

        assertThrows(BadRequestException.class, () -> orderService.updateOrderStatusForAdmin(1L, "CANCELLED"));

        verify(orderRepository, never()).save(any());
    }

    @Test
    void doesNotCancelAPaidRazorpayOrderWithoutRefundSupport() {
        CustomerOrder order = order("PLACED", "RAZORPAY_TEST", "PAID");
        when(orderRepository.findById(1L)).thenReturn(Optional.of(order));

        assertThrows(BadRequestException.class, () -> orderService.updateOrderStatusForAdmin(1L, "CANCELLED"));

        verify(orderRepository, never()).save(any());
    }

    private CustomerOrder order(String status, String paymentMethod, String paymentStatus) {
        return CustomerOrder.builder()
                .id(1L)
                .userId(2L)
                .totalAmount(new BigDecimal("125.00"))
                .orderStatus(status)
                .shippingAddress("""
                        {
                          "fullName": "Test Customer",
                          "phoneNumber": "9876543210",
                          "houseAddress": "1 Main Street",
                          "area": "Central",
                          "city": "Pune",
                          "state": "Maharashtra",
                          "pinCode": "411001",
                          "deliveryInstructions": ""
                        }
                        """)
                .itemsJson("[]")
                .paymentMethod(paymentMethod)
                .paymentStatus(paymentStatus)
                .build();
    }
}
