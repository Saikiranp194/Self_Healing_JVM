package com.selfhealing.monitor;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.sun.net.httpserver.HttpServer;

import java.io.IOException;
import java.io.OutputStream;
import java.net.InetSocketAddress;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.concurrent.Executors;
import java.util.concurrent.atomic.AtomicLong;

/**
 * Central event log + tiny HTTP API server.
 * The dashboard polls /api/events to render heal activity in real time.
 *
 * Endpoints:
 *   GET /api/events      — all events as JSON array
 *   GET /api/stats       — summary counters
 *   GET /api/health      — alive check
 */
public class HealingMonitor {

    private static final HealingMonitor INSTANCE = new HealingMonitor();
    private static final int PORT = 7070;

    private final CopyOnWriteArrayList<HealingEvent> events = new CopyOnWriteArrayList<>();
    private final AtomicLong totalDetected = new AtomicLong(0);
    private final AtomicLong totalHealed   = new AtomicLong(0);
    private final AtomicLong totalFailed   = new AtomicLong(0);
    private final ObjectMapper mapper = new ObjectMapper();
    private final long startTime = System.currentTimeMillis();

    private HealingMonitor() {
        startHttpServer();
    }

    public static HealingMonitor getInstance() { return INSTANCE; }

    public void record(HealingEvent event) {
        events.add(event);
        totalDetected.incrementAndGet();
        System.out.printf("[SelfHeal] %s%n", event);
    }

    public void markHealed(HealingEvent event, String result) {
        event.withStatus(HealingEvent.Status.HEALED).withHealResult(result);
        totalHealed.incrementAndGet();
        System.out.printf("[SelfHeal] HEALED %s → %s%n", event.getId(), result);
    }

    public void markFailed(HealingEvent event, String reason) {
        event.withStatus(HealingEvent.Status.FAILED).withHealResult(reason);
        totalFailed.incrementAndGet();
        System.out.printf("[SelfHeal] FAILED %s → %s%n", event.getId(), reason);
    }

    public List<HealingEvent> getEvents() {
        List<HealingEvent> copy = new ArrayList<>(events);
        Collections.reverse(copy); // newest first
        return copy;
    }

    private void startHttpServer() {
        try {
            HttpServer server = HttpServer.create(new InetSocketAddress(PORT), 0);

            // GET /api/events
            server.createContext("/api/events", exchange -> {
                if (!"GET".equals(exchange.getRequestMethod())) { exchange.sendResponseHeaders(405, -1); return; }
                byte[] body = mapper.writeValueAsBytes(getEvents());
                exchange.getResponseHeaders().set("Content-Type", "application/json");
                exchange.getResponseHeaders().set("Access-Control-Allow-Origin", "*");
                exchange.sendResponseHeaders(200, body.length);
                try (OutputStream os = exchange.getResponseBody()) { os.write(body); }
            });

            // GET /api/stats
            server.createContext("/api/stats", exchange -> {
                if (!"GET".equals(exchange.getRequestMethod())) { exchange.sendResponseHeaders(405, -1); return; }
                var stats = new java.util.LinkedHashMap<String, Object>();
                stats.put("totalDetected", totalDetected.get());
                stats.put("totalHealed",   totalHealed.get());
                stats.put("totalFailed",   totalFailed.get());
                stats.put("uptimeMs",      System.currentTimeMillis() - startTime);
                stats.put("eventCount",    events.size());
                byte[] body = mapper.writeValueAsBytes(stats);
                exchange.getResponseHeaders().set("Content-Type", "application/json");
                exchange.getResponseHeaders().set("Access-Control-Allow-Origin", "*");
                exchange.sendResponseHeaders(200, body.length);
                try (OutputStream os = exchange.getResponseBody()) { os.write(body); }
            });

            // GET /api/health
            server.createContext("/api/health", exchange -> {
                byte[] body = "{\"status\":\"alive\"}".getBytes();
                exchange.getResponseHeaders().set("Content-Type", "application/json");
                exchange.getResponseHeaders().set("Access-Control-Allow-Origin", "*");
                exchange.sendResponseHeaders(200, body.length);
                try (OutputStream os = exchange.getResponseBody()) { os.write(body); }
            });

            server.setExecutor(Executors.newFixedThreadPool(2));
            server.start();
            System.out.println("[SelfHeal] Dashboard API running at http://localhost:" + PORT);

        } catch (IOException e) {
            System.err.println("[SelfHeal] Could not start HTTP server: " + e.getMessage());
        }
    }
}
