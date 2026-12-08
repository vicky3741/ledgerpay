package com.ledgerpay.repository;

import com.ledgerpay.entity.Refund;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface RefundRepository extends JpaRepository<Refund, Long> {

    @Query(value = "select r from Refund r join fetch r.payment p join fetch r.transaction " +
            "where p.order.merchant.id = :merchantId",
            countQuery = "select count(r) from Refund r where r.payment.order.merchant.id = :merchantId")
    Page<Refund> findByMerchantId(@Param("merchantId") Long merchantId, Pageable pageable);
}