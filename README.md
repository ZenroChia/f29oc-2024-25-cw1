# Job Manager — Concurrent Server Scheduling in Java

A Java implementation of a thread-safe, concurrent job scheduling system that coordinates server resource allocation using **Extrinsic Monitor concurrency primitives** (`ReentrantLock` and `Condition`).

---

## Overview

This project implements a `JobManager` that manages a pool of heterogeneous servers (e.g. `ComputeServer`, `StorageServer`) and queues job requests that each require a specific mix of server types and counts. Server threads block until a job they are eligible for becomes available, and are released in **reverse ID order** to serve jobs in the order they were submitted.

The core challenge solved here is the classic **concurrent resource allocation problem** — multiple server threads contending for job assignments, with strict ordering guarantees and no busy waiting.

---

## Project Structure

```
src/
├── JobManager.java     # Core implementation — concurrent job scheduling logic
├── Manager.java        # Interface defining the public API contract
├── JobRequest.java     # Data model representing a job and its server requirements
├── Main.java           # Entry point — runs all test scenarios
└── Tests.java          # Full test suite covering all use cases (UR1–UR6 + Chain Reaction)
```

---

## How It Works

### Key Classes

| Class | Role |
|---|---|
| `JobManager` | Implements `Manager`; the heart of the system — handles server registration and job assignment concurrently |
| `Manager` | Interface declaring `specifyJob()` and `serverLogin()` |
| `JobRequest` | Extends `HashMap<String, Integer>` — maps server type (e.g. `"ComputeServer"`) to required count, with a job name |
| `Tests` | Comprehensive test suite with 7 test scenarios |
| `Main` | Runs all tests sequentially |

### Concurrency Design

The `JobManager` uses **two Extrinsic Monitor primitives** exclusively:
- `ReentrantLock` — mutual exclusion over all shared state
- `Condition` (`serverCond`) — for blocking server threads that are not yet needed

**Constraints deliberately upheld:**
- No `synchronized` keyword
- No `signalAll()` (avoids thundering herd / inefficient polling)
- No `Thread.sleep()` or any thread scheduling methods
- No busy-waiting / spinlocks
- Only `signal()` is used, called exactly as many times as there are available servers for a job

### Core Data Structures

```java
LinkedList<JobRequest> jobQueue                              // FIFO job queue
HashMap<String, ArrayList<Integer>> serverAvailability      // Available servers by type, IDs in descending order
ArrayList<Tuple<String, ArrayList<Integer>>> remainingRequiredServers  // Servers still needed for the active job
```

The private generic `Tuple<T, U>` inner class pairs a server type string with its list of required IDs for the current job.

### Algorithm Summary

**`serverLogin(String type, int ID)`** — called by each server thread on startup:
1. Registers the server in `serverAvailability`, keeping IDs sorted in descending order.
2. If a job is queued and no job is currently active, checks if there are sufficient servers for it.
3. If sufficient, signals the exact number of available server threads.
4. Each server thread loops on `isEligibleForJob()` — if not eligible for the current job, it awaits.
5. Once eligible, the server is removed from availability and returns the job name.
6. The last server to be assigned for a job dequeues it and triggers the next job if resources allow.

**`specifyJob(JobRequest job)`** — called by the main thread to submit a job:
1. Enqueues the job.
2. Checks if sufficient servers are already available.
3. If yes, signals waiting server threads.

**Reverse ID ordering** is maintained by sorting server ID lists in descending order — the highest IDs are always at the front, so `subList(0, n)` naturally picks the top-n highest IDs for each job.

---

## Test Scenarios

Run via `Main.java`. All 7 scenarios are exercised:

| Test | Description |
|---|---|
| **UR1** | `ComputeServer` logins followed by a single job request |
| **UR2** | Mixed server logins followed by multiple job requests |
| **UR3** | Multiple job requests submitted before servers log in — only the servers available at the point a job becomes runnable are used |
| **UR4** | Arbitrary interleaving of server logins and job requests |
| **UR5 + UR6** | Returned job names must match specifications; servers released in strict reverse-ID order |
| **UR6 (example)** | Standalone reverse-ID ordering verification |
| **Chain Reaction** | Back-to-back jobs are automatically triggered as resources free up |

### Expected Correct Output (UR2 Example)

```
UR2 EXAMPLE TEST:
Event log:
main: starting 4 ComputeServers and 1 StorageServer:
...
main: calling specifyJob(jobName=job01, job={ComputeServer=2, StorageServer=1})
...
main: Expect 2 ComputeServer and 1 StorageServer to be released:
Thread-X: server_type=ComputeServer, job=job01, ID=... -- released by jobManager.
Thread-X: server_type=ComputeServer, job=job01, ID=... -- released by jobManager.
Thread-X: server_type=StorageServer, job=job01, ID=... -- released by jobManager.
```

---

## How to Run

### Prerequisites
- Java SE 17+
- Eclipse IDE (or any Java IDE / CLI compiler)

### Using Eclipse
1. Clone or import the project into Eclipse as an existing Java project.
2. The `.classpath` and `.project` files are already configured.
3. Run `Main.java` as a Java Application.

### Using CLI
```bash
cd src
javac *.java
java Main
```

---

## Design Decisions & Notes

- **Why `signal()` instead of `signalAll()`?** Using `signalAll()` wakes every waiting thread unconditionally, causing them all to re-evaluate their condition and most to go back to sleep — this is wasteful polling. Instead, `signalAllServers()` calls `signal()` exactly `N` times where `N` is the count of currently available servers, targeting only those that can potentially proceed.

- **Why descending ID order?** The spec requires that when a job is runnable, the servers with the **highest available IDs** at that point in time are assigned. Sorting IDs in reverse order and always using `subList(0, n)` achieves this cleanly without extra logic.

- **Why `Tuple<T, U>`?** Java's standard library lacks a generic pair/tuple — this lightweight inner class avoids a dependency on external libraries while keeping the `remainingRequiredServers` list clean and type-safe.

- **Thread safety:** All accesses to `jobQueue`, `serverAvailability`, and `remainingRequiredServers` are guarded by the single `ReentrantLock`. While this means a single lock for all operations, it is sufficient given the contention profile (server threads spend most of their time waiting, not competing on the lock).

---

## Technologies Used

- **Java SE 17**
- `java.util.concurrent.locks.ReentrantLock`
- `java.util.concurrent.locks.Condition`
- `java.util.LinkedList`, `HashMap`, `ArrayList`

---

## License

MIT
