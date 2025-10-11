package ru.itmo;

import org.openjdk.jmh.annotations.Benchmark;
import org.openjdk.jmh.annotations.BenchmarkMode;
import org.openjdk.jmh.annotations.Fork;
import org.openjdk.jmh.annotations.Level;
import org.openjdk.jmh.annotations.Measurement;
import org.openjdk.jmh.annotations.Mode;
import org.openjdk.jmh.annotations.OutputTimeUnit;
import org.openjdk.jmh.annotations.Param;
import org.openjdk.jmh.annotations.Scope;
import org.openjdk.jmh.annotations.Setup;
import org.openjdk.jmh.annotations.State;
import org.openjdk.jmh.annotations.Warmup;
import org.openjdk.jmh.infra.Blackhole;
import org.openjdk.jmh.runner.Runner;
import org.openjdk.jmh.runner.RunnerException;
import org.openjdk.jmh.runner.options.Options;
import org.openjdk.jmh.runner.options.OptionsBuilder;

import java.util.HashMap;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ConcurrentSkipListMap;
import java.util.concurrent.TimeUnit;
import java.util.Random;

@BenchmarkMode(Mode.AverageTime)
@OutputTimeUnit(TimeUnit.NANOSECONDS)
@State(Scope.Benchmark)
@Fork(value = 3)
@Warmup(iterations = 5, time = 1)
@Measurement(iterations = 5, time = 1)
public class HelloWorld {

    @Param({"100", "10000", "1000000"})
    private int size;

    private Map<Integer, String> hashMap;
    private Map<Integer, String> concurrentHashMap;
    private Map<Integer, String> concurrentSkipListMap;

    private Integer[] keysToGet;
    private Integer[] keysToRemove;
    private Integer[] keysToAdd;
    private String[] valuesToAdd;

    @Setup(Level.Iteration)
    public void setup() {
        Random random = new Random(42);
        hashMap = new HashMap<>(size);
        concurrentHashMap = new ConcurrentHashMap<>(size);
        concurrentSkipListMap = new ConcurrentSkipListMap<>();

        for (int i = 0; i < size; i++) {
            Integer key = random.nextInt(size * 10);
            String value = "Value" + i;
            hashMap.put(key, value);
            concurrentHashMap.put(key, value);
            concurrentSkipListMap.put(key, value);
        }

        keysToGet = new Integer[size / 10];
        keysToRemove = new Integer[size / 10];
        keysToAdd = new Integer[size / 10];
        valuesToAdd = new String[size / 10];

        for (int i = 0; i < size / 10; i++) {
            keysToGet[i] = random.nextInt(size * 10);
            keysToRemove[i] = random.nextInt(size * 10);
            keysToAdd[i] = size * 10 + i;
            valuesToAdd[i] = "NewValue" + i;
        }
    }

    @Benchmark
    public void getHashMap(Blackhole bh) {
        for (Integer key : keysToGet) {
            bh.consume(hashMap.get(key));
        }
    }

    @Benchmark
    public void getConcurrentHashMap(Blackhole bh) {
        for (Integer key : keysToGet) {
            bh.consume(concurrentHashMap.get(key));
        }
    }

    @Benchmark
    public void getConcurrentSkipListMap(Blackhole bh) {
        for (Integer key : keysToGet) {
            bh.consume(concurrentSkipListMap.get(key));
        }
    }

    @Benchmark
    public void putHashMap(Blackhole bh) {
        Map<Integer, String> map = new HashMap<>(size);
        for (int i = 0; i < keysToAdd.length; i++) {
            bh.consume(map.put(keysToAdd[i], valuesToAdd[i]));
        }
    }

    @Benchmark
    public void putConcurrentHashMap(Blackhole bh) {
        Map<Integer, String> map = new ConcurrentHashMap<>(size);
        for (int i = 0; i < keysToAdd.length; i++) {
            bh.consume(map.put(keysToAdd[i], valuesToAdd[i]));
        }
    }

    @Benchmark
    public void putConcurrentSkipListMap(Blackhole bh) {
        Map<Integer, String> map = new ConcurrentSkipListMap<>();
        for (int i = 0; i < keysToAdd.length; i++) {
            bh.consume(map.put(keysToAdd[i], valuesToAdd[i]));
        }
    }

    @Benchmark
    public void removeHashMap(Blackhole bh) {
        Map<Integer, String> map = new HashMap<>(hashMap);
        for (Integer key : keysToRemove) {
            bh.consume(map.remove(key));
        }
    }

    @Benchmark
    public void removeConcurrentHashMap(Blackhole bh) {
        Map<Integer, String> map = new ConcurrentHashMap<>(concurrentHashMap);
        for (Integer key : keysToRemove) {
            bh.consume(map.remove(key));
        }
    }

    @Benchmark
    public void removeConcurrentSkipListMap(Blackhole bh) {
        Map<Integer, String> map = new ConcurrentSkipListMap<>(concurrentSkipListMap);
        for (Integer key : keysToRemove) {
            bh.consume(map.remove(key));
        }
    }

    @Benchmark
    public void iterateHashMap(Blackhole bh) {
        for (Map.Entry<Integer, String> entry : hashMap.entrySet()) {
            bh.consume(entry.getKey());
            bh.consume(entry.getValue());
        }
    }

    @Benchmark
    public void iterateConcurrentHashMap(Blackhole bh) {
        for (Map.Entry<Integer, String> entry : concurrentHashMap.entrySet()) {
            bh.consume(entry.getKey());
            bh.consume(entry.getValue());
        }
    }

    @Benchmark
    public void iterateConcurrentSkipListMap(Blackhole bh) {
        for (Map.Entry<Integer, String> entry : concurrentSkipListMap.entrySet()) {
            bh.consume(entry.getKey());
            bh.consume(entry.getValue());
        }
    }

    public static void main(String[] args) throws RunnerException {
        Options opt = new OptionsBuilder()
                .include(HelloWorld.class.getSimpleName())
                .build();
        new Runner(opt).run();
    }
}