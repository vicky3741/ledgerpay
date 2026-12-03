package com.ledgerpay.repository;

import com.ledgerpay.entity.Account;
import com.ledgerpay.entity.AccountType;
import com.ledgerpay.entity.SystemAccount;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;

import java.math.BigDecimal;
import java.util.List;
import java.util.Optional;

public interface AccountRepository extends JpaRepository<Account, Long> {

    Optional<Account> findByUserIdAndType(Long userId, AccountType type);   // user.id + type

    boolean existsByUserIdAndType(Long userId, AccountType type);

    Optional<Account> findByCode(SystemAccount code);

    boolean existsByCode(SystemAccount code);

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