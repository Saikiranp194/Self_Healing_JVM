package com.selfhealing.demo;

import com.selfhealing.agent.HealingAgent;
import com.selfhealing.healer.ExceptionHealer;
import com.selfhealing.monitor.HealingMonitor;
import net.bytebuddy.agent.ByteBuddyAgent;

import java.util.List;
import java.util.Random;
import java.util.concurrent.Executors;
import java.util.concurrent.ScheduledExecutorService;
import java.util.concurrent.TimeUnit;

/**
 * Demo application.
 *
 * Simulates a running service that encounters various exceptions every few seconds.
 * All exceptions are intercepted by the self-healing agent and recovered automatically.
 *
 * Open http://localhost:7070 in your browser while this runs to see the live dashboard.
 *
 * Run with:
 *   mvn package
 *   java -javaagent:target/selfhealing-agent.jar -cp target/selfhealing-agent.jar com.selfhealing.demo.SelfHealingDemo
 *
 * OR programmatically (this class installs the agent itself for easy testing):
 *   mvn package && java -cp target/selfhealing-agent.jar com.selfhealing.demo.SelfHealingDemo
 */
public class SelfHealingDemo {

    private static final Random random = new Random();

    public static void main(String[] args) throws Exception {
        System.out.println("=================================================");
        System.out.println("  Self-Healing JVM Demo");
        System.out.println("  Dashboard: http://localhost:7070");
        System.out.println("=================================================");

        // Install agent programmatically (for demo convenience — no -javaagent flag needed)
        ByteBuddyAgent.install();
        HealingAgent.install(ByteBuddyAgent.getInstrumentation(), "com.selfhealing.demo");

        // Warm up the monitor
        HealingMonitor.getInstance();
        Thread.sleep(500);

        // Schedule various "buggy service methods" to fire every 2 seconds
        ScheduledExecutorService scheduler = Executors.newScheduledThreadPool(4);

        scheduler.scheduleAtFixedRate(SelfHealingDemo::simulateUserService,    0, 3, TimeUnit.SECONDS);
        scheduler.scheduleAtFixedRate(SelfHealingDemo::simulatePaymentService,  1, 4, TimeUnit.SECONDS);
        scheduler.scheduleAtFixedRate(SelfHealingDemo::simulateDataPipeline,    2, 5, TimeUnit.SECONDS);
        scheduler.scheduleAtFixedRate(SelfHealingDemo::simulateConfigLoader,    0, 7, TimeUnit.SECONDS);

        System.out.println("\n[Demo] Services running. Watch http://localhost:7070 for live healing events.");
        System.out.println("[Demo] Press Ctrl+C to stop.\n");

        // Keep main thread alive
        Thread.currentThread().join();
    }

    // ── Simulated Buggy Services ──────────────────────────────────────────────

    static void simulateUserService() {
        try {
            String username = random.nextBoolean() ? null : "alice";
            // This will NPE 50% of the time
            System.out.println("[UserService] User: " + username.toUpperCase());
        } catch (NullPointerException e) {
            try {
                ExceptionHealer.heal(e, "UserService.getUsername");
                System.out.println("[UserService] Healed — continuing with null-safe default");
            } catch (Exception ex) { /* unrecoverable */ }
        }
    }

    static void simulatePaymentService() {
        try {
            String[] transactions = {"100.00", "invalid_amount", "250.00"};
            String raw = transactions[random.nextInt(transactions.length)];
            // This will throw NumberFormatException on "invalid_amount"
            double amount = Double.parseDouble(raw);
            System.out.printf("[PaymentService] Processing $%.2f%n", amount);
        } catch (NumberFormatException e) {
            try {
                Object fallback = ExceptionHealer.heal(e, "PaymentService.parseAmount");
                System.out.println("[PaymentService] Healed — used fallback amount: " + fallback);
            } catch (Exception ex) { /* unrecoverable */ }
        }
    }

    static void simulateDataPipeline() {
        try {
            int[] data = {10, 20, 30};
            // This will throw ArrayIndexOutOfBoundsException occasionally
            int idx = random.nextInt(6); // 0-5, but array is only 0-2
            System.out.println("[DataPipeline] Record at index " + idx + ": " + data[idx]);
        } catch (ArrayIndexOutOfBoundsException e) {
            try {
                ExceptionHealer.heal(e, "DataPipeline.readRecord");
                System.out.println("[DataPipeline] Healed — skipped missing record");
            } catch (Exception ex) { /* unrecoverable */ }
        }
    }

    static void simulateConfigLoader() {
        try {
            // Simulate a cast failure on config value
            Object config = random.nextBoolean() ? "5432" : List.of("host", "port");
            // Sometimes this will ClassCastException
            String port = (String) config;
            System.out.println("[ConfigLoader] Loaded port: " + port);
        } catch (ClassCastException e) {
            try {
                ExceptionHealer.heal(e, "ConfigLoader.loadPort");
                System.out.println("[ConfigLoader] Healed — config cast failed, used default");
            } catch (Exception ex) { /* unrecoverable */ }
        }
    }
}
