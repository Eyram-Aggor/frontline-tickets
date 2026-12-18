package com.frontline.tickets;

import com.frontline.tickets.dto.ClaimRequest;
import com.frontline.tickets.service.ClaimOutcome;
import com.frontline.tickets.service.ClaimService;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.annotation.DirtiesContext;

import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;

import static org.junit.jupiter.api.Assertions.assertEquals;

/**
 * Proves that identical claims arriving at the same moment still produce one ticket. It calls
 * the service directly, because MockMvc is not designed to be driven from several threads, and
 * the retry-safety rule lives in the service anyway.
 */
@SpringBootTest
@DirtiesContext(classMode = DirtiesContext.ClassMode.AFTER_EACH_TEST_METHOD)
class ClaimConcurrencyTest {

    private static final int THREADS = 10;

    @Autowired
    private ClaimService claimService;

    @Test
    void issuesOneTicketWhenTheSameClaimArrivesFromManyThreadsAtOnce() throws Exception {
        ClaimRequest request = new ClaimRequest(1L, "ama@example.com");
        CountDownLatch startTogether = new CountDownLatch(1);
        List<Future<ClaimOutcome>> results = new ArrayList<>();

        try (ExecutorService pool = Executors.newFixedThreadPool(THREADS)) {
            for (int i = 0; i < THREADS; i++) {
                results.add(pool.submit(() -> {
                    startTogether.await();
                    return claimService.claim(1L, "same-key", request);
                }));
            }
            startTogether.countDown();
        }

        long created = 0;
        for (Future<ClaimOutcome> result : results) {
            if (result.get().created()) {
                created++;
            }
        }
        assertEquals(1, created);
        assertEquals(1, claimService.listForEvent(1L).size());
    }
}
