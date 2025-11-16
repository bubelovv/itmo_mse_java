package ru.itmo;

import org.jetbrains.annotations.NotNull;

import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.function.Supplier;

final class ThreadPoolImpl implements ThreadPool {
    private static final AtomicInteger POOL_COUNTER = new AtomicInteger();

    private final TaskQueue queue = new TaskQueue();
    private final List<Thread> workers = new ArrayList<>();
    private final AtomicBoolean shutdown = new AtomicBoolean(false);
    private final int threadCount;
    private final String threadNamePrefix;

    ThreadPoolImpl(int threads) {
        threadCount = threads;
        threadNamePrefix = "ThreadPool-" + POOL_COUNTER.incrementAndGet() + "-worker-";

        for (int i = 0; i < threads; i++) {
            Thread worker = new Thread(this::work);
            worker.setName(threadNamePrefix + i);
            worker.setDaemon(false);
            worker.start();
            workers.add(worker);
        }
    }

    private void work() {
        while (true) {
            Task<?> task;
            try {
                task = queue.take();
            } catch (InterruptedException e) {
                if (shutdown.get()) break;
                continue;
            }
            if (task == null) break;
            task.execute();
        }
    }

    @Override
    public <R> @NotNull LightFuture<R> submit(Supplier<R> supplier) throws IllegalStateException {
        if (shutdown.get()) throw new IllegalStateException("ThreadPool is shutdown");

        Task<R> task = new Task<>(queue, supplier);

        try {
            queue.add(task);
        } catch (IllegalStateException ex) {
            throw new IllegalStateException("ThreadPool is shutdown", ex);
        }
        return task;
    }

    @Override
    public void shutdown() {
        if (shutdown.compareAndSet(false, true)) {
            queue.shutdown();
            for (Thread worker : workers) {
                worker.interrupt();
            }
            for (Thread worker : workers) {
                try {
                    worker.join();
                } catch (InterruptedException e) {
                    Thread.currentThread().interrupt();
                    break;
                }
            }
        }
    }

    @Override
    public int getNumberOfThreads() {
        return threadCount;
    }

    int getAliveWorkerCount() {
        int count = 0;
        for (Thread worker : workers) {
            if (worker.isAlive()) {
                count++;
            }
        }
        return count;
    }

    String getThreadNamePrefix() {
        return threadNamePrefix;
    }
}
