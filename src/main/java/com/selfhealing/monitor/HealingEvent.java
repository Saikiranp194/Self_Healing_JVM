package com.selfhealing.monitor;

import java.time.Instant;
import java.util.UUID;

/**
 * Represents a single exception-detection + heal cycle.
 * Gets broadcast to the dashboard via JSON over HTTP.
 */
public class HealingEvent {

    public enum Status { DETECTED, HEALING, HEALED, FAILED }

    private final String id;
    private final long timestamp;
    private final String exceptionType;
    private final String exceptionMessage;
    private final String className;
    private final String methodName;
    private final String threadName;
    private final String stackTrace;
    private final String healStrategy;
    private Status status;
    private String healResult;

    public HealingEvent(
            String exceptionType,
            String exceptionMessage,
            String className,
            String methodName,
            String threadName,
            String stackTrace,
            String healStrategy
    ) {
        this.id = UUID.randomUUID().toString().substring(0, 8);
        this.timestamp = Instant.now().toEpochMilli();
        this.exceptionType = exceptionType;
        this.exceptionMessage = exceptionMessage;
        this.className = className;
        this.methodName = methodName;
        this.threadName = threadName;
        this.stackTrace = stackTrace;
        this.healStrategy = healStrategy;
        this.status = Status.DETECTED;
    }

    // Getters (Jackson needs these)
    public String getId() { return id; }
    public long getTimestamp() { return timestamp; }
    public String getExceptionType() { return exceptionType; }
    public String getExceptionMessage() { return exceptionMessage; }
    public String getClassName() { return className; }
    public String getMethodName() { return methodName; }
    public String getThreadName() { return threadName; }
    public String getStackTrace() { return stackTrace; }
    public String getHealStrategy() { return healStrategy; }
    public Status getStatus() { return status; }
    public String getHealResult() { return healResult; }

    public HealingEvent withStatus(Status s) { this.status = s; return this; }
    public HealingEvent withHealResult(String r) { this.healResult = r; return this; }

    @Override
    public String toString() {
        return String.format("[%s] %s in %s.%s — strategy: %s — status: %s",
                id, exceptionType, className, methodName, healStrategy, status);
    }
}
