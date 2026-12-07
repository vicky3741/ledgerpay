package com.ledgerpay.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.OneToOne;
import jakarta.persistence.Table;

import java.math.BigDecimal;

// A merchant's business profile (the login itself is in users)
@Entity
@Table(name = "merchants")
public class Merchant extends BaseEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @OneToOne(fetch = FetchType.LAZY, optional = false)              // one user = one business
    @JoinColumn(name = "user_id", nullable = false, unique = true)
    private User user;

    @Column(name = "business_name", nullable = false, length = 150)
    private String businessName;

    @Column(name = "fee_percent", nullable = false, precision = 5, scale = 2)
    private BigDecimal feePercent = new BigDecimal("2.00");          // LedgerPay decides this, not the merchant

    @OneToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "pending_account_id", nullable = false, unique = true)
    private Account pendingAccount;                                  // money waiting for the daily payout

    protected Merchant() {
        // JPA needs an empty constructor
    }

    public Merchant(User user, String businessName, Account pendingAccount) {
        this.user = user;
        this.businessName = businessName;
        this.pendingAccount = pendingAccount;
    }

    public Long getId() { return id; }
    public User getUser() { return user; }
    public String getBusinessName() { return businessName; }
    public BigDecimal getFeePercent() { return feePercent; }
    public Account getPendingAccount() { return pendingAccount; }
}
