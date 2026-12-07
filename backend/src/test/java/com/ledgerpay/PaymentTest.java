package com.ledgerpay;

import com.ledgerpay.dto.CreateOrderRequest;
import com.ledgerpay.dto.MerchantPaymentResponse;
import com.ledgerpay.dto.OnboardMerchantRequest;
import com.ledgerpay.dto.PayOrderRequest;
import com.ledgerpay.dto.PaymentResponse;
import com.ledgerpay.dto.RegisterRequest;
import com.ledgerpay.dto.SetPinRequest;
import com.ledgerpay.dto.UserResponse;
import com.ledgerpay.entity.AccountType;
import com.ledgerpay.entity.OrderStatus;
import com.ledgerpay.entity.PaymentOrder;
import com.ledgerpay.entity.PaymentStatus;
import com.ledgerpay.entity.Role;
import com.ledgerpay.entity.SystemAccount;
import com.ledgerpay.exception.BusinessRuleException;
import com.ledgerpay.exception.InsufficientBalanceException;
import com.ledgerpay.exception.InvalidPinException;
import com.ledgerpay.exception.ResourceNotFoundException;
import com.ledgerpay.ledger.LedgerService;
import com.ledgerpay.repository.AccountRepository;
import com.ledgerpay.repository.MerchantRepository;
import com.ledgerpay.repository.PaymentOrderRepository;
import com.ledgerpay.security.AuthUser;
import com.ledgerpay.service.AccountService;
import com.ledgerpay.service.AuthService;
import com.ledgerpay.service.MerchantService;
import com.ledgerpay.service.OrderService;
import com.ledgerpay.service.PaymentService;
import com.ledgerpay.service.PinService;
import com.ledgerpay.service.WalletService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.ActiveProfiles;

import java.math.BigDecimal;
import java.time.Instant;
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
class PaymentTest {

    private static final String PIN = "1234";

    @Autowired private AuthService authService;
    @Autowired private PinService pinService;
    @Autowired private WalletService walletService;
    @Autowired private AccountService accountService;
    @Autowired private MerchantService merchantService;
    @Autowired private OrderService orderService;
    @Autowired private PaymentService paymentService;
    @Autowired private LedgerService ledgerService;
    @Autowired private AccountRepository accountRepository;
    @Autowired private MerchantRepository merchantRepository;
    @Autowired private PaymentOrderRepository orderRepository;

    private UserResponse shop;
    private UserResponse customer;                       // starts with 1000.00

    @BeforeEach
    void setUp() {
        shop = newUser("MERCHANT");
        merchantService.onboard(shop.id(), new OnboardMerchantRequest("Test Shop"));
        customer = newCustomer("1000.00");
    }

    @Test
    void payment_splitsTheFee_andMarksTheOrderPaid() {
        BigDecimal feesBefore = platformFees();
        Long orderId = newOrder("500.00");

        PaymentResponse payment = pay(customer, orderId, newKey());

        assertThat(payment.status()).isEqualTo(PaymentStatus.SUCCESS);
        assertThat(walletOf(customer)).isEqualByComparingTo("500.00");
        assertThat(pendingOf(shop)).isEqualByComparingTo("490.00");                  // 500 - 2%
        assertThat(platformFees().subtract(feesBefore)).isEqualByComparingTo("10.00");
        assertThat(statusOf(orderId)).isEqualTo(OrderStatus.PAID);
        assertThat(ledgerService.checkHealth().healthy()).isTrue();
        // The customer's history shows the shop, not PLATFORM_FEES
        assertThat(walletService.history(customer.id(), 0, 1).content().get(0).counterparty())
                .isEqualTo(shop.upiId());
    }

    @Test
    void feeIsRounded_andNoPaisaIsLost() {
        BigDecimal feesBefore = platformFees();
        pay(customer, newOrder("499.99"), newKey());                                 // 2% = 9.9998 -> 10.00

        assertThat(platformFees().subtract(feesBefore)).isEqualByComparingTo("10.00");
        assertThat(pendingOf(shop)).isEqualByComparingTo("489.99");
    }

    @Test
    void twentyCustomersPayTheSameOrderAtOnce_onlyOneSucceeds() throws Exception {
        List<UserResponse> customers = new ArrayList<>();
        for (int i = 0; i < 20; i++) {
            customers.add(newCustomer("500.00"));
        }
        Long orderId = newOrder("500.00");

        List<Callable<PaymentResponse>> clicks = new ArrayList<>();
        for (UserResponse c : customers) {
            clicks.add(() -> pay(c, orderId, newKey()));
        }
        int paid = 0;
        for (Future<PaymentResponse> f : runAtOnce(clicks)) {
            try {
                f.get();
                paid++;
            } catch (ExecutionException e) {
                assertThat(e.getCause()).isInstanceOf(BusinessRuleException.class)
                        .hasMessage("This order is already paid");
            }
        }
        assertThat(paid).isEqualTo(1);
        assertThat(pendingOf(shop)).isEqualByComparingTo("490.00");                  // the shop got paid once
        assertThat(ledgerService.checkHealth().healthy()).isTrue();
    }

    @Test
    void sameKeyTwentyTimesAtOnce_allGetTheSameAnswer() throws Exception {
        Long orderId = newOrder("500.00");
        String key = newKey();
        List<Callable<PaymentResponse>> clicks = new ArrayList<>();
        for (int i = 0; i < 20; i++) {
            clicks.add(() -> pay(customer, orderId, key));
        }
        Set<PaymentResponse> answers = new HashSet<>();
        for (Future<PaymentResponse> f : runAtOnce(clicks)) {
            answers.add(f.get());                                                    // throws if one failed
        }
        assertThat(answers).hasSize(1);
        assertThat(walletOf(customer)).isEqualByComparingTo("500.00");
    }

    @Test
    void popularShop_fiftyCustomersPayAtOnce_allSucceed() throws Exception {
        List<Callable<PaymentResponse>> clicks = new ArrayList<>();
        for (int i = 0; i < 50; i++) {
            UserResponse c = newCustomer("100.00");
            Long orderId = newOrder("100.00");
            clicks.add(() -> pay(c, orderId, newKey()));
        }
        for (Future<PaymentResponse> f : runAtOnce(clicks)) {
            assertThat(f.get().status()).isEqualTo(PaymentStatus.SUCCESS);           // nobody is refused as "busy"
        }
        assertThat(pendingOf(shop)).isEqualByComparingTo("4900.00");                 // 50 x 98.00
        assertThat(ledgerService.checkHealth().healthy()).isTrue();
    }

    @Test
    void failedTries_areSaved_andTheOrderCanStillBePaid() {
        Long orderId = newOrder("500.00");
        UserResponse poor = newCustomer("10.00");

        assertThatThrownBy(() -> paymentService.pay(customer.id(), orderId, newKey(), new PayOrderRequest("9999")))
                .isInstanceOf(InvalidPinException.class);
        assertThatThrownBy(() -> pay(poor, orderId, newKey())).isInstanceOf(InsufficientBalanceException.class);
        assertThat(statusOf(orderId)).isEqualTo(OrderStatus.CREATED);

        pay(customer, orderId, newKey());
        List<MerchantPaymentResponse> all = paymentService.listForMerchant(shop.id(), 0, 10).content();
        assertThat(all).extracting(MerchantPaymentResponse::status)                  // newest first
                .containsExactly(PaymentStatus.SUCCESS, PaymentStatus.FAILED, PaymentStatus.FAILED);
        assertThat(walletOf(poor)).isEqualByComparingTo("10.00");
    }

    @Test
    void expiredOrder_cannotBePaid() {
        PaymentOrder old = orderRepository.save(new PaymentOrder(
                merchantRepository.findByUserId(shop.id()).orElseThrow(),
                new BigDecimal("500.00"), null, Instant.now().minusSeconds(1)));

        assertThatThrownBy(() -> pay(customer, old.getId(), newKey()))
                .isInstanceOf(BusinessRuleException.class).hasMessage("This order has expired");
        assertThat(walletOf(customer)).isEqualByComparingTo("1000.00");
    }

    @Test
    void onlyTheCustomerAndTheShop_canSeeThePayment() {
        PaymentResponse payment = pay(customer, newOrder("500.00"), newKey());

        assertThat(paymentService.get(customer.id(), payment.id()).status()).isEqualTo(PaymentStatus.SUCCESS);
        assertThat(paymentService.get(shop.id(), payment.id()).status()).isEqualTo(PaymentStatus.SUCCESS);
        UserResponse stranger = newUser("CUSTOMER");
        assertThatThrownBy(() -> paymentService.get(stranger.id(), payment.id()))
                .isInstanceOf(ResourceNotFoundException.class);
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

    private PaymentResponse pay(UserResponse who, Long orderId, String key) {
        return paymentService.pay(who.id(), orderId, key, new PayOrderRequest(PIN));
    }

    private Long newOrder(String amount) {
        return orderService.create(shop.id(), new CreateOrderRequest(new BigDecimal(amount), null)).id();
    }

    private OrderStatus statusOf(Long orderId) {
        return orderService.get(new AuthUser(customer.id(), Role.CUSTOMER), orderId).status();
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

    private UserResponse newCustomer(String balance) {
        UserResponse user = newUser("CUSTOMER");
        pinService.setPin(user.id(), new SetPinRequest(PIN, null));
        walletService.topUp(user.id(), new BigDecimal(balance));
        return user;
    }

    private UserResponse newUser(String role) {
        String name = "pay" + UUID.randomUUID().toString().substring(0, 8);
        return authService.register(new RegisterRequest(name, name + "@pay.test", "Test@1234", role));
    }
}
