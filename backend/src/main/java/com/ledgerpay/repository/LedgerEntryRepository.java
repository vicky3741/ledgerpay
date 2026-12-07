package com.ledgerpay.repository;

import com.ledgerpay.entity.LedgerEntry;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.math.BigDecimal;
import java.util.Collection;
import java.util.List;

public interface LedgerEntryRepository extends JpaRepository<LedgerEntry, Long> {

    // All entries of one transaction + their accounts + users, in ONE query
    @Query("select e from LedgerEntry e join fetch e.account a left join fetch a.user " +
            "where e.transaction.id = :txId")
    List<LedgerEntry> findByTransactionIdWithAccounts(@Param("txId") Long txId);

    // History: one page of an account's entries (+ their transaction). countQuery = for totalPages
    @Query(value = "select e from LedgerEntry e join fetch e.transaction where e.account.id = :accountId",
            countQuery = "select count(e) from LedgerEntry e where e.account.id = :accountId")
    Page<LedgerEntry> findByAccountIdWithTransaction(@Param("accountId") Long accountId, Pageable pageable);

    // The "other side" of many transactions at once (avoids N+1 queries)
    @Query("select e from LedgerEntry e join fetch e.account a left join fetch a.user " +
            "where e.transaction.id in :txIds and a.id <> :accountId order by e.id")   // merchant before PLATFORM_FEES
    List<LedgerEntry> findOtherSides(@Param("txIds") Collection<Long> txIds,
                                     @Param("accountId") Long accountId);

    // ----- Ledger health (plain SQL) -----

    @Query(value = "SELECT COALESCE(SUM(amount), 0) FROM ledger_entries WHERE direction = :direction",
            nativeQuery = true)
    BigDecimal sumByDirection(@Param("direction") String direction);

    // Transactions whose own debits != credits (should ALWAYS be empty)
    @Query(value = "SELECT transaction_id FROM ledger_entries GROUP BY transaction_id " +
            "HAVING SUM(CASE WHEN direction = 'DEBIT' THEN amount ELSE 0 END) <> " +
            "       SUM(CASE WHEN direction = 'CREDIT' THEN amount ELSE 0 END)",
            nativeQuery = true)
    List<Long> findUnbalancedTransactionIds();
}
