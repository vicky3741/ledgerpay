package com.ledgerpay.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.type.SqlTypes;

import java.math.BigDecimal;
import java.util.UUID;

// One money movement ("what happened"). Its ledger entries say "how the money moved".
@Entity
@Table(name = "transactions")
public class LedgerTransaction extends BaseEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Enumerated(EnumType.STRING)
    @JdbcTypeCode(SqlTypes.VARCHAR)
    @Column(nullable = false, length = 20)
    private TransactionType type;

    @Enumerated(EnumType.STRING)
    @JdbcTypeCode(SqlTypes.VARCHAR)
    @Column(nullable = false, length = 20)
    private TransactionStatus status;

    @Column(nullable = false, precision = 19, scale = 2)
    private BigDecimal amount;

    @Column(nullable = false, unique = true, length = 40)
    private String reference;                          // public ID shown to users, e.g. TXN-3F9A...

    @Column(name = "idempotency_key", length = 100)
    private String idempotencyKey;                     // the request's Idempotency-Key, if it had one

    protected LedgerTransaction() {
        // JPA needs an empty constructor
    }

    public LedgerTransaction(TransactionType type, BigDecimal amount, String idempotencyKey) {
        this.type = type;
        this.amount = amount;
        this.idempotencyKey = idempotencyKey;          // null for a top-up
        this.status = TransactionStatus.SUCCESS;       // we only save transactions that fully worked
        this.reference = "TXN-" + UUID.randomUUID().toString().replace("-", "").toUpperCase();
    }

    public Long getId() { return id; }
    public TransactionType getType() { return type; }
    public TransactionStatus getStatus() { return status; }
    public BigDecimal getAmount() { return amount; }
    public String getReference() { return reference; }
    public String getIdempotencyKey() { return idempotencyKey; }
}
