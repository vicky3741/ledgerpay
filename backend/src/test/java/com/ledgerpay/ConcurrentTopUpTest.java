package com.ledgerpay;

import com.ledgerpay.dto.RegisterRequest;
import com.ledgerpay.dto.UserResponse;
import com.ledgerpay.ledger.LedgerService;
import com.ledgerpay.service.AccountService;
import com.ledgerpay.service.AuthService;
import com.ledgerpay.service.WalletService;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.ActiveProfiles;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicInteger;

import static org.assertj.core.api.Assertions.assertThat;

// 50 different customers top up at the same time. The only account they share is BANK_CLEARING.
@SpringBootTest
@ActiveProfiles("test")
class ConcurrentTopUpTest {

    private static final int TOP_UPS = 1_000;
    private static final int CUSTOMERS = 50;

    @Autowired private AuthService authService;
    @Autowired private WalletService walletService;
    @Autowired private AccountService accountService;
    @Autowired private LedgerService ledgerService;

    @Test
    void differentCustomers_doNotBlockEachOther() throws InterruptedException {
        // ---------- 1. 50 customers with 0.00 ----------
        List<UserResponse> customers = new ArrayList<>();
        for (int i = 0; i < CUSTOMERS; i++) {
            customers.add(authService.register(new RegisterRequest(
                    "topup" + i, "topup" + i + "@topup.test", "Test@1234", "CUSTOMER")));
        }

        // ---------- 2. 1,000 top-ups of 1 rupee, 50 threads at the same time ----------
        ExecutorService pool = Executors.newFixedThreadPool(50);
        CountDownLatch startGate = new CountDownLatch(1);
        CountDownLatch finished = new CountDownLatch(TOP_UPS);
        AtomicInteger success = new AtomicInteger();
        AtomicInteger failed = new AtomicInteger();

        for (int i = 0; i < TOP_UPS; i++) {
            UserResponse customer = customers.get(i % CUSTOMERS);
            pool.submit(() -> {
                try {
                    startGate.await();
                    walletService.topUp(customer.id(), BigDecimal.ONE);
                    success.incrementAndGet();
                } catch (Exception e) {
                    failed.incrementAndGet();
                } finally {
                    finished.countDown();
                }
            });
        }
        startGate.countDown();                                           // GO!
        boolean allDone = finished.await(3, TimeUnit.MINUTES);
        pool.shutdown();

        // ---------- 3. Check the money ----------
        BigDecimal totalInWallets = BigDecimal.ZERO;
        for (UserResponse c : customers) {
            totalInWallets = totalInWallets.add(accountService.getBalance(c.id()).balance());
        }
        System.out.println("================ RESULT: top-ups ================");
        System.out.println("Successful top-ups : " + success.get() + " of " + TOP_UPS);
        System.out.println("Refused as busy    : " + failed.get());
        System.out.println("Money in wallets   : " + totalInWallets);
        System.out.println("=================================================");

        assertThat(allDone).as("all top-ups finished in time").isTrue();
        assertThat(totalInWallets).as("money in wallets").isEqualByComparingTo(new BigDecimal(success.get()));
        assertThat(ledgerService.checkHealth().healthy()).as("ledger healthy").isTrue();
        assertThat(success.get()).as("almost all top-ups work").isGreaterThanOrEqualTo(950);
    }
}