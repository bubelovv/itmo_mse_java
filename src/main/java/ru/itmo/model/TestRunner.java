package ru.itmo.model;

import ru.itmo.aunit.ATest;
import ru.itmo.aunit.Ignore;

import java.lang.reflect.InvocationTargetException;
import java.lang.reflect.Method;
import java.util.ArrayList;
import java.util.Collection;
import java.util.List;

public class TestRunner {

    public Collection<TestResult> runTests(List<Class<?>> classesToTest) throws TestExecutionException {
        List<TestResult> results = new ArrayList<>();

        for (Class<?> testClass : classesToTest) {
            Object instance = instantiate(testClass);

            for (Method method : testClass.getDeclaredMethods()) {
                if (!method.isAnnotationPresent(ATest.class)) {
                    continue;
                }

                results.add(execute(instance, testClass, method));
            }
        }

        return results;
    }

    private Object instantiate(Class<?> testClass) throws TestExecutionException {
        try {
            return testClass.getDeclaredConstructor().newInstance();
        } catch (ReflectiveOperationException e) {
            throw new TestExecutionException(e);
        }
    }

    private TestResult execute(Object instance, Class<?> testClass, Method method) throws TestExecutionException {
        String className = testClass.getSimpleName();
        String methodName = method.getName();
        Ignore ignore = method.getAnnotation(Ignore.class);

        if (ignore != null) {
            return TestResult.ignored(methodName, className, ignore.reason());
        }

        ATest aTest = method.getAnnotation(ATest.class);
        Class<?> expected = aTest.expected();
        boolean expectsException = expected != null && !ATest.NoExpected.class.equals(expected);

        long start = System.nanoTime();

        try {
            method.setAccessible(true);
            method.invoke(instance);
            long duration = System.nanoTime() - start;

            if (expectsException) {
                Throwable failure = new AssertionError("Expected exception: " + expected.getName());
                return TestResult.failure(methodName, className, duration, failure);
            }

            return TestResult.success(methodName, className, duration);
        } catch (InvocationTargetException e) {
            long duration = System.nanoTime() - start;
            Throwable cause = e.getCause();

            if (expectsException && expected.isInstance(cause)) {
                return TestResult.success(methodName, className, duration);
            }

            return TestResult.failure(methodName, className, duration, cause);
        } catch (IllegalAccessException e) {
            throw new TestExecutionException(e);
        }
    }
}
