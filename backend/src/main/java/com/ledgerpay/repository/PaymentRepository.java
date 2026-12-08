package com.ledgerpay.repository;

import com.ledgerpay.entity.Payment;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.Optional;

public interface PaymentRepository extends JpaRepository<Payment, Long> {

    // payment + order + merchant + transaction in ONE query (left join: a failed payment has no transaction)
    @Query("select p from Payment p join fetch p.order o join fetch o.merchant left join fetch p.transaction " +
            "where p.id = :id")
    Optional<Payment> findByIdWithDetails(@Param("id") Long id);

    // "Add this refund, but only if the total stays <= what was paid". Returns 1 = done, 0 = not allowed.
    // status must be set BEFORE refundedAmount: MySQL runs SET from left to right and would use the NEW value.
    @Modifying
    @Query("update Payment p set " +
            "p.status = case when p.refundedAmount + :amount = p.amount " +
            "  then com.ledgerpay.entity.PaymentStatus.REFUNDED " +
            "  else com.ledgerpay.entity.PaymentStatus.PARTIALLY_REFUNDED end, " +
            "p.refundedAmount = p.refundedAmount + :amount, p.updatedAt = :now " +
            "where p.id = :id and p.refundedAmount + :amount <= p.amount " +
            "and p.status in (com.ledgerpay.entity.PaymentStatus.SUCCESS, " +
            "  com.ledgerpay.entity.PaymentStatus.PARTIALLY_REFUNDED)")
    int addRefund(@Param("id") Long id, @Param("amount") BigDecimal amount, @Param("now") Instant now);

    @Query(value = "select p from Payment p join fetch p.order o join fetch p.customer where o.merchant.id = :merchantId",
            countQuery = "select count(p) from Payment p where p.order.merchant.id = :merchantId")
    Page<Payment> findByMerchantId(@Param("merchantId") Long merchantId, Pageable pageable);
}