package com.selfhealing.healer;

/**
 * All known healing strategies.
 * Each maps to a real action the healer can take at runtime.
 */
public enum HealStrategy {

    /**
     * Return a safe default value instead of propagating the exception.
     * Works for: NullPointerException, ArrayIndexOutOfBoundsException,
     *            NumberFormatException, ClassCastException
     */
    RETURN_DEFAULT("Return a safe default value (null, 0, empty string, empty list)"),

    /**
     * Retry the operation up to N times with exponential backoff.
     * Works for: IOException, SocketTimeoutException, SQLException (transient)
     */
    RETRY_WITH_BACKOFF("Retry operation with exponential backoff"),

    /**
     * Swallow the exception and log it — continue execution.
     * Last resort for non-critical paths.
     */
    SWALLOW_AND_LOG("Swallow exception and log — non-critical path"),

    /**
     * Redirect to a fallback method or value.
     * Works when a known safe alternative exists.
     */
    FALLBACK_VALUE("Use a predefined fallback value"),

    /**
     * Thread isolation — let the thread die, spawn a replacement.
     * Works for: unrecoverable thread-local state corruption.
     */
    RESTART_THREAD("Isolate failure to thread, spawn replacement"),

    /**
     * Cannot heal — propagate normally.
     */
    UNRECOVERABLE("Cannot heal — propagate exception");

    public final String description;
    HealStrategy(String description) { this.description = description; }
}
