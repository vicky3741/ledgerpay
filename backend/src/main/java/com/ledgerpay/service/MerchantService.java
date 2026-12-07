package com.ledgerpay.service;

import com.ledgerpay.dto.MerchantResponse;
import com.ledgerpay.dto.OnboardMerchantRequest;
import com.ledgerpay.entity.Account;
import com.ledgerpay.entity.Merchant;
import com.ledgerpay.entity.User;
import com.ledgerpay.exception.BusinessRuleException;
import com.ledgerpay.exception.DuplicateRequestException;
import com.ledgerpay.exception.ResourceNotFoundException;
import com.ledgerpay.repository.MerchantRepository;
import com.ledgerpay.repository.UserRepository;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class MerchantService {

    private static final Logger log = LoggerFactory.getLogger(MerchantService.class);

    private final MerchantRepository merchantRepository;
    private final UserRepository userRepository;
    private final AccountService accountService;

    public MerchantService(MerchantRepository merchantRepository, UserRepository userRepository,
                           AccountService accountService) {
        this.merchantRepository = merchantRepository;
        this.userRepository = userRepository;
        this.accountService = accountService;
    }

    // Business profile + pending account are created together, or neither
    @Transactional
    public MerchantResponse onboard(Long userId, OnboardMerchantRequest request) {
        if (merchantRepository.existsByUserId(userId)) {
            throw new DuplicateRequestException("You have already completed onboarding");
        }
        User user = userRepository.findById(userId)
                .orElseThrow(() -> new ResourceNotFoundException("User " + userId + " not found"));

        Account pending = accountService.createMerchantPending(user);
        Merchant merchant = merchantRepository.save(new Merchant(user, request.businessName().trim(), pending));

        log.info("Merchant onboarded: merchantId={} userId={}", merchant.getId(), userId);
        return MerchantResponse.from(merchant);
    }

    // Used by orders: a MERCHANT user must finish onboarding before selling
    @Transactional(readOnly = true)
    public Merchant getByUserId(Long userId) {
        return merchantRepository.findByUserId(userId)
                .orElseThrow(() -> new BusinessRuleException(
                        "Complete onboarding first (POST /api/v1/merchants/onboard)"));
    }
}
