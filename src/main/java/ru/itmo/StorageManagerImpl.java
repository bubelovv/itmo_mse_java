package ru.itmo;

import java.util.Objects;
import java.util.function.Function;
import java.util.function.Supplier;

final class StorageManagerImpl implements StorageManager {
    static final StorageManagerImpl INSTANCE = new StorageManagerImpl();

    private StorageManagerImpl() {
    }

    @Override
    public <R> LazyValue<R> createLazyValue(Supplier<R> supplier) {
        Objects.requireNonNull(supplier, "supplier");
        return new LazyValueImpl<>(supplier);
    }

    @Override
    public <R> LazyValue<R> createLazyValue(Supplier<R> supplier, Supplier<R> onRecursion) {
        Objects.requireNonNull(supplier, "supplier");
        return new LazyValueImpl<>(supplier, onRecursion);
    }

    @Override
    public <T, R> MemoizedFunction<T, R> createMemoizedFunction(Function<T, R> function) {
        Objects.requireNonNull(function, "function");
        return new MemoizedFunctionImpl<>(function);
    }

    @Override
    public <T, R> MemoizedFunction<T, R> createMemoizedFunction(Function<T, R> function, Function<T, R> onRecursion) {
        Objects.requireNonNull(function, "function");
        return new MemoizedFunctionImpl<>(function, onRecursion);
    }
}
