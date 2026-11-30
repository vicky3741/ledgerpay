package com.ledgerpay.service;

import com.ledgerpay.dto.PingResponse;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;

import java.time.Instant;

@Service
public class PingService {

    // one logger per class; the class name shows in every log line
    private static final Logger log = LoggerFactory.getLogger(PingService.class);

    public PingResponse ping() {
        log.debug("Building ping response");           // DEBUG: details (hidden by default)
        log.info("Ping received");                     // INFO: a normal event
        return new PingResponse("ok", "ledgerpay", Instant.now());
    }
}