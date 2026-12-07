package com.ledgerpay.repository;

import com.ledgerpay.entity.Payment;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.Optional;

public interface PaymentRepository extends JpaRepository<Payment, Long> {

    // payment + order + merchant + transaction in ONE query (left join: a failed payment has no transaction)
    @Query("select p from Payment p join fetch p.order o join fetch o.merchant left join fetch p.transaction " +
            "where p.id = :id")
    Optional<Payment> findByIdWithDetails(@Param("id") Long id);

    @Query(value = "select p from Payment p join fetch p.order o join fetch p.customer where o.merchant.id = :merchantId",
            countQuery = "select count(p) from Payment p where p.order.merchant.id = :merchantId")
    Page<Payment> findByMerchantId(@Param("merchantId") Long merchantId, Pageable pageable);
}
