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

// One try to pay an order. An order can have many FAILED payments, but only one SUCCESS.
@Entity
@Table(name = "payments")
public class Payment extends BaseEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "order_id", nullable = false)
    private PaymentOrder order;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "customer_id", nullable = false)
    private User customer;

    @OneToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "transaction_id", unique = true)      // NULL if the payment failed
    private LedgerTransaction transaction;

    @Column(nullable = false, precision = 19, scale = 2)
    private BigDecimal amount;

    @Column(nullable = false, precision = 19, scale = 2)
    private BigDecimal fee;                                  // LedgerPay's part of the amount

    @Enumerated(EnumType.STRING)
    @JdbcTypeCode(SqlTypes.VARCHAR)
    @Column(nullable = false, length = 20)
    private PaymentStatus status;

    @Column(name = "refunded_amount", nullable = false, precision = 19, scale = 2)
    private BigDecimal refundedAmount = new BigDecimal("0.00");

    protected Payment() {
        // JPA needs an empty constructor
    }

    private Payment(PaymentOrder order, User customer, LedgerTransaction transaction,
                    BigDecimal fee, PaymentStatus status) {
        this.order = order;
        this.customer = customer;
        this.transaction = transaction;
        this.amount = order.getAmount();                     // always the ORDER's amount, never from the request
        this.fee = fee;
        this.status = status;
    }

    public static Payment success(PaymentOrder order, User customer, LedgerTransaction transaction, BigDecimal fee) {
        return new Payment(order, customer, transaction, fee, PaymentStatus.SUCCESS);
    }

    public static Payment failed(PaymentOrder order, User customer) {
        return new Payment(order, customer, null, new BigDecimal("0.00"), PaymentStatus.FAILED);
    }

    public Long getId() { return id; }
    public PaymentOrder getOrder() { return order; }
    public User getCustomer() { return customer; }
    public LedgerTransaction getTransaction() { return transaction; }
    public BigDecimal getAmount() { return amount; }
    public BigDecimal getFee() { return fee; }
    public PaymentStatus getStatus() { return status; }
    public BigDecimal getRefundedAmount() { return refundedAmount; }
}
