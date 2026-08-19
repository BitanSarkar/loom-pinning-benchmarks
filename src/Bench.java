import java.time.Duration;
import java.time.Instant;
import java.util.concurrent.*;
import java.util.concurrent.locks.ReentrantLock;

/**
 * Measures what actually changes when blocking work moves to virtual threads,
 * and what silently undoes it. Every task blocks for BLOCK_MS to stand in for
 * a network call; the only variable is how the blocking is wrapped.
 */
public class Bench {
    static final int TASKS    = 10_000;
    static final int BLOCK_MS = 100;
    static final int POOL     = 200;   // a typical Tomcat max-threads

    public static void main(String[] args) throws Exception {
        System.out.printf("java %s | cores %d | tasks %d | block %dms%n%n",
                System.getProperty("java.version"), Runtime.getRuntime().availableProcessors(),
                TASKS, BLOCK_MS);

        warmup();

        time("platform pool of " + POOL + ", plain sleep", () -> {
            try (var ex = Executors.newFixedThreadPool(POOL)) { submitPlain(ex); }
        });
        time("virtual threads, plain sleep", () -> {
            try (var ex = Executors.newVirtualThreadPerTaskExecutor()) { submitPlain(ex); }
        });
        time("virtual threads, sleep inside synchronized", () -> {
            try (var ex = Executors.newVirtualThreadPerTaskExecutor()) { submitSynchronized(ex); }
        });
        time("virtual threads, sleep inside ReentrantLock", () -> {
            try (var ex = Executors.newVirtualThreadPerTaskExecutor()) { submitLock(ex); }
        });
    }

    static void warmup() throws Exception {
        try (var ex = Executors.newVirtualThreadPerTaskExecutor()) {
            for (int i = 0; i < 500; i++) ex.submit(() -> { block(); return null; });
        }
    }

    static void submitPlain(ExecutorService ex) {
        for (int i = 0; i < TASKS; i++) ex.submit(() -> { block(); return null; });
    }

    /** Each task owns its lock, so nothing contends - any slowdown is pinning, not waiting. */
    static void submitSynchronized(ExecutorService ex) {
        for (int i = 0; i < TASKS; i++) {
            final Object lock = new Object();
            ex.submit(() -> { synchronized (lock) { block(); } return null; });
        }
    }

    static void submitLock(ExecutorService ex) {
        for (int i = 0; i < TASKS; i++) {
            final ReentrantLock lock = new ReentrantLock();
            ex.submit(() -> {
                lock.lock();
                try { block(); } finally { lock.unlock(); }
                return null;
            });
        }
    }

    static void block() {
        try { Thread.sleep(BLOCK_MS); } catch (InterruptedException e) { Thread.currentThread().interrupt(); }
    }

    static void time(String label, ThrowingRunnable body) throws Exception {
        Instant start = Instant.now();
        body.run();
        long ms = Duration.between(start, Instant.now()).toMillis();
        System.out.printf("%-46s %6d ms   %8.0f tasks/s%n", label, ms, TASKS / (ms / 1000.0));
    }

    interface ThrowingRunnable { void run() throws Exception; }
}
