package com.ledgerpay.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;
import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.type.SqlTypes;

import java.math.BigDecimal;
import java.time.Instant;

// "Please pay this merchant this amount before this time"
@Entity
@Table(name = "payment_orders")
public class PaymentOrder extends BaseEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)     // many orders -> one merchant
    @JoinColumn(name = "merchant_id", nullable = false)
    private Merchant merchant;

    @Column(nullable = false, precision = 19, scale = 2)
    private BigDecimal amount;

    @Column(length = 100)
    private String receipt;                                  // the shop's own order number (optional)

    @Enumerated(EnumType.STRING)
    @JdbcTypeCode(SqlTypes.VARCHAR)
    @Column(nullable = false, length = 20)
    private OrderStatus status = OrderStatus.CREATED;

    @Column(name = "expires_at", nullable = false)
    private Instant expiresAt;

    protected PaymentOrder() {
        // JPA needs an empty constructor
    }

    public PaymentOrder(Merchant merchant, BigDecimal amount, String receipt, Instant expiresAt) {
        this.merchant = merchant;
        this.amount = amount;
        this.receipt = receipt;
        this.expiresAt = expiresAt;
    }

    public Long getId() { return id; }
    public Merchant getMerchant() { return merchant; }
    public BigDecimal getAmount() { return amount; }
    public String getReceipt() { return receipt; }
    public Instant getExpiresAt() { return expiresAt; }

    // An unpaid order counts as EXPIRED the moment its time is over, even if the row still says CREATED
    public OrderStatus getStatus() {
        boolean timeIsOver = !Instant.now().isBefore(expiresAt);
        return status == OrderStatus.CREATED && timeIsOver ? OrderStatus.EXPIRED : status;
    }
}
