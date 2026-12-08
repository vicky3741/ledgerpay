package com.ledgerpay.repository;

import com.ledgerpay.entity.Account;
import com.ledgerpay.entity.AccountType;
import com.ledgerpay.entity.SystemAccount;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;
import java.util.Optional;

public interface AccountRepository extends JpaRepository<Account, Long> {

    Optional<Account> findByUserIdAndType(Long userId, AccountType type);   // user.id + type

    boolean existsByUserIdAndType(Long userId, AccountType type);

    Optional<Account> findByCode(SystemAccount code);

    boolean existsByCode(SystemAccount code);

    // The DATABASE does the maths, so parallel updates queue up instead of failing.
    // version + 1: anyone who read the old balance still gets an optimistic lock conflict.
    @Modifying
    @Query("update Account a set a.balance = a.balance + :delta, a.version = a.version + 1, a.updatedAt = :now " +
            "where a.id = :id")
    int addToBalance(@Param("id") Long id, @Param("delta") BigDecimal delta, @Param("now") Instant now);

    // Takes money out ONLY if there is enough. Check + change in one step. Returns 0 = not enough money.
    @Modifying
    @Query("update Account a set a.balance = a.balance - :amount, a.version = a.version + 1, a.updatedAt = :now " +
            "where a.id = :id and a.balance >= :amount")
    int takeIfEnough(@Param("id") Long id, @Param("amount") BigDecimal amount, @Param("now") Instant now);

    // ----- Ledger health (plain SQL) -----

    @Query(value = "SELECT COALESCE(SUM(balance), 0) FROM accounts", nativeQuery = true)
    BigDecimal sumAllBalances();                                            // must be 0.00

    // Accounts whose cached balance != (credits - debits) in the ledger (should ALWAYS be empty)
    @Query(value = "SELECT a.id FROM accounts a LEFT JOIN (" +
            "  SELECT account_id, SUM(CASE WHEN direction = 'CREDIT' THEN amount ELSE -amount END) AS net" +
            "  FROM ledger_entries GROUP BY account_id" +
            ") l ON l.account_id = a.id " +
            "WHERE a.balance <> COALESCE(l.net, 0)",
            nativeQuery = true)
    List<Long> findAccountIdsWithBalanceMismatch();
}