package ru.itmo;

import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

class ThreadPoolImplTest {

    @Test
    void returnsResultAndUpdatesReadyFlag() throws Exception {
        ThreadPool pool = ThreadPool.create(2);
        try {
            LightFuture<Integer> future = pool.submit(() -> {
                try {
                    Thread.sleep(50);
                } catch (InterruptedException e) {
                    Thread.currentThread().interrupt();
                }
                return 42;
            });
            assertFalse(future.isReady());
            assertEquals(42, future.get());
            assertTrue(future.isReady());
        } finally {
            pool.shutdown();
        }
    }

    @Test
    void propagatesExceptionFromSupplier() {
        ThreadPool pool = ThreadPool.create(2);
        try {
            LightFuture<Integer> future = pool.submit(() -> {
                throw new IllegalStateException("boom");
            });
            assertThrows(LightExecutionException.class, future::get);
        } finally {
            pool.shutdown();
        }
    }

    @Test
    void thenApplyChainsResults() throws Exception {
        ThreadPool pool = ThreadPool.create(3);
        try {
            LightFuture<Integer> future = pool.submit(() -> 10)
                    .thenApply(value -> value * 2)
                    .thenApply(value -> value + 5);
            assertEquals(25, future.get());
        } finally {
            pool.shutdown();
        }
    }

    @Test
    void thenApplyPropagatesFailure() {
        ThreadPool pool = ThreadPool.create(2);
        try {
            LightFuture<Integer> future = pool.<Integer>submit(() -> {
                throw new IllegalStateException("boom");
            }).thenApply(value -> value + 1);
            assertThrows(LightExecutionException.class, future::get);
        } finally {
            pool.shutdown();
        }
    }

    @Test
    void stressTestCompletesAllTasks() throws Exception {
        ThreadPool pool = ThreadPool.create(6);
        int tasks = 2000;
        List<LightFuture<Integer>> futures = new ArrayList<>();
        try {
            for (int i = 0; i < tasks; i++) {
                int value = i;
                futures.add(pool.submit(() -> value));
            }
            long sum = 0L;
            for (LightFuture<Integer> future : futures) {
                sum += future.get();
            }
            long expected = (long) tasks * (tasks - 1) / 2;
            assertEquals(expected, sum);
        } finally {
            pool.shutdown();
        }
    }

    @Test
    void createsAtLeastRequestedThreadCount() throws Exception {
        ThreadPoolImpl pool = (ThreadPoolImpl) ThreadPool.create(4);
        try {
            Thread.sleep(20);
            assertEquals(4, pool.getNumberOfThreads());
            assertTrue(pool.getAliveWorkerCount() >= 4);
        } finally {
            pool.shutdown();
        }
    }

    @Test
    void thenApplyRunsOnPoolThread() throws Exception {
        ThreadPoolImpl pool = (ThreadPoolImpl) ThreadPool.create(2);
        try {
            LightFuture<String> future = pool.submit(() -> 1)
                    .thenApply(value -> Thread.currentThread().getName());
            String workerName = future.get();
            assertTrue(workerName.startsWith(pool.getThreadNamePrefix()));
        } finally {
            pool.shutdown();
        }
    }
}
