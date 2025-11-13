package ru.itmo;

import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ConcurrentMap;
import java.util.function.Function;

public final class MemoizedFunctionImpl<T, R> implements MemoizedFunction<T, R> {
    private final Function<T, R> delegate;
    private final Function<T, R> recursionHandler;
    private final ConcurrentMap<T, LazyValue<R>> cache = new ConcurrentHashMap<>();

    MemoizedFunctionImpl(Function<T, R> delegate) {
        this(delegate, null);
    }

    MemoizedFunctionImpl(Function<T, R> delegate, Function<T, R> recursionHandler) {
        this.delegate = delegate;
        this.recursionHandler = recursionHandler;
    }

    @Override
    public R apply(T argument) throws RecursiveComputationException, InterruptedException {
        LazyValue<R> lazy = cache.computeIfAbsent(argument, key -> new LazyValueImpl<>(
            () -> delegate.apply(key),
            recursionHandler == null ? null : () -> recursionHandler.apply(key)
        ));
        return lazy.get();
    }

    @Override
    public boolean isComputedAt(T argument) {
        LazyValue<R> lazy = cache.get(argument);
        return lazy != null && lazy.isReady();
    }
}
