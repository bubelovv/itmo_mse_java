package ru.itmo;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Deque;
import java.util.List;
// import java.util.Objects;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.function.Function;
import java.util.function.Supplier;
import java.util.concurrent.locks.Condition;
import java.util.concurrent.locks.ReentrantLock;

final class ThreadPoolImpl implements ThreadPool {
    private static final AtomicInteger POOL_COUNTER = new AtomicInteger();

    private final TaskQueue queue = new TaskQueue();
    private final List<Thread> workers = new ArrayList<>();
    private final AtomicBoolean shutdown = new AtomicBoolean(false);
    private final int threadCount;
    private final String threadNamePrefix;

    ThreadPoolImpl(int threads) {
        if (threads <= 0) throw new IllegalArgumentException("Thread count must be positive");

        threadCount = threads;
        threadNamePrefix = "ThreadPool-" + POOL_COUNTER.incrementAndGet() + "-worker-";

        for (int i = 0; i < threads; i++) {
            Thread worker = new Thread(this::workerLoop);
            worker.setName(threadNamePrefix + i);
            worker.setDaemon(false);
            worker.start();
            workers.add(worker);
        }
    }

    private void workerLoop() {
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
    public <R> LightFuture<R> submit(Supplier<R> supplier) {
        if (shutdown.get()) throw new IllegalStateException("ThreadPool is shut down");

		Task<R> task = new Task<>(supplier);

        try {
            queue.add(task);
        } catch (IllegalStateException ex) {
            throw new IllegalStateException("ThreadPool is shut down", ex);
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

    // String getThreadNamePrefix() {
    //     return threadNamePrefix;
    // }

    private static final class TaskQueue {
        private final Deque<Task<?>> tasks = new ArrayDeque<>();
        private final ReentrantLock lock = new ReentrantLock();
        private final Condition notEmpty = lock.newCondition();
        private boolean accepting = true;

        void add(Task<?> task) {
            lock.lock();
            try {
                if (!accepting) throw new IllegalStateException("Queue is closed");
                tasks.addLast(task);
                notEmpty.signal();
            } finally {
                lock.unlock();
            }
        }

        Task<?> take() throws InterruptedException {
            lock.lock();
            try {
                while (tasks.isEmpty()) {
                    if (!accepting) return null;
                    notEmpty.await();
                }
                return tasks.removeFirst();
            } finally {
                lock.unlock();
            }
        }

        void shutdown() {
            lock.lock();
            try {
                accepting = false;
                notEmpty.signalAll();
            } finally {
                lock.unlock();
            }
        }
    }

    private static final class Task<R> implements LightFuture<R> {
        private final Supplier<? extends R> supplier;
        private final ReentrantLock lock = new ReentrantLock();
        private final Condition completed = lock.newCondition();
        private volatile boolean done;
        private volatile R result;
        private volatile LightExecutionException exception;

        Task(Supplier<? extends R> supplier) {
            this.supplier = supplier;
        }

        void execute() {
            if (done) return;

            try {
                R value = supplier.get();
                completeSuccessfully(value);
            } catch (Throwable throwable) {
                completeExceptionally(new LightExecutionException(throwable));
            }
        }

        private void completeSuccessfully(R value) {
            lock.lock();
            try {
                if (done) return;
                result = value;
                done = true;
                completed.signalAll();
            } finally {
                lock.unlock();
            }
        }

        private void completeExceptionally(LightExecutionException failure) {
            lock.lock();
            try {
                if (done) return;
                exception = failure;
                done = true;
                completed.signalAll();
            } finally {
                lock.unlock();
            }
        }

        @Override
        public boolean isReady() {
            return done;
        }

        @Override
        public R get() throws LightExecutionException {
            lock.lock();
            try {
                while (!done) {
                    try {
                        completed.await();
                    } catch (InterruptedException e) {
                        Thread.currentThread().interrupt();
                        throw new LightExecutionException("Interrupted while waiting for result", e);
                    }
                }
                if (exception != null) throw exception;
                return result;
            } finally {
                lock.unlock();
            }
        }

        @Override
        public <T> LightFuture<T> thenApply(Function<R, T> function) {
            throw new UnsupportedOperationException("thenApply is not implemented yet");
        }
    }
}
