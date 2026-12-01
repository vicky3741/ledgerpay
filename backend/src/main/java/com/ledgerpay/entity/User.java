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

@Entity
@Table(name = "users")
public class User extends BaseEntity {          // gets created_at + updated_at for free

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false, length = 100)
    private String name;

    @Column(nullable = false, unique = true, length = 150)
    private String email;

    @Column(name = "password_hash", nullable = false, length = 100)
    private String passwordHash;                // BCrypt hash, NEVER the real password

    @Enumerated(EnumType.STRING)                // saved as "CUSTOMER", not 0
    @JdbcTypeCode(SqlTypes.VARCHAR)             // plain VARCHAR column, not MySQL ENUM
    @Column(nullable = false, length = 20)
    private Role role;

    @Column(name = "upi_id", nullable = false, unique = true, length = 100)
    private String upiId;                       // e.g. vicky@ledgerpay

    @Column(name = "pin_hash", length = 100)
    private String pinHash;                     // NULL until the user sets a PIN (Phase 4)

    @Enumerated(EnumType.STRING)
    @JdbcTypeCode(SqlTypes.VARCHAR)
    @Column(nullable = false, length = 20)
    private UserStatus status = UserStatus.ACTIVE;

    protected User() {
        // JPA needs an empty constructor
    }

    public User(String name, String email, String passwordHash, Role role, String upiId) {
        this.name = name;
        this.email = email;
        this.passwordHash = passwordHash;
        this.role = role;
        this.upiId = upiId;
    }

    public Long getId() { return id; }
    public String getName() { return name; }
    public String getEmail() { return email; }
    public String getPasswordHash() { return passwordHash; }
    public Role getRole() { return role; }
    public String getUpiId() { return upiId; }
    public String getPinHash() { return pinHash; }
    public UserStatus getStatus() { return status; }

    public void setPinHash(String pinHash) { this.pinHash = pinHash; }
    public void setStatus(UserStatus status) { this.status = status; }
}