package com.ledgerpay;

import com.ledgerpay.dto.RegisterRequest;
import com.ledgerpay.dto.SetPinRequest;
import com.ledgerpay.dto.TransferRequest;
import com.ledgerpay.dto.TransferResponse;
import com.ledgerpay.dto.UserResponse;
import com.ledgerpay.exception.DuplicateRequestException;
import com.ledgerpay.exception.InsufficientBalanceException;
import com.ledgerpay.exception.InvalidIdempotencyKeyException;
import com.ledgerpay.ledger.LedgerService;
import com.ledgerpay.service.AccountService;
import com.ledgerpay.service.AuthService;
import com.ledgerpay.service.PinService;
import com.ledgerpay.service.TransferService;
import com.ledgerpay.service.WalletService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.ActiveProfiles;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

@SpringBootTest
@ActiveProfiles("test")
class IdempotentTransferTest {

    private static final String PIN = "1234";

    @Autowired private AuthService authService;
    @Autowired private PinService pinService;
    @Autowired private WalletService walletService;
    @Autowired private AccountService accountService;
    @Autowired private TransferService transferService;
    @Autowired private LedgerService ledgerService;

    private UserResponse sender;                         // starts with 1000.00
    private UserResponse receiver;                       // starts with 0.00
    private String key;

    @BeforeEach                                          // runs before EVERY test: fresh users, fresh key
    void setUp() {
        sender = newCustomer();
        receiver = newCustomer();
        walletService.topUp(sender.id(), new BigDecimal("1000.00"));
        key = UUID.randomUUID().toString();
    }

    @Test
    void sameKeyFiftyTimesAtOnce_chargesOnlyOnce() throws Exception {
        ExecutorService pool = Executors.newFixedThreadPool(50);
        CountDownLatch startGate = new CountDownLatch(1);
        List<Future<TransferResponse>> results = new ArrayList<>();
        for (int i = 0; i < 50; i++) {
            results.add(pool.submit(() -> {
                startGate.await();
                return send(sender, key, "100.00");
            }));
        }
        startGate.countDown();                           // 50 "double-clicks" at the same moment

        Set<TransferResponse> answers = new HashSet<>();
        for (Future<TransferResponse> result : results) {
            answers.add(result.get());                   // get() throws if that request failed
        }
        pool.shutdown();

        assertThat(answers).as("all 50 got the same answer").hasSize(1);
        assertBalance(sender, "900.00");                 // charged once, not 50 times
        assertBalance(receiver, "100.00");
        assertThat(ledgerService.checkHealth().healthy()).isTrue();
    }

    @Test
    void sameKeyLater_returnsTheSavedAnswer() {
        TransferResponse first = send(sender, key, "100.00");
        TransferResponse second = send(sender, key, "100");          // 100 and 100.00 are the same amount

        assertThat(second).isEqualTo(first);
        assertBalance(sender, "900.00");
    }

    @Test
    void sameKeyDifferentAmount_isRejected() {
        send(sender, key, "100.00");

        assertThatThrownBy(() -> send(sender, key, "200.00")).isInstanceOf(DuplicateRequestException.class);
        assertBalance(sender, "900.00");
    }

    @Test
    void failedTransfer_doesNotUseUpTheKey() {
        assertThatThrownBy(() -> send(sender, key, "5000.00")).isInstanceOf(InsufficientBalanceException.class);

        walletService.topUp(sender.id(), new BigDecimal("4000.00"));
        send(sender, key, "5000.00");                    // same key, now it works
        assertBalance(sender, "0.00");
    }

    @Test
    void keysBelongToOneUser_andAreCaseSensitive() {
        walletService.topUp(receiver.id(), new BigDecimal("50.00"));
        UserResponse third = newCustomer();

        transferService.transfer(sender.id(), "my-key-abc", new TransferRequest(third.upiId(), BigDecimal.TEN, PIN));
        transferService.transfer(receiver.id(), "my-key-abc", new TransferRequest(third.upiId(), BigDecimal.TEN, PIN));
        transferService.transfer(sender.id(), "my-key-ABC", new TransferRequest(third.upiId(), BigDecimal.TEN, PIN));

        assertBalance(third, "30.00");                   // 3 different payments
    }

    @Test
    void badKeyFormat_isRejected() {
        assertThatThrownBy(() -> send(sender, "short", "100.00")).isInstanceOf(InvalidIdempotencyKeyException.class);
        assertBalance(sender, "1000.00");
    }

    private TransferResponse send(UserResponse from, String idempotencyKey, String amount) {
        return transferService.transfer(from.id(), idempotencyKey,
                new TransferRequest(receiver.upiId(), new BigDecimal(amount), PIN));
    }

    private void assertBalance(UserResponse user, String expected) {
        assertThat(accountService.getBalance(user.id()).balance()).isEqualByComparingTo(expected);
    }

    private UserResponse newCustomer() {
        String name = "idem" + UUID.randomUUID().toString().substring(0, 8);
        UserResponse user = authService.register(
                new RegisterRequest(name, name + "@idem.test", "Test@1234", "CUSTOMER"));
        pinService.setPin(user.id(), new SetPinRequest(PIN, null));
        return user;
    }
}
