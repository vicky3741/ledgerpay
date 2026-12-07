package com.ledgerpay.service;

import com.ledgerpay.dto.BalanceResponse;
import com.ledgerpay.entity.Account;
import com.ledgerpay.entity.AccountType;
import com.ledgerpay.entity.Role;
import com.ledgerpay.entity.SystemAccount;
import com.ledgerpay.entity.User;
import com.ledgerpay.exception.ResourceNotFoundException;
import com.ledgerpay.repository.AccountRepository;
import com.ledgerpay.repository.UserRepository;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class AccountService {

    private static final Logger log = LoggerFactory.getLogger(AccountService.class);

    private final AccountRepository accountRepository;
    private final UserRepository userRepository;

    public AccountService(AccountRepository accountRepository, UserRepository userRepository) {
        this.accountRepository = accountRepository;
        this.userRepository = userRepository;
    }

    // Called from register (same transaction): user + wallet are saved together, or neither
    @Transactional
    public Account createWallet(User user) {
        Account wallet = accountRepository.save(Account.walletFor(user));
        log.info("Wallet created: accountId={} userId={}", wallet.getId(), user.getId());
        return wallet;
    }

    // Called from merchant onboarding (same transaction). Payments wait here until settlement (Phase 10).
    @Transactional
    public Account createMerchantPending(User user) {
        Account pending = accountRepository.save(Account.merchantPendingFor(user));
        log.info("Merchant pending account created: accountId={} userId={}", pending.getId(), user.getId());
        return pending;
    }

    @Transactional(readOnly = true)
    public Account getWallet(Long userId) {
        return accountRepository.findByUserIdAndType(userId, AccountType.WALLET)
                .orElseThrow(() -> new ResourceNotFoundException("Wallet not found for user " + userId));
    }

    @Transactional(readOnly = true)
    public BalanceResponse getBalance(Long userId) {
        Account wallet = getWallet(userId);
        return new BalanceResponse(wallet.getId(), wallet.getUser().getUpiId(),
                wallet.getBalance(), wallet.getCurrency());
    }

    @Transactional(readOnly = true)
    public Account getSystemAccount(SystemAccount code) {
        return accountRepository.findByCode(code)
                .orElseThrow(() -> new IllegalStateException("System account missing: " + code));   // a bug, not user error
    }

    // Startup: each system account must exist exactly once
    @Transactional
    public void ensureSystemAccounts() {
        for (SystemAccount code : SystemAccount.values()) {
            if (!accountRepository.existsByCode(code)) {
                accountRepository.save(Account.system(code));
                log.info("System account created: {}", code);
            }
        }
    }

    // Startup: users created before Phase 4 have no wallet yet (admins never get one)
    @Transactional
    public int createMissingWallets() {
        int created = 0;
        for (User user : userRepository.findAll()) {
            boolean needsWallet = user.getRole() != Role.ADMIN
                    && !accountRepository.existsByUserIdAndType(user.getId(), AccountType.WALLET);
            if (needsWallet) {
                createWallet(user);
                created++;
            }
        }
        return created;
    }
}
