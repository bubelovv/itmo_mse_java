package ru.itmo;

import java.util.ArrayDeque;
import java.util.Deque;
import java.util.concurrent.locks.Condition;
import java.util.concurrent.locks.ReentrantLock;

final class TaskQueue {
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