package com.ledgerpay.service;

import com.ledgerpay.dto.PageResponse;
import com.ledgerpay.dto.TopUpResponse;
import com.ledgerpay.dto.WalletTransactionResponse;
import com.ledgerpay.entity.Account;
import com.ledgerpay.entity.LedgerEntry;
import com.ledgerpay.entity.LedgerTransaction;
import com.ledgerpay.entity.SystemAccount;
import com.ledgerpay.entity.TransactionType;
import com.ledgerpay.ledger.LedgerService;
import com.ledgerpay.ledger.MoneyTransactionRunner;
import com.ledgerpay.ledger.Posting;
import com.ledgerpay.repository.LedgerEntryRepository;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

@Service
public class WalletService {

    private static final int MAX_PAGE_SIZE = 100;

    private final AccountService accountService;
    private final LedgerService ledgerService;
    private final LedgerEntryRepository entryRepository;
    private final MoneyTransactionRunner moneyTransactionRunner;

    public WalletService(AccountService accountService, LedgerService ledgerService,
                         LedgerEntryRepository entryRepository,
                         MoneyTransactionRunner moneyTransactionRunner) {
        this.accountService = accountService;
        this.ledgerService = ledgerService;
        this.entryRepository = entryRepository;
        this.moneyTransactionRunner = moneyTransactionRunner;
    }

    // Not @Transactional: the runner opens the transaction and retries if an account was busy.
    // (BANK_CLEARING is used by EVERY top-up, so two top-ups at once do collide.)
    public TopUpResponse topUp(Long userId, BigDecimal rawAmount) {
        BigDecimal amount = rawAmount.setScale(2, RoundingMode.UNNECESSARY);   // 500 -> 500.00
        return moneyTransactionRunner.run(() -> addMoney(userId, amount));
    }

    // Top-up: DEBIT BANK_CLEARING -> CREDIT my wallet
    private TopUpResponse addMoney(Long userId, BigDecimal amount) {
        Account wallet = accountService.getWallet(userId);
        Account bank = accountService.getSystemAccount(SystemAccount.BANK_CLEARING);

        LedgerTransaction tx = ledgerService.post(TransactionType.TOPUP, amount, List.of(
                Posting.debit(bank, amount),
                Posting.credit(wallet, amount)));

        return new TopUpResponse(tx.getId(), tx.getReference(), amount,
                wallet.getBalance(), tx.getCreatedAt());
    }

    // My history, newest first. Always 2 queries per page (no N+1).
    @Transactional(readOnly = true)
    public PageResponse<WalletTransactionResponse> history(Long userId, int page, int size) {
        Account wallet = accountService.getWallet(userId);
        int safePage = Math.max(page, 0);
        int safeSize = Math.min(Math.max(size, 1), MAX_PAGE_SIZE);

        // Query 1: one page of MY entries (+ their transaction)
        Page<LedgerEntry> entries = entryRepository.findByAccountIdWithTransaction(wallet.getId(),
                PageRequest.of(safePage, safeSize, Sort.by(Sort.Direction.DESC, "id")));

        // Query 2: the OTHER side of all those transactions at once (who I paid / who paid me)
        List<Long> txIds = entries.stream().map(e -> e.getTransaction().getId()).toList();
        Map<Long, String> counterparties = new HashMap<>();
        if (!txIds.isEmpty()) {
            for (LedgerEntry other : entryRepository.findOtherSides(txIds, wallet.getId())) {
                counterparties.putIfAbsent(other.getTransaction().getId(), nameOf(other.getAccount()));
            }
        }

        Page<WalletTransactionResponse> result = entries.map(e -> new WalletTransactionResponse(
                e.getTransaction().getId(),
                e.getTransaction().getReference(),
                e.getTransaction().getType(),
                e.getDirection(),
                e.getAmount(),
                counterparties.get(e.getTransaction().getId()),
                e.getCreatedAt()));
        return PageResponse.from(result);
    }

    // A user's wallet -> their UPI ID; a system account -> its code (e.g. BANK_CLEARING)
    private static String nameOf(Account account) {
        return account.getUser() != null ? account.getUser().getUpiId() : account.getCode().name();
    }
}