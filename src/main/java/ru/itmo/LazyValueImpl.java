package ru.itmo;

import java.util.function.Supplier;

public final class LazyValueImpl<R> implements LazyValue<R> {
    private final Supplier<R> supplier;
    private final Supplier<R> recursionSupplier;
    private boolean computed;
    private boolean computing;
    private Thread owner;
    private R value;
    private RuntimeException failure;

    LazyValueImpl(Supplier<R> supplier) {
        this(supplier, null);
    }

    LazyValueImpl(Supplier<R> supplier, Supplier<R> recursionSupplier) {
        this.supplier = supplier;
        this.recursionSupplier = recursionSupplier;
    }

    @Override
    public R get() throws RecursiveComputationException, InterruptedException {
        Supplier<R> toInvoke;
        boolean recursionCall;
        while (true) {
            synchronized (this) {
                if (computed) return value;
                if (failure != null) throw failure;

                if (!computing) {
                    computing = true;
                    owner = Thread.currentThread();
                    toInvoke = supplier;
                    recursionCall = false;
                    break;
                }

                if (owner == Thread.currentThread()) {
                    if (recursionSupplier == null) throw new RecursiveComputationException();
                    toInvoke = recursionSupplier;
                    recursionCall = true;
                    break;
                }

                try {
                    wait();
                } catch (InterruptedException e) {
                    throw e;
                }
            }
        }

        R result = null;
        RuntimeException error = null;

        try {
            result = toInvoke.get();
        } catch (RuntimeException ex) {
            error = ex;
        }

        if (recursionCall) {
            if (error != null) throw error;
            return result;
        }

        synchronized (this) {
            computing = false;
            owner = null;
            if (error == null) {
                computed = true;
                value = result;
            } else {
                failure = error;
            }
            notifyAll();
        }

        if (error != null) throw error;
        return result;
    }

    @Override
    public boolean isReady() {
        synchronized (this) {
            return computed || failure != null;
        }
    }
}

