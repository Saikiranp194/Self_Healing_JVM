# Self-Healing JVM Agent

A Java agent that intercepts exceptions at runtime, applies healing strategies automatically, and keeps your application running — no restart needed.

## How it works

```
Your App throws Exception
        ↓
HealingAdvice (ByteBuddy intercepts it)
        ↓
ExceptionHealer.classify(exception) → picks HealStrategy
        ↓
Executes strategy: RETURN_DEFAULT / RETRY / SWALLOW / FALLBACK
        ↓
Application continues — exception never propagates
        ↓
HealingMonitor logs event → served at http://localhost:7070
```

## Healing Strategies

| Exception Type | Strategy |
|---|---|
| NullPointerException | Return null / empty collection |
| ArrayIndexOutOfBoundsException | Return null (safe default) |
| NumberFormatException | Return 0 (numeric fallback) |
| ClassCastException | Return null |
| IOException / SocketTimeoutException | Retry with exponential backoff (3x) |
| IllegalArgumentException | Swallow and log |
| InterruptedException | Restart thread |
| OutOfMemoryError / StackOverflowError | Unrecoverable — propagate |

## Build & Run

### Prerequisites
- Java 17+
- Maven 3.8+

### Build
```bash
cd selfhealing-jvm
mvn package -q
```

### Run the demo
```bash
java -cp target/selfhealing-agent.jar com.selfhealing.demo.SelfHealingDemo
```

### Open the dashboard
Open `dashboard/index.html` in your browser. It polls `http://localhost:7070` every 2 seconds.

### Attach to your own app
```bash
java -javaagent:target/selfhealing-agent.jar=com.yourpackage -jar your-app.jar
```
Replace `com.yourpackage` with the package you want to watch.

## Java Files

```
src/main/java/com/selfhealing/
├── agent/
│   ├── HealingAgent.java       ← Premain entry, ByteBuddy installer
│   └── HealingAdvice.java      ← @Advice woven into every method
├── healer/
│   ├── ExceptionHealer.java    ← Core healing engine
│   └── HealStrategy.java       ← Strategy enum
├── monitor/
│   ├── HealingMonitor.java     ← Event log + HTTP API server
│   └── HealingEvent.java       ← Event data model
└── demo/
    └── SelfHealingDemo.java    ← Demo with 4 buggy services
```

## Dashboard API

Once the agent is running, these endpoints are available:

- `GET http://localhost:7070/api/events` — all healing events as JSON
- `GET http://localhost:7070/api/stats`  — totals (healed, detected, failed, uptime)
- `GET http://localhost:7070/api/health` — alive check

## Key Technologies

- **ByteBuddy** — runtime class instrumentation (weaves HealingAdvice into target methods)
- **Java Instrumentation API** — JDK built-in, allows bytecode rewriting at load time
- **ASM** — low-level bytecode manipulation (used internally by ByteBuddy)
- **com.sun.net.httpserver** — zero-dependency HTTP server built into the JDK

## What's next (v2 ideas)

- [ ] ML-based strategy selector (learn from past heals)
- [ ] Patch persistence (write fixed bytecode to disk, survive restarts)
- [ ] Slack/webhook alerts on heal events
- [ ] Per-class heal budget (stop healing after N failures — circuit breaker)
- [ ] Spring Boot auto-configuration starter
