# Java Redis Server

A minimal Redis-compatible TCP server written in Java, built to illustrate how Redis works internally:

- **NIO `Selector`** — Java's cross-platform abstraction over `epoll` (Linux), `kqueue` (macOS), and `IOCP` (Windows)
- **RESP protocol** — full Redis Serialization Protocol parser and encoder
- **Extensible command registry** — add a new command with a single line
- **Live RESP logging** — prints every raw command and response to stdout so you can see exactly what travels over the wire

Supports: `PING` · `GET` · `SET`

---

## Project Structure

```
src/main/java/io/anant/
├── Main.java                    ← entry point
├── RedisServer.java             ← NIO Selector event loop
├── resp/
│   ├── RespParser.java          ← parses RESP frames from raw bytes
│   └── RespEncoder.java         ← encodes responses into RESP
├── command/
│   ├── CommandHandler.java      ← interface for all commands
│   ├── CommandRegistry.java     ← registry + dispatch
│   ├── PingHandler.java
│   ├── GetHandler.java
│   └── SetHandler.java
└── store/
    └── InMemoryStore.java       ← ConcurrentHashMap-backed store

docs/
└── presentation.html            ← Redis internals tech talk slide deck
```

---

## Prerequisites

- **Java 17+** (uses `record` syntax)
- **Gradle** (wrapper included — no separate install needed)
- **redis-cli / redis-benchmark** — see the section below; Docker is the easiest option if you don't have Redis installed locally

---

## Running the Server

### Default port (6379)

```bash
./gradlew run
```

### Custom port

```bash
./gradlew run --args="6380"
```

You should see:

```
╔══════════════════════════════════════════════╗
║       Java Redis Server — IO Multiplexing    ║
╠══════════════════════════════════════════════╣
║  Listening on port 6379                      ║
║  Commands: PING · GET · SET                  ║
║  Connect:  redis-cli -p 6379                 ║
╚══════════════════════════════════════════════╝
```

---

## Connecting with redis-cli

### Option A — Docker (no install needed) ✅ Recommended

If you have Docker, you don't need to install Redis at all.
Open a second terminal while the server is running:

```bash
# Drop into an interactive redis-cli session
docker run --rm -it redis:8-alpine redis-cli -h host.docker.internal -p 6379
```

> `host.docker.internal` resolves to your machine's host from inside the container,
> so it connects directly to the Java server running on your machine.

Once inside the interactive session:

```
127.0.0.1:6379> PING
PONG
127.0.0.1:6379> SET name redis
OK
127.0.0.1:6379> GET name
"redis"
127.0.0.1:6379> GET missing
(nil)
```

Or run one-off commands without the interactive shell:

```bash
docker run --rm redis:8-alpine redis-cli -h host.docker.internal -p 6379 PING
docker run --rm redis:8-alpine redis-cli -h host.docker.internal -p 6379 SET city bangalore
docker run --rm redis:8-alpine redis-cli -h host.docker.internal -p 6379 GET city
```

### Option B — Native redis-cli

```bash
# macOS
brew install redis

# Ubuntu / Debian / WSL
sudo apt install redis-tools

# Then connect
redis-cli -p 6379 PING
```

### What you'll see on the server

The server prints every RESP frame it receives and sends:

```
[CONNECT   ] /127.0.0.1:51234  │  connected clients: 1

[RESP IN ] *3\r\n$3\r\nSET\r\n$4\r\nname\r\n$5\r\nredis\r\n
[RESP OUT] +OK\r\n

[RESP IN ] *2\r\n$3\r\nGET\r\n$4\r\nname\r\n
[RESP OUT] $5\r\nredis\r\n
```

---

## Running redis-benchmark

`redis-benchmark` stress-tests the server with many concurrent clients.

### Option A — Docker (no install needed) ✅ Recommended

```bash
# Basic GET/SET benchmark — 10,000 requests, quiet output
docker run --rm redis:8-alpine redis-benchmark \
  -h host.docker.internal -p 6379 \
  -t get,set -n 10000 -q

# Vary concurrency
docker run --rm redis:8-alpine redis-benchmark \
  -h host.docker.internal -p 6379 \
  -t get,set -n 50000 -c 100 -q

# With pipelining (batch 16 commands per round trip)
docker run --rm redis:8-alpine redis-benchmark \
  -h host.docker.internal -p 6379 \
  -t get,set -n 100000 -P 16 -q
```

### Option B — Native redis-benchmark

```bash
# Basic
redis-benchmark -p 6379 -t get,set -n 10000 -q

# 100 parallel clients
redis-benchmark -p 6379 -t get,set -n 50000 -c 100 -q

# With pipelining
redis-benchmark -p 6379 -t get,set -n 100000 -P 16 -q
```

> **Note:** This is a demo server — expect lower throughput than production Redis. Real Redis uses native epoll/kqueue; our server uses Java NIO which adds JVM overhead. The point is to understand the *model*, not to compete on numbers.

---

## Benchmarking: Java Server vs Real Redis

Run both servers side-by-side and compare throughput with the exact same benchmark parameters.

### Step 1 — Start both servers

**Terminal 1** — Java server (port 6379):
```bash
./gradlew run
```

**Terminal 2** — Real Redis in Docker (port 6380):
```bash
docker run --rm -p 6380:6379 redis:8-alpine
```

### Step 2 — Benchmark Java server

```bash
# Basic (50 clients, 100K requests)
docker run --rm redis:8-alpine redis-benchmark \
  -h host.docker.internal -p 6379 \
  -t get,set -n 100000 -c 50 -q

# With pipelining
docker run --rm redis:8-alpine redis-benchmark \
  -h host.docker.internal -p 6379 \
  -t get,set -n 100000 -c 50 -P 16 -q
```

### Step 3 — Benchmark real Redis (same parameters)

```bash
# Basic (50 clients, 100K requests)
docker run --rm redis:8-alpine redis-benchmark \
  -h host.docker.internal -p 6380 \
  -t get,set -n 100000 -c 50 -q

# With pipelining
docker run --rm redis:8-alpine redis-benchmark \
  -h host.docker.internal -p 6380 \
  -t get,set -n 100000 -c 50 -P 16 -q
```

### What to expect

| | Java NIO server | Real Redis |
|---|---|---|
| **GET (no pipeline)** | ~20–50K ops/sec | ~200–500K ops/sec |
| **SET (no pipeline)** | ~20–50K ops/sec | ~200–500K ops/sec |
| **GET (P=16 pipeline)** | ~100–200K ops/sec | ~1–2M ops/sec |
| **Latency p99** | ~5–20 ms | < 1 ms |

The gap is expected and is the whole point of the demo — the **architecture is identical** (single thread + IO multiplexing), the difference is:
- Real Redis uses native `epoll`/`kqueue` C syscalls; ours goes through the JVM and Java NIO
- Real Redis is written in C with hand-tuned memory layouts; ours uses Java objects and GC
- Real Redis has years of micro-optimisations; ours is ~150 lines written for clarity

The story to tell: *same model, different execution layer — the model is what makes Redis scalable.*

> [!TIP]
> **Fair Comparison:** Both benchmarks are run from a Docker container targeting the host. This ensures that the network overhead (the Docker bridge) is identical for both tests, making it a true "head-to-head" comparison of the server internals.


---

## Adding a New Command

1. Create a class implementing `CommandHandler`:

```java
// src/main/java/io/anant/command/DelHandler.java
package io.anant.command;

import io.anant.resp.RespEncoder;
import io.anant.store.InMemoryStore;

public class DelHandler implements CommandHandler {
    @Override
    public String handle(String[] args, InMemoryStore store) {
        if (args.length < 2) return RespEncoder.error("wrong number of arguments for 'DEL'");
        boolean removed = store.delete(args[1]);
        return RespEncoder.integer(removed ? 1 : 0);
    }
}
```

2. Register it in `CommandRegistry.defaultRegistry()`:

```java
registry.register("DEL", new DelHandler());
```

That's it — `redis-cli DEL mykey` will work immediately.

---

## Tech Talk Presentation

Open the slide deck in any browser:

```
docs/presentation.html
```

Topics covered (~10 minutes):
1. What is Redis?
2. Single-threaded & atomic model
3. The I/O blocking problem
4. IO multiplexing + the restaurant analogy
5. epoll / kqueue / IOCP internals
6. Redis throughput numbers (\~100K–1.8M ops/sec)
7. Why Redis is fast (network vs memory)
8. RESP protocol
9. Live demo with this Java server
