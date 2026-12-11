package org.ias.infrastructure.rest;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.Callable;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import org.ias.support.AbstractApiTest;
import org.junit.jupiter.api.Test;

class ConcurrentTransfersApiTest extends AbstractApiTest {

    @Test
    void simultaneousTransfersNeverOverdrawTheAccount() throws Exception {
        // Each transfer debits 100400 (100000 + 400 GMF); a balance of 500000 covers exactly 4
        List<Integer> statuses = runConcurrently(30, () -> transfer("0012340190", "0098762290", 100_000)
                .andReturn().getResponse().getStatus());

        assertEquals(4, statuses.stream().filter(s -> s == 201).count());
        assertEquals(26, statuses.stream().filter(s -> s == 422).count());
        assertEquals(98_400, balanceOf("0012340190"));
        assertEquals(550_000, balanceOf("0098762290"));
    }

    @Test
    void simultaneousTransfersNeverExceedTheDailyLimit() throws Exception {
        // 3000000 / 400000 allows exactly 7 transfers
        List<Integer> statuses = runConcurrently(12, () -> transfer("0012345521", "0012340190", 400_000)
                .andReturn().getResponse().getStatus());

        assertEquals(7, statuses.stream().filter(s -> s == 201).count());
        assertEquals(5, statuses.stream().filter(s -> s == 422).count());
        assertEquals(2_800_000, jdbc.queryForObject(
                "SELECT sum(amount) FROM transfers.transfer WHERE id > ? AND source_account = '0012345521'",
                Long.class, LAST_SEED_ID));
    }

    @Test
    void simultaneousIdenticalRetriesWithSameKeyApplyOnlyOnce() throws Exception {
        String json = body("0012340190", "0098762290", "100000", null);
        List<Integer> statuses = runConcurrently(10, () -> transferRaw(json, "retry-key")
                .andReturn().getResponse().getStatus());

        assertTrue(statuses.stream().allMatch(s -> s == 201));
        assertEquals(1, jdbc.queryForObject(
                "SELECT count(*) FROM transfers.transfer WHERE idempotency_key = 'retry-key'", Integer.class));
        assertEquals(399_600, balanceOf("0012340190"));
    }

    @Test
    void oppositeTransfersBetweenTheSameAccountsDoNotDeadlock() throws Exception {
        List<Integer> statuses = new ArrayList<>();
        ExecutorService pool = Executors.newFixedThreadPool(20);
        try {
            List<Future<Integer>> futures = new ArrayList<>();
            CountDownLatch start = new CountDownLatch(1);
            for (int i = 0; i < 20; i++) {
                boolean forward = i % 2 == 0;
                futures.add(pool.submit(() -> {
                    start.await();
                    return (forward ? transfer("0012345521", "0012340190", 1_000)
                            : transfer("0012340190", "0012345521", 1_000)).andReturn().getResponse().getStatus();
                }));
            }
            start.countDown();
            for (Future<Integer> future : futures) {
                statuses.add(future.get());
            }
        } finally {
            pool.shutdownNow();
        }

        assertTrue(statuses.stream().allMatch(s -> s == 201), statuses.toString());
    }

    private List<Integer> runConcurrently(int requests, Callable<Integer> call) throws Exception {
        ExecutorService pool = Executors.newFixedThreadPool(requests);
        try {
            CountDownLatch start = new CountDownLatch(1);
            List<Future<Integer>> futures = new ArrayList<>();
            for (int i = 0; i < requests; i++) {
                futures.add(pool.submit(() -> {
                    start.await();
                    return call.call();
                }));
            }
            start.countDown();
            List<Integer> statuses = new ArrayList<>();
            for (Future<Integer> future : futures) {
                statuses.add(future.get());
            }
            return statuses;
        } finally {
            pool.shutdownNow();
        }
    }
}