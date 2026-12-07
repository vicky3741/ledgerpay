package com.ledgerpay.service;

import com.ledgerpay.entity.IdempotencyRecord;
import com.ledgerpay.exception.DuplicateRequestException;
import com.ledgerpay.exception.InvalidIdempotencyKeyException;
import com.ledgerpay.ledger.MoneyTransactionRunner;
import com.ledgerpay.repository.IdempotencyRecordRepository;
import com.ledgerpay.repository.UserRepository;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import tools.jackson.databind.json.JsonMapper;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.HexFormat;
import java.util.Optional;
import java.util.function.Supplier;
import java.util.regex.Pattern;

// Same Idempotency-Key twice = the work is done ONCE, and both requests get the same answer.
// Used by transfers now, and by order payments in Phase 6.
@Service
public class IdempotencyService {

    private static final Logger log = LoggerFactory.getLogger(IdempotencyService.class);
    private static final Pattern VALID_KEY = Pattern.compile("[A-Za-z0-9_-]{8,100}");

    private final IdempotencyRecordRepository recordRepository;
    private final UserRepository userRepository;
    private final MoneyTransactionRunner moneyTransactionRunner;
    private final JsonMapper jsonMapper;

    public IdempotencyService(IdempotencyRecordRepository recordRepository, UserRepository userRepository,
                              MoneyTransactionRunner moneyTransactionRunner, JsonMapper jsonMapper) {
        this.recordRepository = recordRepository;
        this.userRepository = userRepository;
        this.moneyTransactionRunner = moneyTransactionRunner;
        this.jsonMapper = jsonMapper;
    }

    // Seen this key before? Same request -> the saved answer. Different request -> 409.
    public <T> Optional<T> findSavedResponse(Long userId, String key, String requestHash, Class<T> type) {
        if (!VALID_KEY.matcher(key).matches()) {
            throw new InvalidIdempotencyKeyException();
        }
        Optional<IdempotencyRecord> saved = recordRepository.findByUserIdAndIdemKey(userId, key);
        if (saved.isEmpty()) {
            return Optional.empty();
        }
        if (!saved.get().getRequestHash().equals(requestHash)) {
            throw new DuplicateRequestException("This Idempotency-Key was already used for a different request");
        }
        log.info("Idempotency-Key seen before: returning the saved response, no money moved");
        return Optional.of(jsonMapper.readValue(saved.get().getResponseBody(), type));
    }

    // Runs the work and saves the key in ONE transaction: both are saved, or neither.
    // So if the work fails (e.g. low balance), the key stays free and can be used again.
    public <T> T runOnce(Long userId, String key, String requestHash, Class<T> type, Supplier<T> work) {
        try {
            return moneyTransactionRunner.run(() -> {
                // INSERT the key first. A second request with the same key WAITS here for the first one.
                IdempotencyRecord record = recordRepository.save(
                        new IdempotencyRecord(userRepository.getReferenceById(userId), key, requestHash));
                T response = work.get();
                record.saveResponse(HttpStatus.CREATED.value(), jsonMapper.writeValueAsString(response));
                return response;
            });
        } catch (DataIntegrityViolationException e) {
            // UNIQUE (user_id, idem_key) said no: the other request finished first -> give its answer
            return findSavedResponse(userId, key, requestHash, type).orElseThrow(() -> e);
        }
    }

    // A fingerprint of the request. NEVER put the PIN in here: there are only 10,000 4-digit PINs,
    // so anyone who can read the table could guess it from the hash.
    public static String hash(String... parts) {
        try {
            byte[] hash = MessageDigest.getInstance("SHA-256")
                    .digest(String.join("\n", parts).getBytes(StandardCharsets.UTF_8));
            return HexFormat.of().formatHex(hash);                       // 64 hex characters
        } catch (NoSuchAlgorithmException e) {
            throw new IllegalStateException("SHA-256 not available", e); // never happens on Java 17
        }
    }
}
