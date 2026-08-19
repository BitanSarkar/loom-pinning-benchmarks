# loom-pinning-benchmarks

Eight small, dependency-free programs that measure what virtual threads actually do to a
blocking workload — and what one `synchronized` block does to virtual threads.

These back the write-up **[Virtual Threads Made It 41x Faster — Until One synchronized Made It
25x Slower](https://bitsar.net/blog/virtual-threads-pinning-synchronized/)**. The point of
publishing them is that you shouldn't believe my numbers — run them on your own hardware.

## Requirements

JDK 21 or newer. Nothing else. No build tool, no dependencies.

```bash
git clone https://github.com/BitanSarkar/loom-pinning-benchmarks.git
cd loom-pinning-benchmarks
./run-all.sh          # or compile individually, see below
```

## What each one measures

| File | Question it answers | Runtime |
|---|---|---|
| `Bench.java` | The headline: pool vs virtual vs pinned vs `ReentrantLock`, 10k blocking tasks | ~2.5 min |
| `RealIO.java` | Does it still hold with real socket I/O rather than `Thread.sleep`? | ~15 s |
| `Control.java` | Is it pinning, or just lock contention? Crosses lock type against sharing | ~50 s |
| `Curve.java` | How does each strategy scale as concurrency grows? | ~1 min |
| `BlastRadius.java` | What does pinning do to *unrelated* work in the same JVM? | ~15 s |
| `CpuBound.java` | Do virtual threads help CPU-bound work? (No.) | ~10 s |
| `Knobs.java` | Which scheduler property actually mitigates pinning? | ~30 s each |
| `Pin.java` | Prints the JDK's own pinning diagnostic | instant |

## Running them individually

```bash
javac src/Bench.java -d out && java -cp out Bench
javac src/Pin.java   -d out && java -cp out -Djdk.tracePinnedThreads=short Pin

# Knobs takes properties — that is the whole point of it
javac src/Knobs.java -d out
java -cp out Knobs
java -cp out -Djdk.virtualThreadScheduler.maxPoolSize=64  Knobs
java -cp out -Djdk.virtualThreadScheduler.parallelism=64  Knobs
```

## What I measured

8-core machine, JDK 21.0.3. Yours will differ; the *shape* should not.

```text
Bench — 10,000 tasks, 100ms of blocking each
  platform pool of 200                 5,373 ms
  virtual threads                        130 ms
  virtual threads + synchronized     133,372 ms
  virtual threads + ReentrantLock        125 ms

RealIO — 1,000 tasks, real TCP round-trip
  platform pool of 200                   658 ms
  virtual threads                        335 ms
  virtual threads + synchronized      13,565 ms

Control — 400 tasks, isolating pinning from contention
  synchronized, private monitor        2,906 ms   <- pinning only
  ReentrantLock, private lock             63 ms   <- baseline
  synchronized, shared monitor        23,139 ms   <- contention dominates
  ReentrantLock, shared lock          22,990 ms   <- identical: contention is contention

BlastRadius — how long a trivial 1ms task takes
  no background load                       5 ms
  background blocking normally             2 ms
  background pinning the carriers      7,822 ms

CpuBound — 2,000 tasks, ~5ms of real CPU work each
  platform pool of 8                   1,587 ms
  platform pool of 200                 1,574 ms
  virtual threads                      1,622 ms   <- no benefit, marginally worse

Knobs — 2,000 pinned tasks
  default                             27,026 ms
  maxPoolSize=64                      26,997 ms   <- no effect at all
  parallelism=64                       3,410 ms   <- 7.9x
```

## Notes on methodology

**Private locks.** The pinning benchmarks give every task its *own* lock object, so no task
ever waits for another. Any slowdown is pinning, not contention. `Control.java` exists to
demonstrate that distinction rather than assert it.

**The server in `RealIO` runs on platform threads.** On virtual threads it shares carriers
with the client, and the pinned client starves it — which turns a benchmark into a
five-minute timeout. That is itself a finding, and it is what `BlastRadius.java` measures
deliberately.

**`CpuBound` uses an `AtomicLong` sink.** Without it the JIT deletes the arithmetic and you
measure an empty loop. My first version reported 56 ms for work that actually takes 1.6 s.

**These are wall-clock microbenchmarks, not JMH.** They are shaped to make one effect
obvious, not to give you publication-grade numbers. If you want rigour, port them to JMH.

## Licence

MIT
