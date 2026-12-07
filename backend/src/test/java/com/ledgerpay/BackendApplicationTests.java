package com.ledgerpay;

import org.junit.jupiter.api.Test;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.ActiveProfiles;

@SpringBootTest
@ActiveProfiles("test")          // never touch the real database
class BackendApplicationTests {

    @Test
    void contextLoads() {
        // passes if the whole app can start
    }
}
