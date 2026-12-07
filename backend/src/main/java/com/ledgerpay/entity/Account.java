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
import jakarta.persistence.UniqueConstraint;
import jakarta.persistence.Version;
import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.type.SqlTypes;

import java.math.BigDecimal;

@Entity
@Table(name = "accounts",
        uniqueConstraints = @UniqueConstraint(name = "uk_accounts_user_type",
                columnNames = {"user_id", "type"}))   // one wallet per user
public class Account extends BaseEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "user_id")                     // NULL for system accounts
    private User user;

    @Enumerated(EnumType.STRING)
    @JdbcTypeCode(SqlTypes.VARCHAR)
    @Column(nullable = false, length = 20)
    private AccountType type;

    @Enumerated(EnumType.STRING)
    @JdbcTypeCode(SqlTypes.VARCHAR)
    @Column(unique = true, length = 30)               // each system account exists once
    private SystemAccount code;                       // NULL for user accounts

    @Column(nullable = false, precision = 19, scale = 2)   // DECIMAL(19,2): never double!
    private BigDecimal balance = new BigDecimal("0.00");

    @Column(nullable = false, length = 3)
    private String currency = "INR";

    @Version                                          // optimistic lock: +1 on every update (Hibernate does it)
    @Column(nullable = false)
    private long version;

    protected Account() {
        // JPA needs an empty constructor
    }

    private Account(User user, AccountType type, SystemAccount code) {
        this.user = user;
        this.type = type;
        this.code = code;
    }

    // Static factories: clear names instead of a confusing constructor
    public static Account walletFor(User user) {
        return new Account(user, AccountType.WALLET, null);
    }

    public static Account merchantPendingFor(User user) {
        return new Account(user, AccountType.MERCHANT_PENDING, null);
    }

    public static Account system(SystemAccount code) {
        return new Account(null, AccountType.SYSTEM, code);
    }

    public Long getId() { return id; }
    public User getUser() { return user; }
    public AccountType getType() { return type; }
    public SystemAccount getCode() { return code; }
    public BigDecimal getBalance() { return balance; }
    public String getCurrency() { return currency; }

    // Only LedgerService should call these
    public void credit(BigDecimal amount) { this.balance = this.balance.add(amount); }       // money IN
    public void debit(BigDecimal amount) { this.balance = this.balance.subtract(amount); }   // money OUT
}
