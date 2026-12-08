package com.ledgerpay.service;

import com.ledgerpay.dto.PageResponse;
import com.ledgerpay.dto.RefundRequest;
import com.ledgerpay.dto.RefundResponse;
import com.ledgerpay.entity.Account;
import com.ledgerpay.entity.LedgerTransaction;
import com.ledgerpay.entity.Merchant;
import com.ledgerpay.entity.Payment;
import com.ledgerpay.entity.Refund;
import com.ledgerpay.entity.SystemAccount;
import com.ledgerpay.entity.TransactionType;
import com.ledgerpay.exception.BusinessRuleException;
import com.ledgerpay.exception.ResourceNotFoundException;
import com.ledgerpay.ledger.LedgerService;
import com.ledgerpay.ledger.Posting;
import com.ledgerpay.repository.PaymentRepository;
import com.ledgerpay.repository.RefundRepository;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

@Service
public class RefundService {

    private static final Logger log = LoggerFactory.getLogger(RefundService.class);
    private static final int MAX_PAGE_SIZE = 100;

    private final RefundRepository refundRepository;
    private final PaymentRepository paymentRepository;
    private final MerchantService merchantService;
    private final AccountService accountService;
    private final IdempotencyService idempotencyService;
    private final LedgerService ledgerService;

    public RefundService(RefundRepository refundRepository, PaymentRepository paymentRepository,
                         MerchantService merchantService, AccountService accountService,
                         IdempotencyService idempotencyService, LedgerService ledgerService) {
        this.refundRepository = refundRepository;
        this.paymentRepository = paymentRepository;
        this.merchantService = merchantService;
        this.accountService = accountService;
        this.idempotencyService = idempotencyService;
        this.ledgerService = ledgerService;
    }

    public RefundResponse refund(Long merchantUserId, Long paymentId, String idempotencyKey, RefundRequest request) {
        BigDecimal amount = request.amount().setScale(2, RoundingMode.UNNECESSARY);
        String requestHash = IdempotencyService.hash("REFUND", paymentId.toString(), amount.toPlainString());

        // 1. Same key as before? Return the saved answer
        Optional<RefundResponse> saved = idempotencyService.findSavedResponse(
                merchantUserId, idempotencyKey, requestHash, RefundResponse.class);
        if (saved.isPresent()) {
            return saved.get();
        }

        // 2. Only the merchant who received this payment (others get 404)
        paymentRepository.findByIdWithDetails(paymentId)
                .filter(p -> p.getOrder().getMerchant().getUser().getId().equals(merchantUserId))
                .orElseThrow(() -> notFound(paymentId));

        // 3. Payment + money + refund + key: all saved, or nothing
        return idempotencyService.runOnce(merchantUserId, idempotencyKey, requestHash, RefundResponse.class,
                () -> moveMoneyBack(paymentId, amount, request.reason(), idempotencyKey));
    }

    // Example: refund 200.00 of 500.00 (fee was 10.00):
    // merchant pending -196.00, PLATFORM_FEES -4.00, customer +200.00
    private RefundResponse moveMoneyBack(Long paymentId, BigDecimal amount, String reason, String idempotencyKey) {
        // Two refunds at the same moment: the second one waits here, then is checked against the NEW total
        boolean allowed = paymentRepository.addRefund(paymentId, amount, Instant.now()) == 1;

        Payment payment = paymentRepository.findByIdWithDetails(paymentId).orElseThrow(() -> notFound(paymentId));
        if (!allowed) {
            throw cannotRefund(payment);
        }
        BigDecimal feeReturned = feeShare(payment, amount);
        BigDecimal fromMerchant = amount.subtract(feeReturned);

        Merchant merchant = payment.getOrder().getMerchant();
        Account fees = accountService.getSystemAccount(SystemAccount.PLATFORM_FEES);
        Account wallet = accountService.getWallet(payment.getCustomer().getId());

        List<Posting> postings = new ArrayList<>();
        if (fromMerchant.signum() > 0) {                                 // a tiny refund can round one part to 0.00
            postings.add(Posting.debit(merchant.getPendingAccount(), fromMerchant));   // 422 if not enough money
        }
        if (feeReturned.signum() > 0) {
            postings.add(Posting.debit(fees, feeReturned));
        }
        postings.add(Posting.credit(wallet, amount));
        LedgerTransaction tx = ledgerService.post(TransactionType.REFUND, amount, postings, idempotencyKey);

        Refund refund = refundRepository.save(new Refund(payment, tx, amount, feeReturned, reason));
        log.info("Refund done: refundId={} paymentId={} merchantId={} amount={} feeReturned={}",
                refund.getId(), paymentId, merchant.getId(), amount, feeReturned);
        return RefundResponse.from(refund);
    }

    // The fee for ALL refunds so far, minus the fee for the refunds before this one.
    // So after a full refund exactly the whole fee is back, however many small refunds there were.
    private static BigDecimal feeShare(Payment payment, BigDecimal amount) {
        BigDecimal refundedNow = payment.getRefundedAmount();            // already includes this refund
        BigDecimal refundedBefore = refundedNow.subtract(amount);
        return feeFor(payment, refundedNow).subtract(feeFor(payment, refundedBefore));
    }

    private static BigDecimal feeFor(Payment payment, BigDecimal refunded) {
        return payment.getFee().multiply(refunded).divide(payment.getAmount(), 2, RoundingMode.HALF_UP);
    }

    // My refunds, newest first
    @Transactional(readOnly = true)
    public PageResponse<RefundResponse> listForMerchant(Long userId, int page, int size) {
        Merchant merchant = merchantService.getByUserId(userId);
        int safePage = Math.max(page, 0);
        int safeSize = Math.min(Math.max(size, 1), MAX_PAGE_SIZE);
        return PageResponse.from(refundRepository.findByMerchantId(merchant.getId(),
                        PageRequest.of(safePage, safeSize, Sort.by(Sort.Direction.DESC, "id")))
                .map(RefundResponse::from));
    }

    private static BusinessRuleException cannotRefund(Payment payment) {
        return new BusinessRuleException(switch (payment.getStatus()) {
            case SUCCESS, PARTIALLY_REFUNDED -> "You can refund at most "
                    + payment.getAmount().subtract(payment.getRefundedAmount());
            case REFUNDED -> "This payment is already fully refunded";
            case CREATED, FAILED -> "Only a successful payment can be refunded";
        });
    }

    private static ResourceNotFoundException notFound(Long paymentId) {
        return new ResourceNotFoundException("Payment " + paymentId + " not found");
    }
}