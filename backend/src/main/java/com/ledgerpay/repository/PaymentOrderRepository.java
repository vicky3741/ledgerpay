package com.ledgerpay.repository;

import com.ledgerpay.entity.PaymentOrder;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.time.Instant;
import java.util.Optional;

public interface PaymentOrderRepository extends JpaRepository<PaymentOrder, Long> {

    // order + its merchant in ONE query
    @Query("select o from PaymentOrder o join fetch o.merchant where o.id = :id")
    Optional<PaymentOrder> findByIdWithMerchant(@Param("id") Long id);

    // "Mark it PAID, but only if it can still be paid". Returns 1 = done, 0 = already paid or expired.
    @Modifying
    @Query("update PaymentOrder o set o.status = com.ledgerpay.entity.OrderStatus.PAID, o.updatedAt = :now " +
            "where o.id = :id and o.status = com.ledgerpay.entity.OrderStatus.CREATED and o.expiresAt > :now")
    int markPaid(@Param("id") Long id, @Param("now") Instant now);
}
