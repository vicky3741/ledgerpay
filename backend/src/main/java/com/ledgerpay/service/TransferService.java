package com.ledgerpay.service;

import com.ledgerpay.dto.TransferRequest;
import com.ledgerpay.dto.TransferResponse;
import com.ledgerpay.entity.Account;
import com.ledgerpay.entity.EntryDirection;
import com.ledgerpay.entity.LedgerEntry;
import com.ledgerpay.entity.LedgerTransaction;
import com.ledgerpay.entity.Role;
import com.ledgerpay.entity.TransactionType;
import com.ledgerpay.entity.User;
import com.ledgerpay.entity.UserStatus;
import com.ledgerpay.exception.BusinessRuleException;
import com.ledgerpay.exception.ResourceNotFoundException;
import com.ledgerpay.ledger.LedgerService;
import com.ledgerpay.ledger.Posting;
import com.ledgerpay.repository.LedgerEntryRepository;
import com.ledgerpay.repository.LedgerTransactionRepository;
import com.ledgerpay.repository.UserRepository;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.List;
import java.util.Optional;

@Service
public class TransferService {

    private static final Logger log = LoggerFactory.getLogger(TransferService.class);

    private final UserRepository userRepository;
    private final AccountService accountService;
    private final PinService pinService;
    private final LedgerService ledgerService;
    private final LedgerTransactionRepository transactionRepository;
    private final LedgerEntryRepository entryRepository;
    private final IdempotencyService idempotencyService;

    public TransferService(UserRepository userRepository, AccountService accountService,
                           PinService pinService, LedgerService ledgerService,
                           LedgerTransactionRepository transactionRepository,
                           LedgerEntryRepository entryRepository,
                           IdempotencyService idempotencyService) {
        this.userRepository = userRepository;
        this.accountService = accountService;
        this.pinService = pinService;
        this.ledgerService = ledgerService;
        this.transactionRepository = transactionRepository;
        this.entryRepository = entryRepository;
        this.idempotencyService = idempotencyService;
    }

    // NOT @Transactional on purpose: the slow PIN check (BCrypt) runs once, outside the DB transaction.
    // Only moveMoney() runs inside a transaction, and only that part is retried.
    public TransferResponse transfer(Long senderId, String idempotencyKey, TransferRequest request) {
        String toUpiId = request.toUpiId().trim().toLowerCase();
        BigDecimal amount = request.amount().setScale(2, RoundingMode.UNNECESSARY);
        String requestHash = IdempotencyService.hash("TRANSFER", toUpiId, amount.toPlainString());   // no PIN!

        // 1. Same key as before? Return the saved answer, no money moves
        Optional<TransferResponse> saved = idempotencyService.findSavedResponse(
                senderId, idempotencyKey, requestHash, TransferResponse.class);
        if (saved.isPresent()) {
            return saved.get();
        }

        // 2. PIN (422 if wrong)
        User sender = userRepository.findById(senderId)
                .orElseThrow(() -> new ResourceNotFoundException("User " + senderId + " not found"));
        pinService.verify(sender, request.pin());

        // 3. Move the money and save the key together, in ONE transaction
        return idempotencyService.runOnce(senderId, idempotencyKey, requestHash, TransferResponse.class,
                () -> moveMoney(sender, toUpiId, amount, idempotencyKey));
    }

    // P2P transfer by UPI ID: DEBIT my wallet -> CREDIT their wallet
    private TransferResponse moveMoney(User sender, String toUpiId, BigDecimal amount, String idempotencyKey) {
        User receiver = userRepository.findByUpiId(toUpiId)
                .filter(u -> u.getRole() != Role.ADMIN)                  // admins have no wallet
                .orElseThrow(() -> new ResourceNotFoundException("No user with UPI ID " + toUpiId));

        if (receiver.getId().equals(sender.getId())) {
            throw new BusinessRuleException("You can't send money to yourself");
        }
        if (receiver.getStatus() == UserStatus.FROZEN) {
            throw new BusinessRuleException("The receiver's account is frozen");
        }

        Account from = accountService.getWallet(sender.getId());         // fresh balance + version on every try
        Account to = accountService.getWallet(receiver.getId());

        LedgerTransaction tx = ledgerService.post(TransactionType.TRANSFER, amount, List.of(
                Posting.debit(from, amount),                             // 422 if balance too low
                Posting.credit(to, amount)), idempotencyKey);

        log.info("Transfer done: txId={} fromUserId={} toUserId={} amount={}",
                tx.getId(), sender.getId(), receiver.getId(), amount);
        return new TransferResponse(tx.getId(), tx.getReference(), tx.getStatus(),
                sender.getUpiId(), receiver.getUpiId(), amount, tx.getCreatedAt());
    }

    // Only the sender or the receiver may see a transfer (others get 404, not 403)
    @Transactional(readOnly = true)
    public TransferResponse getTransfer(Long userId, Long transactionId) {
        LedgerTransaction tx = transactionRepository.findById(transactionId)
                .filter(t -> t.getType() == TransactionType.TRANSFER)
                .orElseThrow(() -> notFound(transactionId));

        List<LedgerEntry> entries = entryRepository.findByTransactionIdWithAccounts(transactionId);
        User from = userOf(entries, EntryDirection.DEBIT);               // DEBIT side = sender
        User to = userOf(entries, EntryDirection.CREDIT);                // CREDIT side = receiver

        if (!from.getId().equals(userId) && !to.getId().equals(userId)) {
            throw notFound(transactionId);                               // don't reveal it exists
        }
        return new TransferResponse(tx.getId(), tx.getReference(), tx.getStatus(),
                from.getUpiId(), to.getUpiId(), tx.getAmount(), tx.getCreatedAt());
    }

    private static User userOf(List<LedgerEntry> entries, EntryDirection direction) {
        return entries.stream()
                .filter(e -> e.getDirection() == direction)
                .findFirst()
                .map(e -> e.getAccount().getUser())
                .orElseThrow(() -> new IllegalStateException("Transfer has no " + direction + " entry"));
    }

    private static ResourceNotFoundException notFound(Long id) {
        return new ResourceNotFoundException("Transfer " + id + " not found");
    }
}
