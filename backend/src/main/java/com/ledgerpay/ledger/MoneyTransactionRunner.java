package com.ledgerpay.ledger;

import com.ledgerpay.exception.AccountBusyException;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.dao.ConcurrencyFailureException;
import org.springframework.stereotype.Component;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.TransactionDefinition;
import org.springframework.transaction.support.TransactionTemplate;

import java.util.concurrent.ThreadLocalRandom;
import java.util.function.Supplier;

// Runs money work in a DB transaction. If another payment changed the same account
// at the same time, it rolls back and tries again with fresh data.
@Component
public class MoneyTransactionRunner {

    private static final Logger log = LoggerFactory.getLogger(MoneyTransactionRunner.class);
    private static final int MAX_RETRIES = 3;                    // 1 first try + 3 retries

    private final TransactionTemplate newTransaction;

    public MoneyTransactionRunner(PlatformTransactionManager transactionManager) {
        this.newTransaction = new TransactionTemplate(transactionManager);
        // Every try gets a brand-new transaction, so it reads the NEW balance and version
        this.newTransaction.setPropagationBehavior(TransactionDefinition.PROPAGATION_REQUIRES_NEW);
    }

    public <T> T run(Supplier<T> work) {
        for (int retry = 0; ; retry++) {
            try {
                return newTransaction.execute(status -> work.get());     // commit happens in here
            } catch (ConcurrencyFailureException e) {                    // version conflict or deadlock
                if (retry == MAX_RETRIES) {
                    log.warn("Account still busy after {} retries, giving up", MAX_RETRIES);
                    throw new AccountBusyException();
                }
                log.debug("{} -> retry {} of {}", e.getClass().getSimpleName(), retry + 1, MAX_RETRIES);
                waitBeforeRetry(retry + 1);
            }
        }
    }

    // A short RANDOM wait, a bit longer each time, so the threads don't all collide again
    private static void waitBeforeRetry(int retry) {
        try {
            Thread.sleep(ThreadLocalRandom.current().nextLong(10, 50L * retry + 1));
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();                          // the app is shutting down
            throw new AccountBusyException();
        }
    }
}
