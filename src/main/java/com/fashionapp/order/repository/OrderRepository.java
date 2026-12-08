package com.fashionapp.order.repository;

import com.fashionapp.order.entity.CustomerOrder;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.stereotype.Repository;

import java.math.BigDecimal;
import java.util.List;
import java.util.Optional;

@Repository
public interface OrderRepository extends JpaRepository<CustomerOrder, Long> {

    Optional<CustomerOrder> findByIdAndUserId(Long id, Long userId);

    List<CustomerOrder> findAllByUserIdOrderByOrderDateDesc(Long userId);

    Optional<CustomerOrder> findByPayuTxnId(String payuTxnId);

    List<CustomerOrder> findAllByOrderByOrderDateDesc();

    long countByOrderStatusIn(List<String> orderStatuses);

    long countByOrderStatus(String orderStatus);

    @Query("SELECT COALESCE(SUM(o.totalAmount), 0) FROM CustomerOrder o WHERE o.orderStatus IN ('PLACED', 'SHIPPED', 'DELIVERED')")
    BigDecimal sumConfirmedSalesAmount();

    @Query("SELECT COALESCE(SUM(o.totalAmount), 0) FROM CustomerOrder o WHERE o.paymentStatus = 'PAID'")
    BigDecimal sumPaidSalesAmount();
}
