package com.ledgerpay;

import com.ledgerpay.dto.CreateOrderRequest;
import com.ledgerpay.dto.OnboardMerchantRequest;
import com.ledgerpay.dto.PayOrderRequest;
import com.ledgerpay.dto.PaymentResponse;
import com.ledgerpay.dto.RefundRequest;
import com.ledgerpay.dto.RefundResponse;
import com.ledgerpay.dto.RegisterRequest;
import com.ledgerpay.dto.SetPinRequest;
import com.ledgerpay.dto.UserResponse;
import com.ledgerpay.entity.Account;
import com.ledgerpay.entity.AccountType;
import com.ledgerpay.entity.PaymentStatus;
import com.ledgerpay.entity.SystemAccount;
import com.ledgerpay.entity.TransactionType;
import com.ledgerpay.exception.BusinessRuleException;
import com.ledgerpay.exception.InsufficientBalanceException;
import com.ledgerpay.exception.InvalidPinException;
import com.ledgerpay.exception.ResourceNotFoundException;
import com.ledgerpay.ledger.LedgerService;
import com.ledgerpay.ledger.MoneyTransactionRunner;
import com.ledgerpay.ledger.Posting;
import com.ledgerpay.repository.AccountRepository;
import com.ledgerpay.service.AccountService;
import com.ledgerpay.service.AuthService;
import com.ledgerpay.service.MerchantService;
import com.ledgerpay.service.OrderService;
import com.ledgerpay.service.PaymentService;
import com.ledgerpay.service.PinService;
import com.ledgerpay.service.RefundService;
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
import java.util.concurrent.Callable;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutionException;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

@SpringBootTest
@ActiveProfiles("test")
class RefundTest {

    private static final String PIN = "1234";

    @Autowired private AuthService authService;
    @Autowired private PinService pinService;
    @Autowired private WalletService walletService;
    @Autowired private AccountService accountService;
    @Autowired private MerchantService merchantService;
    @Autowired private OrderService orderService;
    @Autowired private PaymentService paymentService;
    @Autowired private RefundService refundService;
    @Autowired private LedgerService ledgerService;
    @Autowired private MoneyTransactionRunner moneyTransactionRunner;
    @Autowired private AccountRepository accountRepository;

    private UserResponse shop;
    private UserResponse customer;                       // starts with 1000.00
    private BigDecimal feesBefore;

    @BeforeEach
    void setUp() {
        shop = newShop();
        customer = newCustomer("1000.00");
        feesBefore = platformFees();
    }

    @Test
    void fullRefund_bringsEverythingBack() {
        Long paymentId = paidOrder(customer, "500.00");

        RefundResponse refund = refund(paymentId, "500.00", newKey());

        assertThat(refund.feeReturned()).isEqualByComparingTo("10.00");
        assertThat(walletOf(customer)).isEqualByComparingTo("1000.00");              // as before the payment
        assertThat(pendingOf(shop)).isEqualByComparingTo("0.00");
        assertThat(platformFees()).isEqualByComparingTo(feesBefore);
        assertThat(statusOf(paymentId)).isEqualTo(PaymentStatus.REFUNDED);
        assertThat(ledgerService.checkHealth().healthy()).isTrue();
    }

    @Test
    void partialRefunds_thenOverRefundIsRejected() {
        Long paymentId = paidOrder(customer, "500.00");

        assertThat(refund(paymentId, "250.00", newKey()).feeReturned()).isEqualByComparingTo("5.00");
        assertThat(statusOf(paymentId)).isEqualTo(PaymentStatus.PARTIALLY_REFUNDED);

        assertThatThrownBy(() -> refund(paymentId, "250.01", newKey()))
                .isInstanceOf(BusinessRuleException.class).hasMessage("You can refund at most 250.00");

        refund(paymentId, "250.00", newKey());
        assertThat(statusOf(paymentId)).isEqualTo(PaymentStatus.REFUNDED);
        assertThatThrownBy(() -> refund(paymentId, "0.01", newKey()))
                .isInstanceOf(BusinessRuleException.class).hasMessage("This payment is already fully refunded");
        assertThat(walletOf(customer)).isEqualByComparingTo("1000.00");
        assertThat(refundService.listForMerchant(shop.id(), 0, 10).totalElements()).isEqualTo(2);
    }

    @Test
    void tenRefundsAtOnce_neverMoreThanPaid() throws Exception {
        Long paymentId = paidOrder(customer, "500.00");
        List<Callable<RefundResponse>> clicks = new ArrayList<>();
        for (int i = 0; i < 10; i++) {
            clicks.add(() -> refund(paymentId, "100.00", newKey()));                 // 10 x 100 = 1000, but only 500 was paid
        }
        int refunded = 0;
        for (Future<RefundResponse> f : runAtOnce(clicks)) {
            try {
                f.get();
                refunded++;
            } catch (ExecutionException e) {
                assertThat(e.getCause()).isInstanceOf(BusinessRuleException.class);
            }
        }
        assertThat(refunded).isEqualTo(5);
        assertThat(walletOf(customer)).isEqualByComparingTo("1000.00");
        assertThat(pendingOf(shop)).isEqualByComparingTo("0.00");
        assertThat(ledgerService.checkHealth().healthy()).isTrue();
    }

    @Test
    void sameKeyTwentyTimesAtOnce_refundsOnce() throws Exception {
        Long paymentId = paidOrder(customer, "500.00");
        String key = newKey();
        List<Callable<RefundResponse>> clicks = new ArrayList<>();
        for (int i = 0; i < 20; i++) {
            clicks.add(() -> refund(paymentId, "100.00", key));
        }
        Set<RefundResponse> answers = new HashSet<>();
        for (Future<RefundResponse> f : runAtOnce(clicks)) {
            answers.add(f.get());
        }
        assertThat(answers).hasSize(1);
        assertThat(walletOf(customer)).isEqualByComparingTo("600.00");               // 500 left + 100 back
    }

    @Test
    void hundredTinyRefunds_returnExactlyTheWholeFee() {
        Long paymentId = paidOrder(customer, "1.00");                                // fee 0.02
        for (int i = 0; i < 100; i++) {
            refund(paymentId, "0.01", newKey());
        }
        assertThat(statusOf(paymentId)).isEqualTo(PaymentStatus.REFUNDED);
        assertThat(walletOf(customer)).isEqualByComparingTo("1000.00");
        assertThat(pendingOf(shop)).isEqualByComparingTo("0.00");                    // no paisa left over
        assertThat(platformFees()).isEqualByComparingTo(feesBefore);
    }

    @Test
    void refundsWork_whileTheShopIsBusy() throws Exception {
        List<Long> oldPayments = new ArrayList<>();
        for (int i = 0; i < 10; i++) {
            oldPayments.add(paidOrder(newCustomer("100.00"), "100.00"));
        }
        List<Callable<Object>> jobs = new ArrayList<>();
        for (int i = 0; i < 40; i++) {                                               // 40 customers pay...
            UserResponse c = newCustomer("100.00");
            Long orderId = newOrder("100.00");
            jobs.add(() -> paymentService.pay(c.id(), orderId, newKey(), new PayOrderRequest(PIN)));
        }
        for (Long paymentId : oldPayments) {                                         // ...while 10 get a refund
            jobs.add(() -> refund(paymentId, "100.00", newKey()));
        }
        for (Future<Object> f : runAtOnce(jobs)) {
            f.get();                                                                 // throws if one was refused as "busy"
        }
        assertThat(pendingOf(shop)).isEqualByComparingTo("3920.00");                 // 40 x 98.00
        assertThat(ledgerService.checkHealth().healthy()).isTrue();
    }

    @Test
    void notEnoughPendingMoney_changesNothing() {
        Long paymentId = paidOrder(customer, "500.00");
        payOut(shop, "490.00");                                                      // the merchant already got the money

        assertThatThrownBy(() -> refund(paymentId, "500.00", newKey()))
                .isInstanceOf(InsufficientBalanceException.class);
        assertThat(statusOf(paymentId)).isEqualTo(PaymentStatus.SUCCESS);            // rolled back
        assertThat(walletOf(customer)).isEqualByComparingTo("500.00");
        assertThat(ledgerService.checkHealth().healthy()).isTrue();
    }

    @Test
    void onlyMyOwnSuccessfulPayments_canBeRefunded() {
        Long paymentId = paidOrder(customer, "500.00");
        UserResponse otherShop = newShop();
        assertThatThrownBy(() -> refundService.refund(otherShop.id(), paymentId, newKey(), request("100.00")))
                .isInstanceOf(ResourceNotFoundException.class);

        Long orderId = newOrder("500.00");
        assertThatThrownBy(() -> paymentService.pay(customer.id(), orderId, newKey(), new PayOrderRequest("9999")))
                .isInstanceOf(InvalidPinException.class);
        Long failedPaymentId = paymentService.listForMerchant(shop.id(), 0, 1).content().get(0).id();
        assertThatThrownBy(() -> refund(failedPaymentId, "100.00", newKey()))
                .isInstanceOf(BusinessRuleException.class).hasMessage("Only a successful payment can be refunded");
    }

    // ---------- helpers ----------

    // Starts all jobs at the same moment and waits until they are finished
    private static <T> List<Future<T>> runAtOnce(List<Callable<T>> jobs) throws InterruptedException {
        ExecutorService pool = Executors.newFixedThreadPool(jobs.size());
        CountDownLatch startGate = new CountDownLatch(1);
        List<Future<T>> results = new ArrayList<>();
        for (Callable<T> job : jobs) {
            results.add(pool.submit(() -> {
                startGate.await();
                return job.call();
            }));
        }
        startGate.countDown();
        pool.shutdown();
        assertThat(pool.awaitTermination(1, TimeUnit.MINUTES)).isTrue();
        return results;
    }

    private RefundResponse refund(Long paymentId, String amount, String key) {
        return refundService.refund(shop.id(), paymentId, key, request(amount));
    }

    private static RefundRequest request(String amount) {
        return new RefundRequest(new BigDecimal(amount), "Test refund");
    }

    private Long newOrder(String amount) {
        return orderService.create(shop.id(), new CreateOrderRequest(new BigDecimal(amount), null)).id();
    }

    private Long paidOrder(UserResponse who, String amount) {
        PaymentResponse payment = paymentService.pay(who.id(), newOrder(amount), newKey(), new PayOrderRequest(PIN));
        return payment.id();
    }

    // Like the daily settlement (Phase 10): pending -> PAYOUT_CLEARING
    private void payOut(UserResponse merchant, String amount) {
        BigDecimal money = new BigDecimal(amount);
        moneyTransactionRunner.run(() -> {
            Account pending = accountRepository.findByUserIdAndType(merchant.id(), AccountType.MERCHANT_PENDING).orElseThrow();
            Account payout = accountService.getSystemAccount(SystemAccount.PAYOUT_CLEARING);
            return ledgerService.post(TransactionType.SETTLEMENT, money,
                    List.of(Posting.debit(pending, money), Posting.credit(payout, money)));
        });
    }

    private PaymentStatus statusOf(Long paymentId) {
        return paymentService.get(shop.id(), paymentId).status();
    }

    private BigDecimal walletOf(UserResponse user) {
        return accountService.getBalance(user.id()).balance();
    }

    private BigDecimal pendingOf(UserResponse merchant) {
        return accountRepository.findByUserIdAndType(merchant.id(), AccountType.MERCHANT_PENDING)
                .orElseThrow().getBalance();
    }

    private BigDecimal platformFees() {
        return accountService.getSystemAccount(SystemAccount.PLATFORM_FEES).getBalance();
    }

    private static String newKey() {
        return UUID.randomUUID().toString();
    }

    private UserResponse newShop() {
        UserResponse user = newUser("MERCHANT");
        merchantService.onboard(user.id(), new OnboardMerchantRequest("Test Shop"));
        return user;
    }

    private UserResponse newCustomer(String balance) {
        UserResponse user = newUser("CUSTOMER");
        pinService.setPin(user.id(), new SetPinRequest(PIN, null));
        walletService.topUp(user.id(), new BigDecimal(balance));
        return user;
    }

    private UserResponse newUser(String role) {
        String name = "ref" + UUID.randomUUID().toString().substring(0, 8);
        return authService.register(new RegisterRequest(name, name + "@refund.test", "Test@1234", role));
    }
}