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
import jakarta.persistence.OneToOne;
import jakarta.persistence.Table;
import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.type.SqlTypes;

import java.math.BigDecimal;

// Money given back for a payment. One payment can have many partial refunds.
@Entity
@Table(name = "refunds")
public class Refund extends BaseEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "payment_id", nullable = false)
    private Payment payment;

    @OneToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "transaction_id", nullable = false, unique = true)
    private LedgerTransaction transaction;

    @Column(nullable = false, precision = 19, scale = 2)
    private BigDecimal amount;                               // what the customer gets back

    @Column(name = "fee_returned", nullable = false, precision = 19, scale = 2)
    private BigDecimal feeReturned;                          // the part LedgerPay pays; the merchant pays the rest

    @Column(length = 255)
    private String reason;

    @Enumerated(EnumType.STRING)
    @JdbcTypeCode(SqlTypes.VARCHAR)
    @Column(nullable = false, length = 20)
    private RefundStatus status = RefundStatus.SUCCESS;

    protected Refund() {
        // JPA needs an empty constructor
    }

    public Refund(Payment payment, LedgerTransaction transaction, BigDecimal amount,
                  BigDecimal feeReturned, String reason) {
        this.payment = payment;
        this.transaction = transaction;
        this.amount = amount;
        this.feeReturned = feeReturned;
        this.reason = reason;
    }

    public Long getId() { return id; }
    public Payment getPayment() { return payment; }
    public LedgerTransaction getTransaction() { return transaction; }
    public BigDecimal getAmount() { return amount; }
    public BigDecimal getFeeReturned() { return feeReturned; }
    public String getReason() { return reason; }
    public RefundStatus getStatus() { return status; }
}