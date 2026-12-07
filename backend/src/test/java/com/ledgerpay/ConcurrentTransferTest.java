package com.ledgerpay;

import com.ledgerpay.dto.LedgerHealthResponse;
import com.ledgerpay.dto.RegisterRequest;
import com.ledgerpay.dto.SetPinRequest;
import com.ledgerpay.dto.TransferRequest;
import com.ledgerpay.dto.UserResponse;
import com.ledgerpay.ledger.LedgerService;
import com.ledgerpay.service.AccountService;
import com.ledgerpay.service.AuthService;
import com.ledgerpay.service.PinService;
import com.ledgerpay.service.TransferService;
import com.ledgerpay.service.WalletService;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.ActiveProfiles;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Random;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicInteger;

import static org.assertj.core.api.Assertions.assertThat;

@SpringBootTest
@ActiveProfiles("test")                                  // uses the ledgerpay_test database, never your real one
class ConcurrentTransferTest {

    private static final int TRANSFERS = 1_000;
    private static final int THREADS = 50;
    private static final String PIN = "1234";
    private static final BigDecimal START_BALANCE = new BigDecimal("1000.00");
    private static final BigDecimal ONE_RUPEE = new BigDecimal("1.00");

    @Autowired private AuthService authService;
    @Autowired private PinService pinService;
    @Autowired private WalletService walletService;
    @Autowired private AccountService accountService;
    @Autowired private TransferService transferService;
    @Autowired private LedgerService ledgerService;

    // One planned transfer: who pays whom
    private record Job(UserResponse from, UserResponse to) {}

    // WORST CASE: all 1,000 transfers hit the same 2 wallets
    @Test
    void sameTwoWallets_noMoneyIsLost() throws InterruptedException {
        UserResponse alice = newCustomer("alice");
        UserResponse bob = newCustomer("bob");

        List<Job> jobs = new ArrayList<>();
        for (int i = 0; i < TRANSFERS; i++) {
            jobs.add(new Job(alice, bob));
        }
        runAndCheck("same 2 wallets", List.of(alice, bob), jobs);
    }

    // NORMAL CASE: 50 customers pay each other at random (A->B and B->A at the same time too)
    @Test
    void fiftyCustomers_noMoneyIsLost() throws InterruptedException {
        List<UserResponse> customers = new ArrayList<>();
        for (int i = 0; i < 50; i++) {
            customers.add(newCustomer("customer" + i));
        }

        Random random = new Random(42);                                  // fixed seed = same pairs every run
        List<Job> jobs = new ArrayList<>();
        for (int i = 0; i < TRANSFERS; i++) {
            int from = random.nextInt(customers.size());
            int to = (from + 1 + random.nextInt(customers.size() - 1)) % customers.size();   // never yourself
            jobs.add(new Job(customers.get(from), customers.get(to)));
        }
        runAndCheck("50 customers", customers, jobs);
    }

    private void runAndCheck(String name, List<UserResponse> customers, List<Job> jobs)
            throws InterruptedException {
        // ---------- 1. Run all transfers with 50 threads at the same time ----------
        ExecutorService pool = Executors.newFixedThreadPool(THREADS);
        CountDownLatch startGate = new CountDownLatch(1);                // everyone waits here, then GO
        CountDownLatch finished = new CountDownLatch(jobs.size());       // counts down to 0 = all done
        AtomicInteger success = new AtomicInteger();                     // thread-safe counter
        Map<String, Integer> errors = new ConcurrentHashMap<>();         // error name -> count
        Map<Long, Integer> netRupees = new ConcurrentHashMap<>();        // user id -> rupees in minus rupees out

        for (Job job : jobs) {
            pool.submit(() -> {
                try {
                    startGate.await();
                    transferService.transfer(job.from().id(), UUID.randomUUID().toString(),   // new key = new payment
                            new TransferRequest(job.to().upiId(), ONE_RUPEE, PIN));
                    success.incrementAndGet();
                    netRupees.merge(job.from().id(), -1, Integer::sum);
                    netRupees.merge(job.to().id(), 1, Integer::sum);
                } catch (Exception e) {
                    errors.merge(e.getClass().getSimpleName(), 1, Integer::sum);
                } finally {
                    finished.countDown();
                }
            });
        }
        startGate.countDown();                                           // GO!
        boolean allDone = finished.await(3, TimeUnit.MINUTES);
        pool.shutdown();

        // ---------- 2. Compare every wallet: what SHOULD be there vs what IS there ----------
        int wrongBalances = 0;
        for (UserResponse c : customers) {
            BigDecimal expected = START_BALANCE.add(new BigDecimal(netRupees.getOrDefault(c.id(), 0)));
            BigDecimal actual = accountService.getBalance(c.id()).balance();
            if (actual.compareTo(expected) != 0) {
                wrongBalances++;
            }
        }
        LedgerHealthResponse health = ledgerService.checkHealth();

        System.out.println("================ RESULT: " + name + " ================");
        System.out.println("Successful transfers : " + success.get() + " of " + jobs.size());
        System.out.println("Failed transfers     : " + errors);
        System.out.println("Wrong balances       : " + wrongBalances + " of " + customers.size() + " wallets");
        System.out.println("Ledger healthy       : " + health.healthy());
        System.out.println("======================================================");

        assertThat(allDone).as("all transfers finished in time").isTrue();
        assertThat(success.get()).as("at least one transfer worked").isPositive();
        assertThat(wrongBalances).as("wallets with a wrong balance").isZero();
        assertThat(health.healthy()).as("ledger healthy").isTrue();
        // The only allowed failure is a clean "account busy, try again" (no money moved)
        assertThat(errors.keySet()).as("kinds of errors").isSubsetOf("AccountBusyException");
    }

    // A customer with a PIN and 1000.00 in the wallet
    private UserResponse newCustomer(String name) {
        UserResponse user = authService.register(
                new RegisterRequest(name, name + "@race.test", "Test@1234", "CUSTOMER"));
        pinService.setPin(user.id(), new SetPinRequest(PIN, null));
        walletService.topUp(user.id(), START_BALANCE);
        return user;
    }
}
