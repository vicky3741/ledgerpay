package com.ledgerpay.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;
import jakarta.persistence.UniqueConstraint;

// "I have already done this request, and this was the answer."
@Entity
@Table(name = "idempotency_keys",
        uniqueConstraints = @UniqueConstraint(name = "uk_idempotency_user_key",
                columnNames = {"user_id", "idem_key"}))      // the DB allows each key only once per user
public class IdempotencyRecord extends BaseEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "user_id", nullable = false)
    private User user;

    // utf8mb4_bin = exact match. MySQL's default would treat "ABC" and "abc" as the same key!
    @Column(name = "idem_key", nullable = false, length = 100,
            columnDefinition = "varchar(100) collate utf8mb4_bin")
    private String idemKey;

    @Column(name = "request_hash", nullable = false, length = 64)
    private String requestHash;                              // SHA-256: is it really the same request?

    @Column(name = "response_body", columnDefinition = "text")
    private String responseBody;                             // the saved answer (JSON)

    @Column(name = "status_code")
    private Integer statusCode;                              // e.g. 201

    protected IdempotencyRecord() {
        // JPA needs an empty constructor
    }

    public IdempotencyRecord(User user, String idemKey, String requestHash) {
        this.user = user;
        this.idemKey = idemKey;
        this.requestHash = requestHash;
    }

    public void saveResponse(int statusCode, String responseBody) {
        this.statusCode = statusCode;
        this.responseBody = responseBody;
    }

    public Long getId() { return id; }
    public User getUser() { return user; }
    public String getIdemKey() { return idemKey; }
    public String getRequestHash() { return requestHash; }
    public String getResponseBody() { return responseBody; }
    public Integer getStatusCode() { return statusCode; }
}
