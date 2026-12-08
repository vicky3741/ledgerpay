package com.ledgerpay.ledger;

import com.ledgerpay.dto.LedgerHealthResponse;
import com.ledgerpay.entity.AccountType;
import com.ledgerpay.entity.EntryDirection;
import com.ledgerpay.entity.LedgerEntry;
import com.ledgerpay.entity.LedgerTransaction;
import com.ledgerpay.entity.TransactionType;
import com.ledgerpay.exception.InsufficientBalanceException;
import com.ledgerpay.repository.AccountRepository;
import com.ledgerpay.repository.LedgerEntryRepository;
import com.ledgerpay.repository.LedgerTransactionRepository;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.Comparator;
import java.util.List;

// The ONLY place where money moves. Rule: total debits == total credits.
@Service
public class LedgerService {

    private static final Logger log = LoggerFactory.getLogger(LedgerService.class);

    private final LedgerTransactionRepository transactionRepository;
    private final LedgerEntryRepository entryRepository;
    private final AccountRepository accountRepository;

    public LedgerService(LedgerTransactionRepository transactionRepository,
                         LedgerEntryRepository entryRepository,
                         AccountRepository accountRepository) {
        this.transactionRepository = transactionRepository;
        this.entryRepository = entryRepository;
        this.accountRepository = accountRepository;
    }

    // MANDATORY = the caller must already be inside a transaction, so balances, entries
    // and the caller's own rows are saved together (or all rolled back together)
    @Transactional(propagation = Propagation.MANDATORY)
    public LedgerTransaction post(TransactionType type, BigDecimal amount, List<Posting> postings) {
        return post(type, amount, postings, null);       // no Idempotency-Key (e.g. top-up)
    }

    @Transactional(propagation = Propagation.MANDATORY)
    public LedgerTransaction post(TransactionType type, BigDecimal amount, List<Posting> postings,
                                  String idempotencyKey) {
        validate(amount, postings);
        checkNoWalletGoesNegative(postings);

        // 1. Wallets FIRST. flush() sends the UPDATEs now:
        //    UPDATE accounts SET balance=?, version=6 WHERE id=? AND version=5
        //    0 rows updated = someone else changed this wallet -> optimistic lock exception -> retry
        for (Posting p : postings) {
            if (isHotAccount(p)) {
                continue;                                // step 2 does these
            }
            if (p.direction() == EntryDirection.DEBIT) {
                p.account().debit(p.amount());           // balance - amount
            } else {
                p.account().credit(p.amount());          // balance + amount
            }
        }
        accountRepository.flush();

        // 2. Then the hot accounts. Many payments use them at once, so the database does the maths:
        //    parallel payments wait in a short queue instead of failing. Id order = no deadlock.
        postings.stream()
                .filter(LedgerService::isHotAccount)
                .sorted(Comparator.comparing(p -> p.account().getId()))
                .forEach(this::updateHotAccount);

        // 3. Last, the transaction and its entries
        LedgerTransaction tx = transactionRepository.save(new LedgerTransaction(type, amount, idempotencyKey));
        for (Posting p : postings) {
            entryRepository.save(new LedgerEntry(tx, p.account(), p.direction(), p.amount()));
        }

        log.info("Ledger posted: txId={} ref={} type={} amount={} entries={}",
                tx.getId(), tx.getReference(), type, amount, postings.size());
        return tx;
    }

    // Hot = many payments use it at once: system accounts and merchant pending accounts (a popular shop)
    private static boolean isHotAccount(Posting p) {
        return p.account().getType() != AccountType.WALLET;
    }

    private void updateHotAccount(Posting p) {
        Long accountId = p.account().getId();
        boolean debit = p.direction() == EntryDirection.DEBIT;

        if (debit && p.account().getType() == AccountType.MERCHANT_PENDING) {
            // A merchant can't go below zero, so the database also checks the balance
            if (accountRepository.takeIfEnough(accountId, p.amount(), Instant.now()) == 0) {
                throw new InsufficientBalanceException("The merchant's pending balance is less than " + p.amount());
            }
        } else {
            accountRepository.addToBalance(accountId, debit ? p.amount().negate() : p.amount(), Instant.now());
        }
    }

    // Self-test: is every rupee accounted for?
    @Transactional(readOnly = true)
    public LedgerHealthResponse checkHealth() {
        BigDecimal debits = entryRepository.sumByDirection(EntryDirection.DEBIT.name());
        BigDecimal credits = entryRepository.sumByDirection(EntryDirection.CREDIT.name());
        BigDecimal sumOfBalances = accountRepository.sumAllBalances();
        List<Long> unbalancedTx = entryRepository.findUnbalancedTransactionIds();
        List<Long> mismatchedAccounts = accountRepository.findAccountIdsWithBalanceMismatch();

        boolean healthy = debits.compareTo(credits) == 0
                && sumOfBalances.signum() == 0
                && unbalancedTx.isEmpty()
                && mismatchedAccounts.isEmpty();

        if (!healthy) {
            log.error("LEDGER UNHEALTHY: debits={} credits={} sumOfBalances={} unbalancedTx={} mismatchedAccounts={}",
                    debits, credits, sumOfBalances, unbalancedTx, mismatchedAccounts);
        }
        return new LedgerHealthResponse(healthy, debits, credits, sumOfBalances,
                unbalancedTx, mismatchedAccounts, Instant.now());
    }

    // These are programming bugs (not user mistakes), so they throw IllegalStateException -> 500
    private void validate(BigDecimal amount, List<Posting> postings) {
        if (postings.size() < 2) {
            throw new IllegalStateException("A transaction needs at least 2 entries");
        }
        BigDecimal debits = BigDecimal.ZERO;
        BigDecimal credits = BigDecimal.ZERO;
        for (Posting p : postings) {
            if (p.amount() == null || p.amount().signum() <= 0) {
                throw new IllegalStateException("Every entry amount must be > 0");
            }
            if (p.amount().scale() > 2) {
                throw new IllegalStateException("Entry amount has more than 2 decimals: " + p.amount());
            }
            if (p.direction() == EntryDirection.DEBIT) {
                debits = debits.add(p.amount());
            } else {
                credits = credits.add(p.amount());
            }
        }
        if (debits.compareTo(credits) != 0) {                    // compareTo, NOT equals (scale!)
            throw new IllegalStateException("Unbalanced transaction: debits " + debits + " != credits " + credits);
        }
        if (amount.compareTo(debits) != 0) {
            throw new IllegalStateException("Transaction amount " + amount + " != total debits " + debits);
        }
    }

    // Business rule (user mistake -> 422): a wallet can't go below zero.
    // Merchant pending accounts are checked in updateHotAccount(). System accounts may go negative.
    private void checkNoWalletGoesNegative(List<Posting> postings) {
        for (Posting p : postings) {
            if (p.direction() == EntryDirection.DEBIT && !isHotAccount(p)
                    && p.account().getBalance().compareTo(p.amount()) < 0) {
                throw new InsufficientBalanceException(
                        "Balance " + p.account().getBalance() + " is less than " + p.amount());
            }
        }
    }
}