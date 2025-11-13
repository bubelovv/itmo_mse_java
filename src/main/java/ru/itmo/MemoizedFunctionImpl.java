package ru.itmo;

import java.util.HashMap;
import java.util.Map;
import java.util.function.Function;

public final class MemoizedFunctionImpl<T, R> implements MemoizedFunction<T, R> {
    private final Function<T, R> delegate;
    private final Map<T, LazyValue<R>> cache = new HashMap<>();

    MemoizedFunctionImpl(Function<T, R> delegate) {
        this.delegate = delegate;
    }

    @Override
    public R apply(T argument) throws RecursiveComputationException, InterruptedException {
        LazyValue<R> lazy;
        synchronized (this) {
            lazy = cache.get(argument);
            if (lazy == null) {
                lazy = new LazyValueImpl<>(() -> delegate.apply(argument));
                cache.put(argument, lazy);
            }
        }
        return lazy.get();
    }

    @Override
    public boolean isComputedAt(T argument) {
        synchronized (this) {
            LazyValue<R> lazy = cache.get(argument);
            return lazy != null && lazy.isReady();
        }
    }
}
