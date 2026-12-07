package com.ledgerpay.service;

import com.ledgerpay.dto.CreateOrderRequest;
import com.ledgerpay.dto.OrderResponse;
import com.ledgerpay.entity.Merchant;
import com.ledgerpay.entity.PaymentOrder;
import com.ledgerpay.entity.Role;
import com.ledgerpay.exception.ResourceNotFoundException;
import com.ledgerpay.repository.PaymentOrderRepository;
import com.ledgerpay.security.AuthUser;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.Duration;
import java.time.Instant;

@Service
public class OrderService {

    private static final Logger log = LoggerFactory.getLogger(OrderService.class);
    private static final Duration TIME_TO_PAY = Duration.ofMinutes(15);

    private final PaymentOrderRepository orderRepository;
    private final MerchantService merchantService;

    public OrderService(PaymentOrderRepository orderRepository, MerchantService merchantService) {
        this.orderRepository = orderRepository;
        this.merchantService = merchantService;
    }

    @Transactional
    public OrderResponse create(Long userId, CreateOrderRequest request) {
        Merchant merchant = merchantService.getByUserId(userId);                 // 422 if not onboarded
        BigDecimal amount = request.amount().setScale(2, RoundingMode.UNNECESSARY);

        PaymentOrder order = orderRepository.save(new PaymentOrder(
                merchant, amount, request.receipt(), Instant.now().plus(TIME_TO_PAY)));

        log.info("Order created: orderId={} merchantId={} amount={}", order.getId(), merchant.getId(), amount);
        return OrderResponse.from(order);
    }

    // A customer can open any order (they need it to pay). A merchant sees only their own orders.
    @Transactional(readOnly = true)
    public OrderResponse get(AuthUser me, Long orderId) {
        PaymentOrder order = orderRepository.findByIdWithMerchant(orderId)
                .filter(o -> me.role() != Role.MERCHANT || o.getMerchant().getUser().getId().equals(me.id()))
                .orElseThrow(() -> new ResourceNotFoundException("Order " + orderId + " not found"));
        return OrderResponse.from(order);
    }
}
