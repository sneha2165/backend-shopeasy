package com.fashionapp.order.repository;

import com.fashionapp.order.entity.CustomerOrder;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.jdbc.AutoConfigureTestDatabase;
import org.springframework.boot.test.autoconfigure.orm.jpa.DataJpaTest;

import java.math.BigDecimal;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;

@DataJpaTest(properties = "spring.jpa.properties.hibernate.dialect=org.hibernate.dialect.H2Dialect")
@AutoConfigureTestDatabase(replace = AutoConfigureTestDatabase.Replace.ANY)
class OrderRepositoryTest {

    @Autowired
    private OrderRepository orderRepository;

    @Test
    void persistsOrderAddressAndItemSnapshot() {
        CustomerOrder order = orderRepository.saveAndFlush(CustomerOrder.builder()
                .userId(7L)
                .totalAmount(new BigDecimal("24.99"))
                .orderStatus("PLACED")
                .shippingAddress("{\"city\":\"Bengaluru\"}")
                .itemsJson("[{\"title\":\"Cotton T-Shirt\",\"quantity\":1}]")
                .paymentMethod("COD")
                .paymentStatus("PENDING")
                .build());

        CustomerOrder savedOrder = orderRepository.findById(order.getId()).orElseThrow();

        assertNotNull(savedOrder.getOrderDate());
        assertEquals("{\"city\":\"Bengaluru\"}", savedOrder.getShippingAddress());
        assertEquals("[{\"title\":\"Cotton T-Shirt\",\"quantity\":1}]", savedOrder.getItemsJson());
        assertEquals(new BigDecimal("24.99"), savedOrder.getTotalAmount());
    }

    @Test
    void calculatesConfirmedAndPaidSalesExcludingCancelledAndPendingPaymentOrders() {
        orderRepository.saveAndFlush(CustomerOrder.builder()
                .userId(1L).totalAmount(new BigDecimal("500.00")).orderStatus("PLACED")
                .shippingAddress("{}").itemsJson("[]").paymentMethod("COD").paymentStatus("PENDING").build());
        orderRepository.saveAndFlush(CustomerOrder.builder()
                .userId(2L).totalAmount(new BigDecimal("1200.00")).orderStatus("DELIVERED")
                .shippingAddress("{}").itemsJson("[]").paymentMethod("RAZORPAY_TEST").paymentStatus("PAID").build());
        orderRepository.saveAndFlush(CustomerOrder.builder()
                .userId(3L).totalAmount(new BigDecimal("999.00")).orderStatus("CANCELLED")
                .shippingAddress("{}").itemsJson("[]").paymentMethod("COD").paymentStatus("PENDING").build());
        orderRepository.saveAndFlush(CustomerOrder.builder()
                .userId(4L).totalAmount(new BigDecimal("700.00")).orderStatus("PAYMENT_PENDING")
                .shippingAddress("{}").itemsJson("[]").paymentMethod("RAZORPAY_TEST").paymentStatus("PENDING").build());

        assertEquals(new BigDecimal("1700.00"), orderRepository.sumConfirmedSalesAmount());
        assertEquals(new BigDecimal("1200.00"), orderRepository.sumPaidSalesAmount());
        assertEquals(1L, orderRepository.countByOrderStatus("DELIVERED"));
    }
}
