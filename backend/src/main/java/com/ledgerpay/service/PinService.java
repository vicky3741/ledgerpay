package com.ledgerpay.service;

import com.ledgerpay.dto.SetPinRequest;
import com.ledgerpay.entity.User;
import com.ledgerpay.exception.InvalidPinException;
import com.ledgerpay.exception.ResourceNotFoundException;
import com.ledgerpay.repository.UserRepository;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class PinService {

    private static final Logger log = LoggerFactory.getLogger(PinService.class);

    private final UserRepository userRepository;
    private final PasswordEncoder passwordEncoder;

    public PinService(UserRepository userRepository, PasswordEncoder passwordEncoder) {
        this.userRepository = userRepository;
        this.passwordEncoder = passwordEncoder;
    }

    // Set the PIN the first time, or change it (then the current PIN is required)
    @Transactional
    public void setPin(Long userId, SetPinRequest request) {
        User user = userRepository.findById(userId)
                .orElseThrow(() -> new ResourceNotFoundException("User " + userId + " not found"));

        boolean changing = user.getPinHash() != null;
        if (changing && (request.currentPin() == null
                || !passwordEncoder.matches(request.currentPin(), user.getPinHash()))) {
            throw new InvalidPinException("Current UPI PIN is wrong");
        }

        user.setPinHash(passwordEncoder.encode(request.pin()));      // BCrypt; dirty checking saves it
        log.info("UPI PIN {} for userId={}", changing ? "changed" : "set", userId);   // never log the PIN
    }

    // Used by transfers now, and by payments in Phase 6
    public void verify(User user, String pin) {
        if (user.getPinHash() == null) {
            throw new InvalidPinException("Set your UPI PIN first (POST /api/v1/wallet/pin)");
        }
        if (!passwordEncoder.matches(pin, user.getPinHash())) {
            log.warn("Wrong UPI PIN for userId={}", user.getId());
            throw new InvalidPinException("Wrong UPI PIN");
        }
    }
}