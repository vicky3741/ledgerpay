package com.ledgerpay.controller;

import com.ledgerpay.dto.PingResponse;
import com.ledgerpay.service.PingService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1")
@Tag(name = "Health", description = "Check that the API is running")
public class PingController {

    private final PingService pingService;

    public PingController(PingService pingService) {   // Spring injects it here
        this.pingService = pingService;
    }

    @Operation(summary = "Ping the API")
    @GetMapping("/ping")
    public PingResponse ping() {
        return pingService.ping();                     // the waiter asks the chef
    }
}