package ru.itmo;

import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ConcurrentMap;
import java.util.function.Function;

public final class MemoizedFunctionImpl<T, R> implements MemoizedFunction<T, R> {
    private final Function<T, R> delegate;
    private final ConcurrentMap<T, LazyValue<R>> cache = new ConcurrentHashMap<>();

    MemoizedFunctionImpl(Function<T, R> delegate) {
        this.delegate = delegate;
    }

    @Override
    public R apply(T argument) throws RecursiveComputationException, InterruptedException {
        LazyValue<R> lazy = cache.computeIfAbsent(argument, key -> new LazyValueImpl<>(() -> delegate.apply(key)));
        return lazy.get();
    }

    @Override
    public boolean isComputedAt(T argument) {
        LazyValue<R> lazy = cache.get(argument);
        return lazy != null && lazy.isReady();
    }
}
