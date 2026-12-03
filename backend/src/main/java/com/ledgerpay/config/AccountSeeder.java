package com.ledgerpay.config;

import com.ledgerpay.service.AccountService;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.stereotype.Component;

// Runs once at startup: system accounts + wallets for old users
@Component
public class AccountSeeder implements ApplicationRunner {

    private static final Logger log = LoggerFactory.getLogger(AccountSeeder.class);

    private final AccountService accountService;

    public AccountSeeder(AccountService accountService) {
        this.accountService = accountService;
    }

    @Override
    public void run(ApplicationArguments args) {
        accountService.ensureSystemAccounts();
        int wallets = accountService.createMissingWallets();
        if (wallets > 0) {
            log.info("Created {} missing wallets for existing users", wallets);
        }
    }
}