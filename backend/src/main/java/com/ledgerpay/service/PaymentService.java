package com.ledgerpay.service;

import com.ledgerpay.dto.MerchantPaymentResponse;
import com.ledgerpay.dto.PageResponse;
import com.ledgerpay.dto.PayOrderRequest;
import com.ledgerpay.dto.PaymentResponse;
import com.ledgerpay.entity.Account;
import com.ledgerpay.entity.LedgerTransaction;
import com.ledgerpay.entity.Merchant;
import com.ledgerpay.entity.OrderStatus;
import com.ledgerpay.entity.Payment;
import com.ledgerpay.entity.PaymentOrder;
import com.ledgerpay.entity.SystemAccount;
import com.ledgerpay.entity.TransactionType;
import com.ledgerpay.entity.User;
import com.ledgerpay.entity.UserStatus;
import com.ledgerpay.exception.BusinessRuleException;
import com.ledgerpay.exception.InsufficientBalanceException;
import com.ledgerpay.exception.InvalidPinException;
import com.ledgerpay.exception.ResourceNotFoundException;
import com.ledgerpay.ledger.LedgerService;
import com.ledgerpay.ledger.Posting;
import com.ledgerpay.repository.PaymentOrderRepository;
import com.ledgerpay.repository.PaymentRepository;
import com.ledgerpay.repository.UserRepository;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.Instant;
import java.util.List;
import java.util.Optional;

@Service
public class PaymentService {

    private static final Logger log = LoggerFactory.getLogger(PaymentService.class);
    private static final int MAX_PAGE_SIZE = 100;
    private static final BigDecimal HUNDRED = new BigDecimal("100");

    private final PaymentRepository paymentRepository;
    private final PaymentOrderRepository orderRepository;
    private final UserRepository userRepository;
    private final MerchantService merchantService;
    private final AccountService accountService;
    private final PinService pinService;
    private final IdempotencyService idempotencyService;
    private final LedgerService ledgerService;

    public PaymentService(PaymentRepository paymentRepository, PaymentOrderRepository orderRepository,
                          UserRepository userRepository, MerchantService merchantService,
                          AccountService accountService, PinService pinService,
                          IdempotencyService idempotencyService, LedgerService ledgerService) {
        this.paymentRepository = paymentRepository;
        this.orderRepository = orderRepository;
        this.userRepository = userRepository;
        this.merchantService = merchantService;
        this.accountService = accountService;
        this.pinService = pinService;
        this.idempotencyService = idempotencyService;
        this.ledgerService = ledgerService;
    }

    // Same 3 steps as a transfer: saved answer? -> PIN -> move money + save key in ONE transaction
    public PaymentResponse pay(Long customerId, Long orderId, String idempotencyKey, PayOrderRequest request) {
        String requestHash = IdempotencyService.hash("PAYMENT", orderId.toString());                 // no PIN!

        // 1. Same key as before? Return the saved answer
        Optional<PaymentResponse> saved = idempotencyService.findSavedResponse(
                customerId, idempotencyKey, requestHash, PaymentResponse.class);
        if (saved.isPresent()) {
            return saved.get();
        }

        PaymentOrder order = orderRepository.findByIdWithMerchant(orderId)
                .orElseThrow(() -> new ResourceNotFoundException("Order " + orderId + " not found"));
        if (order.getStatus() != OrderStatus.CREATED) {
            // Maybe MY first click paid it one moment ago: look for its answer again before saying no
            return idempotencyService.findSavedResponse(customerId, idempotencyKey, requestHash, PaymentResponse.class)
                    .orElseThrow(() -> cannotPay(order.getStatus()));
        }
        User customer = userRepository.findById(customerId)
                .orElseThrow(() -> new ResourceNotFoundException("User " + customerId + " not found"));

        try {
            // 2. PIN
            pinService.verify(customer, request.pin());
            // 3. Money + order + payment + key: all saved, or nothing
            return idempotencyService.runOnce(customerId, idempotencyKey, requestHash, PaymentResponse.class,
                    () -> moveMoney(customer, orderId, idempotencyKey));
        } catch (InvalidPinException | InsufficientBalanceException e) {
            // The money part is rolled back, so save the failed try separately. The order can still be paid.
            paymentRepository.save(Payment.failed(order, customer));
            log.info("Payment failed: orderId={} customerId={} reason={}", orderId, customerId, e.getCode());
            throw e;
        }
    }

    // Example 500.00: customer -500.00, merchant pending +490.00, PLATFORM_FEES +10.00
    private PaymentResponse moveMoney(User customer, Long orderId, String idempotencyKey) {
        // Only ONE request can change CREATED -> PAID. A second payer waits here, then gets 0 rows.
        boolean iAmFirst = orderRepository.markPaid(orderId, Instant.now()) == 1;

        PaymentOrder order = orderRepository.findByIdWithMerchant(orderId)
                .orElseThrow(() -> new ResourceNotFoundException("Order " + orderId + " not found"));
        if (!iAmFirst) {
            throw cannotPay(order.getStatus());
        }
        Merchant merchant = order.getMerchant();
        if (merchant.getUser().getStatus() == UserStatus.FROZEN) {
            throw new BusinessRuleException("This merchant can't accept payments right now");
        }

        BigDecimal amount = order.getAmount();
        BigDecimal fee = feeFor(amount, merchant.getFeePercent());
        Account wallet = accountService.getWallet(customer.getId());
        Account fees = accountService.getSystemAccount(SystemAccount.PLATFORM_FEES);

        LedgerTransaction tx = ledgerService.post(TransactionType.PAYMENT, amount, List.of(
                Posting.debit(wallet, amount),                                   // 422 if balance too low
                Posting.credit(merchant.getPendingAccount(), amount.subtract(fee)),
                Posting.credit(fees, fee)), idempotencyKey);

        Payment payment = paymentRepository.save(Payment.success(order, customer, tx, fee));
        log.info("Payment done: paymentId={} orderId={} customerId={} merchantId={} amount={} fee={}",
                payment.getId(), orderId, customer.getId(), merchant.getId(), amount, fee);
        return PaymentResponse.from(payment);
    }

    // 2% of 499.99 = 9.9998 -> 10.00. The merchant gets "amount - fee", so no paisa is ever lost.
    static BigDecimal feeFor(BigDecimal amount, BigDecimal feePercent) {
        return amount.multiply(feePercent).divide(HUNDRED, 2, RoundingMode.HALF_UP);
    }

    // Only the customer who paid, or the merchant who got paid (others get 404)
    @Transactional(readOnly = true)
    public PaymentResponse get(Long userId, Long paymentId) {
        return paymentRepository.findByIdWithDetails(paymentId)
                .filter(p -> p.getCustomer().getId().equals(userId)
                        || p.getOrder().getMerchant().getUser().getId().equals(userId))
                .map(PaymentResponse::from)
                .orElseThrow(() -> new ResourceNotFoundException("Payment " + paymentId + " not found"));
    }

    // The merchant's payments, newest first (failed tries too)
    @Transactional(readOnly = true)
    public PageResponse<MerchantPaymentResponse> listForMerchant(Long userId, int page, int size) {
        Merchant merchant = merchantService.getByUserId(userId);
        int safePage = Math.max(page, 0);
        int safeSize = Math.min(Math.max(size, 1), MAX_PAGE_SIZE);
        return PageResponse.from(paymentRepository.findByMerchantId(merchant.getId(),
                        PageRequest.of(safePage, safeSize, Sort.by(Sort.Direction.DESC, "id")))
                .map(MerchantPaymentResponse::from));
    }

    private static BusinessRuleException cannotPay(OrderStatus status) {
        return new BusinessRuleException(status == OrderStatus.PAID
                ? "This order is already paid" : "This order has expired");
    }
}
