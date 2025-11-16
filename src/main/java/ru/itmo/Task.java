package ru.itmo;

import org.jetbrains.annotations.NotNull;

import java.util.function.Function;
import java.util.function.Supplier;
import java.util.concurrent.locks.Condition;
import java.util.concurrent.locks.ReentrantLock;
import java.util.List;
import java.util.ArrayList;

final class Task<R> implements LightFuture<R> {
    private final Supplier<? extends R> supplier;
    private final TaskQueue queue;
    private final ReentrantLock lock = new ReentrantLock();
    private final Condition completed = lock.newCondition();
    private final List<Runnable> continuations = new ArrayList<>();
    private volatile boolean done;
    private volatile R result;
    private volatile LightExecutionException exception;

    Task(TaskQueue queue, Supplier<? extends R> supplier) {
        this.queue = queue;
        this.supplier = supplier;
    }

    void execute() {
        if (done) return;

        try {
            R value = supplier.get();
            completeSuccess(value);
        } catch (Throwable throwable) {
            completeException(new LightExecutionException(throwable));
        }
    }

    private void completeSuccess(R value) {
        List<Runnable> toRun;
        lock.lock();
        try {
            if (done) return;
            result = value;
            done = true;
            toRun = new ArrayList<>(continuations);
            continuations.clear();
            completed.signalAll();
        } finally {
            lock.unlock();
        }
        runContinuations(toRun);
    }

    private void completeException(LightExecutionException failure) {
        List<Runnable> toRun;
        lock.lock();
        try {
            if (done) return;
            exception = failure;
            done = true;
            toRun = new ArrayList<>(continuations);
            continuations.clear();
            completed.signalAll();
        } finally {
            lock.unlock();
        }
        runContinuations(toRun);
    }

    private void runContinuations(List<Runnable> callbacks) {
        for (Runnable r : callbacks) {
            r.run();
        }
    }

    @Override
    public boolean isReady() {
        return done;
    }

    @Override
    public @NotNull R get() throws LightExecutionException {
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
    public <T> @NotNull LightFuture<T> thenApply(Function<R, T> function) {
        Task<T> next = new Task<>(queue, () -> function.apply(resultForContinuation()));
        Runnable continuation = () -> {
            if (exception != null) {
                next.completeException(new LightExecutionException(exception));
                return;
            }
            try {
                queue.add(next);
            } catch (IllegalStateException ex) {
                next.completeException(new LightExecutionException("Unable continuation", ex));
            }
        };
        boolean runNow;
        lock.lock();
        try {
            if (done) {
                runNow = true;
            } else {
                continuations.add(continuation);
                runNow = false;
            }
        } finally {
            lock.unlock();
        }
        if (runNow) continuation.run();
        return next;
    }

    private R resultForContinuation() {
        lock.lock();
        try {
            if (!done) throw new IllegalStateException("Base task is not completed");
            if (exception != null) throw new IllegalStateException(exception);
            return result;
        } finally {
            lock.unlock();
        }
    }
}