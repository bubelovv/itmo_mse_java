package ru.itmo.model;

import ru.itmo.aunit.*;

import java.lang.annotation.Annotation;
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
            String className = testClass.getSimpleName();

            List<Method> setUpMethods = getAnnotatedMethods(testClass, SetUp.class);
            List<Method> beforeEachMethods = getAnnotatedMethods(testClass, BeforeEach.class);
            List<Method> testMethods = getAnnotatedMethods(testClass, ATest.class);
            List<Method> afterEachMethods = getAnnotatedMethods(testClass, AfterEach.class);
            List<Method> tearDownMethods = getAnnotatedMethods(testClass, TearDown.class);

            try {
                invokeMethods(setUpMethods, instance);
                for (Method method : testMethods) {
                    results.add(execute(instance, className, method, beforeEachMethods, afterEachMethods));
                }
            } finally {
                invokeMethods(tearDownMethods, instance);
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

    private TestResult execute(Object instance, String className, Method method, List<Method> beforeEachMethods, List<Method> afterEachMethods) throws TestExecutionException {
        String methodName = method.getName();
        Ignore ignore = method.getAnnotation(Ignore.class);

        if (ignore != null) {
            return TestResult.ignored(methodName, className, ignore.reason());
        }

        ATest aTest = method.getAnnotation(ATest.class);
        Class<?> expected = aTest.expected();
        boolean expectsException = !ATest.NoExpected.class.equals(expected);

        long start = System.nanoTime();
        invokeMethods(beforeEachMethods, instance);

        Throwable failure = null;
        boolean success = false;

        try {
            method.setAccessible(true);
            method.invoke(instance);

            if (expectsException) {
                failure = new AssertionError("Expected exception: " + expected.getName());
            } else {
                success = true;
            }
        } catch (InvocationTargetException e) {
            Throwable cause = e.getCause() != null ? e.getCause() : e;

            if (expectsException && expected.isInstance(cause)) {
                success = true;
            } else {
                failure = cause;
            }
        } catch (IllegalAccessException e) {
            throw new TestExecutionException(e);
        }

        invokeMethods(afterEachMethods, instance);
        long duration = System.nanoTime() - start;

        return (failure == null && success) ? TestResult.success(methodName, className, duration) : TestResult.failure(methodName, className, duration, failure);
    }

    private List<Method> getAnnotatedMethods(Class<?> testClass, Class<? extends Annotation> annotation) {
        List<Method> methods = new ArrayList<>();

        for (Method method : testClass.getDeclaredMethods()) {
            if (method.isAnnotationPresent(annotation)) {
                methods.add(method);
            }
        }

        return methods;
    }

    private void invokeMethods(List<Method> methods, Object instance) throws TestExecutionException {
        try {
            for (Method method : methods) {
                method.setAccessible(true);
                method.invoke(instance);
            }
        } catch (InvocationTargetException | IllegalAccessException e) {
            throw new TestExecutionException(e);
        }
    }
}
