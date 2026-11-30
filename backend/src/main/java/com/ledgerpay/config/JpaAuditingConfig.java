package com.ledgerpay.config;

import org.springframework.context.annotation.Configuration;
import org.springframework.data.jpa.repository.config.EnableJpaAuditing;

@Configuration
@EnableJpaAuditing                 // turns ON @CreatedDate / @LastModifiedDate
public class JpaAuditingConfig {
}