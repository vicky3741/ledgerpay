package com.ledgerpay.config;

import io.swagger.v3.oas.models.OpenAPI;
import io.swagger.v3.oas.models.info.Info;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

@Configuration
public class OpenApiConfig {

    @Bean
    public OpenAPI ledgerPayOpenAPI() {
        return new OpenAPI()
                .info(new Info()
                        .title("LedgerPay API")
                        .version("v1")
                        .description("Razorpay-like payment and settlement platform (simulated money)"));
    }
}