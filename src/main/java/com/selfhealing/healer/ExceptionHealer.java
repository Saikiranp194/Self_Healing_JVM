package com.selfhealing.healer;

import com.selfhealing.monitor.HealingEvent;
import com.selfhealing.monitor.HealingMonitor;

import java.io.IOException;
import java.net.SocketTimeoutException;
import java.util.Collections;
import java.util.concurrent.Callable;

/**
 * Core healing engine.
 *
 * Usage:
 *   Object result = ExceptionHealer.heal(exception, context, fallbackCallable);
 *
 * The healer:
 *   1. Classifies the exception → picks a HealStrategy
 *   2. Records a HealingEvent in the monitor
 *   3. Executes the strategy
 *   4. Returns a safe result or rethrows if unrecoverable
 */
public class ExceptionHealer {

    private static final int MAX_RETRIES = 3;
    private static final long BACKOFF_BASE_MS = 200;

    /**
     * Main entry point. Call this from any catch block.
     *
     * @param ex        the caught exception
     * @param context   human-readable context ("UserService.getUser")
     * @param retryable the operation to retry (null if not retryable)
     * @return a safe result, or null if strategy is RETURN_DEFAULT
     * @throws Exception if UNRECOVERABLE
     */
    public static Object heal(Throwable ex, String context, Callable<Object> retryable) throws Exception {
        HealStrategy strategy = classify(ex);
        String[] parts = context.split("\\.");
        String className  = parts.length > 1 ? parts[0] : context;
        String methodName = parts.length > 1 ? parts[1] : "unknown";

        HealingEvent event = new HealingEvent(
                ex.getClass().getSimpleName(),
                ex.getMessage() != null ? ex.getMessage() : "(no message)",
                className,
                methodName,
                Thread.currentThread().getName(),
                getStackTrace(ex),
                strategy.description
        );

        HealingMonitor.getInstance().record(event);
        event.withStatus(HealingEvent.Status.HEALING);

        try {
            Object result = execute(strategy, ex, retryable);
            HealingMonitor.getInstance().markHealed(event, describeResult(result));
            return result;
        } catch (Exception healFailure) {
            HealingMonitor.getInstance().markFailed(event, healFailure.getMessage());
            throw healFailure;
        }
    }

    /** Simplified overload when no retry is possible */
    public static Object heal(Throwable ex, String context) throws Exception {
        return heal(ex, context, null);
    }

    // ── Strategy Classifier ───────────────────────────────────────────────────

    static HealStrategy classify(Throwable ex) {
        if (ex instanceof NullPointerException)             return HealStrategy.RETURN_DEFAULT;
        if (ex instanceof ArrayIndexOutOfBoundsException)   return HealStrategy.RETURN_DEFAULT;
        if (ex instanceof StringIndexOutOfBoundsException)  return HealStrategy.RETURN_DEFAULT;
        if (ex instanceof NumberFormatException)            return HealStrategy.FALLBACK_VALUE;
        if (ex instanceof ClassCastException)               return HealStrategy.RETURN_DEFAULT;
        if (ex instanceof SocketTimeoutException)           return HealStrategy.RETRY_WITH_BACKOFF;
        if (ex instanceof IOException)                      return HealStrategy.RETRY_WITH_BACKOFF;
        if (ex instanceof IllegalArgumentException)         return HealStrategy.SWALLOW_AND_LOG;
        if (ex instanceof IllegalStateException)            return HealStrategy.SWALLOW_AND_LOG;
        if (ex instanceof InterruptedException)             return HealStrategy.RESTART_THREAD;
        if (ex instanceof OutOfMemoryError)                 return HealStrategy.UNRECOVERABLE;
        if (ex instanceof StackOverflowError)               return HealStrategy.UNRECOVERABLE;
        return HealStrategy.SWALLOW_AND_LOG; // safe default for unknown exceptions
    }

    // ── Strategy Executor ─────────────────────────────────────────────────────

    private static Object execute(HealStrategy strategy, Throwable ex, Callable<Object> retryable) throws Exception {
        return switch (strategy) {
            case RETURN_DEFAULT   -> safeDefault(ex);
            case FALLBACK_VALUE   -> fallbackValue(ex);
            case RETRY_WITH_BACKOFF -> retryWithBackoff(retryable, ex);
            case SWALLOW_AND_LOG  -> { logSwallowed(ex); yield null; }
            case RESTART_THREAD   -> { restartThread(retryable); yield null; }
            case UNRECOVERABLE    -> throw new RuntimeException("Unrecoverable: " + ex.getMessage(), ex);
        };
    }

    private static Object safeDefault(Throwable ex) {
        // Return the most appropriate safe default based on context clues in the message
        if (ex.getMessage() != null) {
            String msg = ex.getMessage().toLowerCase();
            if (msg.contains("list") || msg.contains("array") || msg.contains("collection"))
                return Collections.emptyList();
            if (msg.contains("map"))
                return Collections.emptyMap();
        }
        return null; // null is the universal "safe default" — callers should null-check
    }

    private static Object fallbackValue(Throwable ex) {
        // NumberFormatException → return 0
        if (ex instanceof NumberFormatException) return 0;
        return null;
    }

    private static Object retryWithBackoff(Callable<Object> retryable, Throwable original) throws Exception {
        if (retryable == null) {
            logSwallowed(original);
            return null;
        }
        Exception lastEx = null;
        for (int i = 1; i <= MAX_RETRIES; i++) {
            try {
                Thread.sleep(BACKOFF_BASE_MS * (long) Math.pow(2, i - 1));
                Object result = retryable.call();
                System.out.printf("[SelfHeal] Retry %d/%d succeeded%n", i, MAX_RETRIES);
                return result;
            } catch (Exception e) {
                lastEx = e;
                System.out.printf("[SelfHeal] Retry %d/%d failed: %s%n", i, MAX_RETRIES, e.getMessage());
            }
        }
        throw new RuntimeException("All " + MAX_RETRIES + " retries failed", lastEx);
    }

    private static void logSwallowed(Throwable ex) {
        System.err.printf("[SelfHeal] Swallowed %s: %s%n", ex.getClass().getSimpleName(), ex.getMessage());
    }

    private static void restartThread(Callable<Object> retryable) {
        if (retryable == null) return;
        Thread replacement = new Thread(() -> {
            try {
                retryable.call();
                System.out.println("[SelfHeal] Replacement thread completed successfully");
            } catch (Exception e) {
                System.err.println("[SelfHeal] Replacement thread also failed: " + e.getMessage());
            }
        }, "healed-thread-" + System.nanoTime());
        replacement.setDaemon(true);
        replacement.start();
    }

    // ── Helpers ───────────────────────────────────────────────────────────────

    private static String getStackTrace(Throwable ex) {
        StringBuilder sb = new StringBuilder();
        StackTraceElement[] trace = ex.getStackTrace();
        int limit = Math.min(trace.length, 8);
        for (int i = 0; i < limit; i++) {
            sb.append("  at ").append(trace[i]).append("\n");
        }
        return sb.toString();
    }

    private static String describeResult(Object result) {
        if (result == null) return "null (safe default)";
        if (result instanceof java.util.List)  return "empty list";
        if (result instanceof java.util.Map)   return "empty map";
        if (result instanceof Number)          return "numeric default: " + result;
        return result.toString();
    }
}
